package com.lunen.ui.admin;

import com.lunen.model.User;
import com.lunen.security.Permission;
import com.lunen.security.SessionManager;
import com.lunen.ui.theme.LunenComponents;
import com.lunen.ui.theme.LunenIcons;
import com.lunen.ui.theme.LunenTheme;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTabbedPane;
import javax.swing.SwingConstants;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;

/**
 * LUNEN Yönetici Ana Penceresi:
 * Kullanıcının sahip olduğu RBAC izinlerine göre yönetim sekmelerini dinamik oluşturur
 * ve paneller arası veri senkronizasyonunu sağlar.
 */
public class AdminMainFrame extends JFrame {

    private final Runnable onLogout;
    private final JTabbedPane tabbedPane;

    private AdminOrderPanel orderPanel;
    private AdminProductPanel productPanel;
    private AdminCategoryPanel categoryPanel;

    public AdminMainFrame() {
        this(null);
    }

    public AdminMainFrame(Runnable onLogout) {
        this.onLogout = onLogout;

        setTitle("LUNEN — Yönetim Paneli");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setMinimumSize(new Dimension(1120, 700));
        setSize(1340, 820);
        setLocationRelativeTo(null);

        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(LunenTheme.BG_PAGE);
        setContentPane(root);

        // 1. Üst Yönetim Çubuğu
        root.add(buildHeaderBar(), BorderLayout.NORTH);

        // 2. RBAC Yetkilerine Göre Sekmeli İçerik Alanı
        tabbedPane = new JTabbedPane();
        tabbedPane.setFont(LunenTheme.FONT_BODY_BOLD);
        tabbedPane.setBackground(LunenTheme.BG_PAGE);
        tabbedPane.setBorder(BorderFactory.createEmptyBorder(8, 12, 8, 12));

        registerAuthorizedTabs();

        if (tabbedPane.getTabCount() > 0) {
            tabbedPane.addChangeListener(e -> handleTabChanged());
            root.add(tabbedPane, BorderLayout.CENTER);
        } else {
            root.add(buildNoAccessView(), BorderLayout.CENTER);
        }
    }

    private JPanel buildHeaderBar() {
        JPanel header = new JPanel(new BorderLayout(16, 0));
        header.setBackground(LunenTheme.BG_CARD);
        header.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, LunenTheme.BORDER),
                BorderFactory.createEmptyBorder(12, 24, 12, 24)
        ));

        // Sol: Marka logosu + Yönetim Paneli rozeti
        JPanel leftGroup = new JPanel(new FlowLayout(FlowLayout.LEFT, 12, 0));
        leftGroup.setOpaque(false);

        JLabel brandLabel;
        Icon logoIcon = LunenIcons.brandLogo(30);
        if (logoIcon != null) {
            brandLabel = new JLabel(logoIcon);
        } else {
            brandLabel = new JLabel("LUNEN", LunenIcons.logo(20, LunenTheme.PRIMARY), SwingConstants.LEFT);
            brandLabel.setFont(LunenTheme.FONT_BRAND);
            brandLabel.setForeground(LunenTheme.PRIMARY);
            brandLabel.setIconTextGap(8);
        }

        JLabel panelBadge = new JLabel("YÖNETİM PANELİ");
        panelBadge.setFont(LunenTheme.FONT_SMALL_BOLD);
        panelBadge.setForeground(LunenTheme.ACCENT);
        panelBadge.setOpaque(true);
        panelBadge.setBackground(LunenTheme.INFO_SOFT);
        panelBadge.setBorder(BorderFactory.createEmptyBorder(5, 10, 5, 10));

        leftGroup.add(brandLabel);
        leftGroup.add(panelBadge);

        // Sağ: Oturum bilgisi + Yenile + Çıkış Yap
        JPanel rightGroup = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        rightGroup.setOpaque(false);

        JPanel userBox = new JPanel();
        userBox.setOpaque(false);
        userBox.setLayout(new BoxLayout(userBox, BoxLayout.Y_AXIS));

        JLabel userNameLabel = new JLabel(resolveCurrentUserDisplay());
        userNameLabel.setFont(LunenTheme.FONT_BODY_BOLD);
        userNameLabel.setForeground(LunenTheme.TEXT_PRIMARY);
        userNameLabel.setAlignmentX(Component.RIGHT_ALIGNMENT);

        JLabel roleLabel = new JLabel(resolveCurrentRoleDisplay());
        roleLabel.setFont(LunenTheme.FONT_SMALL);
        roleLabel.setForeground(LunenTheme.TEXT_SECONDARY);
        roleLabel.setAlignmentX(Component.RIGHT_ALIGNMENT);

        userBox.add(userNameLabel);
        userBox.add(roleLabel);

        JButton refreshAllBtn = LunenComponents.createSecondaryButton("Tümünü Yenile");
        refreshAllBtn.addActionListener(e -> handleRefreshAll());

        JButton logoutBtn = LunenComponents.createDangerButton("Çıkış Yap");
        logoutBtn.addActionListener(e -> handleLogout());

        rightGroup.add(userBox);
        rightGroup.add(Box.createHorizontalStrut(8));
        rightGroup.add(refreshAllBtn);
        rightGroup.add(logoutBtn);

        header.add(leftGroup, BorderLayout.WEST);
        header.add(rightGroup, BorderLayout.EAST);
        return header;
    }

    /**
     * Aktif kullanıcının Permission yetkilerine göre erişebileceği panelleri sekmelere ekler.
     * Taraf A'nın Banner veya Kullanıcı yönetim panelleri eklendiğinde bu metoda aynı desenle bağlanabilir.
     */
    private void registerAuthorizedTabs() {
        SessionManager session = SessionManager.getInstance();

        if (session.hasPermission(Permission.MANAGE_ORDERS)) {
            orderPanel = new AdminOrderPanel(this::onOrderChanged);
            tabbedPane.addTab("Siparişler & Stok Uyarıları", orderPanel);
        }

        if (session.hasPermission(Permission.MANAGE_PRODUCTS)) {
            productPanel = new AdminProductPanel();
            tabbedPane.addTab("Ürünler & Varyantlar", productPanel);
        }

        if (session.hasPermission(Permission.MANAGE_CATEGORIES)) {
            categoryPanel = new AdminCategoryPanel(this::onCategoryChanged);
            tabbedPane.addTab("Kategoriler", categoryPanel);
        }
    }

    private JPanel buildNoAccessView() {
        JPanel wrapper = new JPanel(new BorderLayout());
        wrapper.setBackground(LunenTheme.BG_PAGE);
        wrapper.setBorder(BorderFactory.createEmptyBorder(48, 48, 48, 48));

        JPanel card = LunenComponents.createCardPanel(new BorderLayout(0, 12), 28);

        JLabel title = new JLabel("Bu hesap için yetkili yönetim modülü bulunamadı.", SwingConstants.CENTER);
        title.setFont(LunenTheme.FONT_H2);
        title.setForeground(LunenTheme.TEXT_PRIMARY);

        JLabel detail = new JLabel(
                "<html><div style='text-align:center;'>Hesabınız sipariş, ürün veya kategori yönetim izinlerinden "
                        + "birine sahip değil. Farklı bir yetkili hesapla giriş yapabilirsiniz.</div></html>",
                SwingConstants.CENTER
        );
        detail.setFont(LunenTheme.FONT_BODY);
        detail.setForeground(LunenTheme.TEXT_SECONDARY);

        card.add(title, BorderLayout.NORTH);
        card.add(detail, BorderLayout.CENTER);
        wrapper.add(card, BorderLayout.CENTER);
        return wrapper;
    }

    private void onCategoryChanged() {
        if (productPanel != null) {
            productPanel.refreshData();
        }
    }

    private void onOrderChanged() {
        if (productPanel != null) {
            productPanel.refreshData();
        }
    }

    private void handleTabChanged() {
        Component selected = tabbedPane.getSelectedComponent();
        if (selected == orderPanel && orderPanel != null) {
            orderPanel.refreshData();
        } else if (selected == productPanel && productPanel != null) {
            productPanel.refreshData();
        } else if (selected == categoryPanel && categoryPanel != null) {
            categoryPanel.refreshData();
        }
    }

    private void handleRefreshAll() {
        if (categoryPanel != null) {
            categoryPanel.refreshData();
        }
        if (productPanel != null) {
            productPanel.refreshData();
        }
        if (orderPanel != null) {
            orderPanel.refreshData();
        }
    }

    private void handleLogout() {
        int confirm = JOptionPane.showConfirmDialog(
                this,
                "Yönetici oturumunu kapatmak istediğinize emin misiniz?",
                "Çıkış Onayı",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.QUESTION_MESSAGE
        );
        if (confirm != JOptionPane.YES_OPTION) {
            return;
        }

        SessionManager.getInstance().logout();
        dispose();

        if (onLogout != null) {
            onLogout.run();
        }
    }

    private String resolveCurrentUserDisplay() {
        SessionManager session = SessionManager.getInstance();
        if (!session.isLoggedIn() || session.getCurrentUser() == null) {
            return "Yetkili Kullanıcı";
        }
        User user = session.getCurrentUser();
        String name = user.getFullName();
        return (name != null && !name.isBlank()) ? name : "Kullanıcı #" + user.getId();
    }

    private String resolveCurrentRoleDisplay() {
        SessionManager session = SessionManager.getInstance();
        if (!session.isLoggedIn() || session.getCurrentUser() == null) {
            return "Oturum yok";
        }
        Object role = session.getCurrentUser().getRole();
        return role != null ? "Rol: " + role : "Rol tanımsız";
    }
}