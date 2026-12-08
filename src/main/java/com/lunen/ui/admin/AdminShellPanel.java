package com.lunen.ui.admin;

import com.lunen.dao.BannerDAO;
import com.lunen.model.User;
import com.lunen.security.Permission;
import com.lunen.security.SessionManager;
import com.lunen.ui.theme.LunenComponents;
import com.lunen.ui.theme.LunenFooter;
import com.lunen.ui.theme.LunenTheme;
import com.lunen.ui.theme.ResponsiveWrapPanel;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Insets;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Tüm personel rolleri (EDITOR, PRODUCT_MANAGER, ORDER_OPERATOR, ADMIN) için tek pencere içinde çalışan
 * dinamik yetki tabanlı yönetim kabuğu.
 * Yalnızca oturumdaki kullanıcının sahip olduğu Permission sekmeleri görünür.
 * Taraf B kendi ürün, sipariş, kategori ve kullanıcı panellerini registerModulePanel(...) ile tek satırda takabilir.
 */
public class AdminShellPanel extends JPanel {

    private final LunenComponents.ResponsivePageContainer page;
    private final LunenFooter footer = new LunenFooter();

    private final JLabel roleBadgeLabel;
    private final JLabel staffIdentityLabel;
    private final ResponsiveWrapPanel tabBar;
    private final CardLayout tabCards;
    private final JPanel tabHost;

    private final BannerManagementPanel bannerManagementPanel;
    private final Map<Permission, JComponent> registeredModules = new EnumMap<>(Permission.class);
    private final Map<Permission, Runnable> moduleRefreshHooks = new EnumMap<>(Permission.class);
    private final Map<Permission, JButton> activeTabButtons = new LinkedHashMap<>();

    private Runnable onBackToStore;
    private Runnable onLogout;

    public AdminShellPanel(BannerDAO bannerDAO) {
        super(new BorderLayout());
        setBackground(LunenTheme.BG_PAGE);

        this.bannerManagementPanel = new BannerManagementPanel(bannerDAO);
        registerModulePanel(Permission.MANAGE_BANNERS, bannerManagementPanel, bannerManagementPanel::refreshData);

        page = new LunenComponents.ResponsivePageContainer(1280);

        // 1. Üst Yönetim Başlığı (Mağazaya Dön + Rol Rozeti + Çıkış Yap)
        JPanel topHeader = new JPanel(new BorderLayout(12, 8));
        topHeader.setOpaque(false);

        JButton backBtn = LunenComponents.createBackButton("Mağazaya Dön");
        backBtn.addActionListener(e -> {
            if (onBackToStore != null) onBackToStore.run();
        });
        JPanel backWrap = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        backWrap.setOpaque(false);
        backWrap.add(backBtn);

        JPanel titleCol = new JPanel(new BorderLayout(0, 4));
        titleCol.setOpaque(false);

        JPanel titleLine = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        titleLine.setOpaque(false);

        JLabel titleLbl = new JLabel("LUNEN Yönetim Paneli");
        titleLbl.setFont(LunenTheme.FONT_H1);
        titleLbl.setForeground(LunenTheme.TEXT_PRIMARY);

        roleBadgeLabel = new JLabel("Personel");
        roleBadgeLabel.setFont(LunenTheme.FONT_SMALL_BOLD);
        roleBadgeLabel.setForeground(LunenTheme.ACCENT);
        roleBadgeLabel.setBackground(new Color(0xF3, 0xF0, 0xFF));
        roleBadgeLabel.setOpaque(true);
        roleBadgeLabel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(0xDD, 0xD6, 0xFE)),
                BorderFactory.createEmptyBorder(4, 10, 4, 10)
        ));

        titleLine.add(titleLbl);
        titleLine.add(Box.createHorizontalStrut(10));
        titleLine.add(roleBadgeLabel);

        staffIdentityLabel = new JLabel(" ");
        staffIdentityLabel.setFont(LunenTheme.FONT_SMALL);
        staffIdentityLabel.setForeground(LunenTheme.TEXT_SECONDARY);

        titleCol.add(titleLine, BorderLayout.NORTH);
        titleCol.add(staffIdentityLabel, BorderLayout.SOUTH);

        JButton logoutBtn = LunenComponents.createSecondaryButton("Çıkış Yap");
        logoutBtn.addActionListener(e -> {
            int res = JOptionPane.showConfirmDialog(
                    this,
                    "Personel oturumunuzu kapatıp misafir görünümüne dönmek istiyor musunuz?",
                    "Çıkış Yap",
                    JOptionPane.YES_NO_OPTION
            );
            if (res == JOptionPane.YES_OPTION && onLogout != null) {
                onLogout.run();
            }
        });
        JPanel logoutWrap = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 4));
        logoutWrap.setOpaque(false);
        logoutWrap.add(logoutBtn);

        topHeader.add(backWrap, BorderLayout.NORTH);
        topHeader.add(titleCol, BorderLayout.CENTER);
        topHeader.add(logoutWrap, BorderLayout.EAST);
        page.addSection(topHeader, 16);

        // 2. Dinamik Yetki Sekme Çubuğu
        tabBar = new ResponsiveWrapPanel(FlowLayout.LEFT, 10, 8);
        page.addSection(tabBar, 18);

        // 3. Aktif Sekme İçerik Alanı
        tabCards = new ActiveOnlyCardLayout();
        tabHost = new JPanel(tabCards);
        tabHost.setOpaque(false);
        page.addSection(tabHost, 28);

        page.setFooter(footer);
        add(LunenComponents.createCleanScrollPane(page), BorderLayout.CENTER);
    }

    /**
     * Taraf A veya Taraf B yönetim modüllerini belirli bir Permission yetkisine bağlar.
     */
    public void registerModulePanel(Permission permission, JComponent panel, Runnable onTabOpened) {
        if (permission == null || panel == null) return;
        registeredModules.put(permission, panel);
        if (onTabOpened != null) {
            moduleRefreshHooks.put(permission, onTabOpened);
        } else {
            moduleRefreshHooks.remove(permission);
        }
    }

    /**
     * Aktif personel oturumunun yetkilerine göre sekmeleri dinamik olarak yeniden oluşturur.
     */
    public void refreshForCurrentUser() {
        SessionManager sm = SessionManager.getInstance();
        User user = sm.getCurrentUser();

        tabBar.removeAll();
        tabHost.removeAll();
        activeTabButtons.clear();

        if (user == null || !user.canAccessAdminPanel()) {
            roleBadgeLabel.setText("Yetkisiz");
            staffIdentityLabel.setText("Yönetim ekranına yalnızca yetkili personel erişebilir.");
            tabHost.add(buildInfoCard("Erişim Engellendi",
                    "Bu alanı görüntülemek için personel hesabı ile giriş yapmanız gerekiyor."), "EMPTY");
            tabCards.show(tabHost, "EMPTY");
            revalidateAndRepaint();
            return;
        }

        roleBadgeLabel.setText(user.getRoleDisplayName());
        staffIdentityLabel.setText(user.getFullName() + " · " + user.getEmail());

        Permission firstPermission = null;

        firstPermission = maybeAddModule(user, Permission.MANAGE_BANNERS, "Duyuru & Bannerlar",
                "Ana sayfa kampanya ve duyuru banner'larını yönetin.", firstPermission);
        firstPermission = maybeAddModule(user, Permission.MANAGE_PRODUCTS, "Ürün & Stok Yönetimi",
                "Taraf B entegrasyon noktası: ProductDAO ve ürün/varyant/stok CRUD ekranı registerModulePanel(Permission.MANAGE_PRODUCTS, ...) ile bağlanacaktır.",
                firstPermission);
        firstPermission = maybeAddModule(user, Permission.MANAGE_ORDERS, "Sipariş Yönetimi",
                "Taraf B entegrasyon noktası: OrderDAO, State Pattern durum geçişleri ve Observer bildirim yönetimi bu sekmeye bağlanacaktır.",
                firstPermission);
        firstPermission = maybeAddModule(user, Permission.MANAGE_CATEGORIES, "Kategori Yönetimi",
                "Taraf B entegrasyon noktası: CategoryDAO kategori ekleme, düzenleme ve silme ekranı (sadece Admin) bu sekmeye bağlanacaktır.",
                firstPermission);
        firstPermission = maybeAddModule(user, Permission.MANAGE_USERS, "Kullanıcı & Rol Yönetimi",
                "Taraf B entegrasyon noktası: Personel/müşteri listeleme ve rol yönetimi ekranı (sadece Admin) bu sekmeye bağlanacaktır.",
                firstPermission);

        if (firstPermission != null) {
            selectTab(firstPermission);
        } else {
            revalidateAndRepaint();
        }
    }

    private Permission maybeAddModule(User user, Permission permission, String tabTitle,
                                      String placeholderDescription, Permission currentFirst) {
        if (!user.hasPermission(permission)) {
            return currentFirst;
        }

        JButton tabBtn = new JButton(tabTitle);
        tabBtn.setFont(LunenTheme.FONT_BODY_BOLD);
        tabBtn.setFocusPainted(false);
        tabBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        tabBtn.addActionListener(e -> selectTab(permission));
        activeTabButtons.put(permission, tabBtn);
        tabBar.add(tabBtn);

        JComponent module = registeredModules.get(permission);
        if (module == null) {
            module = buildModuleBridgePlaceholder(tabTitle, permission, placeholderDescription);
        }
        tabHost.add(module, permission.name());

        return currentFirst != null ? currentFirst : permission;
    }

    public void selectTab(Permission permission) {
        if (!activeTabButtons.containsKey(permission)) return;

        tabCards.show(tabHost, permission.name());
        for (Map.Entry<Permission, JButton> entry : activeTabButtons.entrySet()) {
            boolean active = entry.getKey() == permission;
            JButton btn = entry.getValue();
            btn.setBackground(active ? LunenTheme.PRIMARY : LunenTheme.BG_CARD);
            btn.setForeground(active ? Color.WHITE : LunenTheme.TEXT_PRIMARY);
            btn.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(active ? LunenTheme.PRIMARY : LunenTheme.BORDER_STRONG, 1, true),
                    BorderFactory.createEmptyBorder(8, 16, 8, 16)
            ));
        }

        Runnable refreshHook = moduleRefreshHooks.get(permission);
        if (refreshHook != null) {
            refreshHook.run();
        }
        revalidateAndRepaint();
    }

    private JPanel buildModuleBridgePlaceholder(String title, Permission permission, String description) {
        JPanel card = LunenComponents.createCardPanel(new BorderLayout(), 28);
        JPanel inner = new JPanel();
        inner.setOpaque(false);
        inner.setLayout(new BoxLayout(inner, BoxLayout.Y_AXIS));

        JLabel badge = new JLabel("RBAC Yetkisi Aktif · " + permission.name());
        badge.setFont(LunenTheme.FONT_SMALL_BOLD);
        badge.setForeground(LunenTheme.INFO);
        badge.setBackground(LunenTheme.INFO_SOFT);
        badge.setOpaque(true);
        badge.setBorder(BorderFactory.createEmptyBorder(4, 10, 4, 10));
        badge.setAlignmentX(LEFT_ALIGNMENT);

        JLabel heading = new JLabel(title);
        heading.setFont(LunenTheme.FONT_H2);
        heading.setForeground(LunenTheme.TEXT_PRIMARY);
        heading.setAlignmentX(LEFT_ALIGNMENT);

        JLabel desc = new JLabel("<html><body style='width:580px'>" + description + "</body></html>");
        desc.setFont(LunenTheme.FONT_BODY);
        desc.setForeground(LunenTheme.TEXT_SECONDARY);
        desc.setAlignmentX(LEFT_ALIGNMENT);

        inner.add(badge);
        inner.add(Box.createVerticalStrut(12));
        inner.add(heading);
        inner.add(Box.createVerticalStrut(8));
        inner.add(desc);

        card.add(inner, BorderLayout.CENTER);
        card.setPreferredSize(new Dimension(600, 190));
        return card;
    }

    private JPanel buildInfoCard(String title, String message) {
        JPanel card = LunenComponents.createCardPanel(new BorderLayout(0, 8), 28);
        JLabel h = new JLabel(title);
        h.setFont(LunenTheme.FONT_H2);
        h.setForeground(LunenTheme.DANGER);
        JLabel m = new JLabel(message);
        m.setFont(LunenTheme.FONT_BODY);
        m.setForeground(LunenTheme.TEXT_SECONDARY);
        card.add(h, BorderLayout.NORTH);
        card.add(m, BorderLayout.CENTER);
        return card;
    }

    private void revalidateAndRepaint() {
        tabBar.revalidate();
        tabHost.revalidate();
        page.revalidate();
        revalidate();
        repaint();
    }

    public BannerManagementPanel getBannerManagementPanel() {
        return bannerManagementPanel;
    }

    public LunenFooter getFooter() {
        return footer;
    }

    public void setOnBackToStore(Runnable onBackToStore) {
        this.onBackToStore = onBackToStore;
    }

    public void setOnLogout(Runnable onLogout) {
        this.onLogout = onLogout;
    }

    public void setOnBannersChanged(Runnable onBannersChanged) {
        bannerManagementPanel.setOnBannersChanged(onBannersChanged);
    }

    /** Yalnızca aktif sekmenin doğal yüksekliğini raporlayan CardLayout. */
    private static class ActiveOnlyCardLayout extends CardLayout {
        @Override
        public Dimension preferredLayoutSize(Container parent) {
            synchronized (parent.getTreeLock()) {
                Insets insets = parent.getInsets();
                for (int i = 0; i < parent.getComponentCount(); i++) {
                    Component c = parent.getComponent(i);
                    if (c.isVisible()) {
                        int availW = Math.max(240, parent.getWidth() - insets.left - insets.right);
                        if (c.getWidth() != availW || c.getHeight() <= 0) {
                            c.setSize(availW, Math.max(1, c.getHeight()));
                        }
                        Dimension d = c.getPreferredSize();
                        return new Dimension(
                                d.width + insets.left + insets.right,
                                d.height + insets.top + insets.bottom
                        );
                    }
                }
                return super.preferredLayoutSize(parent);
            }
        }
    }
}
