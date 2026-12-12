package com.lunen.ui.admin;

import com.lunen.model.User;
import com.lunen.ui.theme.LunenComponents;
import com.lunen.ui.theme.LunenIcons;
import com.lunen.ui.theme.LunenTheme;
import com.lunen.ui.theme.ResponsiveWrapPanel;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Insets;
import java.awt.LayoutManager;
import java.awt.RenderingHints;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Yönetim uygulamasına (ADMIN_SHELL) özel tam ekran üst menü çubuğu:
 * - Sol: Kırpılmış LUNEN marka logosu + zarif "Yönetim" rozeti
 * - Orta: Aktif personelin Permission yetkilerine göre dinamik oluşan vurgulu sekme başlıkları
 * - Sağ: "Mağazayı Gör" önizleme geçişi + Personel Adı · Rol Rozeti + Onaylı "Çıkış Yap" aksiyonu
 */
public class LunenAdminHeader extends JPanel {

    public record NavTabItem(String key, String title) {
    }

    private final JPanel leftGroup;
    private final ResponsiveWrapPanel navBar;
    private final JPanel rightGroup;

    private final JLabel staffNameLabel;
    private final JLabel staffDotLabel;
    private final JLabel staffRoleLabel;
    private final LunenComponents.RoundedPanel identityChip;

    private final Map<String, AdminTabButton> tabButtons = new LinkedHashMap<>();
    private String activeTabKey;
    private boolean lastTwoRowState = false;

    private Consumer<String> onTabSelected;
    private Runnable onBrandClick;
    private Runnable onViewStoreClick;
    private Runnable onLogoutConfirmed;

    public LunenAdminHeader() {
        setBackground(LunenTheme.BG_CARD);
        setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, LunenTheme.BORDER),
                BorderFactory.createEmptyBorder(10, 20, 10, 20)
        ));
        setLayout(new ResponsiveAdminHeaderLayout());

        // 1. Sol Grup: Kırpılmış LUNEN Logosu + "Yönetim" Rozeti
        leftGroup = new JPanel();
        leftGroup.setOpaque(false);
        leftGroup.setLayout(new BoxLayout(leftGroup, BoxLayout.X_AXIS));

        JButton brandBtn;
        Icon logoIcon = LunenIcons.brandLogo(30);
        if (logoIcon != null) {
            brandBtn = new JButton(logoIcon);
        } else {
            brandBtn = new JButton("LUNEN", LunenIcons.logo(20, LunenTheme.PRIMARY));
            brandBtn.setFont(LunenTheme.FONT_BRAND);
            brandBtn.setForeground(LunenTheme.PRIMARY);
            brandBtn.setIconTextGap(8);
        }
        brandBtn.setToolTipText("LUNEN Yönetim — Genel Bakış");
        brandBtn.setContentAreaFilled(false);
        brandBtn.setBorderPainted(false);
        brandBtn.setFocusPainted(false);
        brandBtn.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 0));
        brandBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        brandBtn.addActionListener(e -> {
            if (onBrandClick != null) {
                onBrandClick.run();
            }
        });

        LunenComponents.RoundedPanel adminBadge = new LunenComponents.RoundedPanel(
                new FlowLayout(FlowLayout.CENTER, 0, 0),
                10,
                new Color(0xF3, 0xF0, 0xFF),
                new Color(0xDD, 0xD6, 0xFE)
        );
        adminBadge.setBorder(BorderFactory.createEmptyBorder(3, 9, 3, 9));
        JLabel badgeText = new JLabel("Yönetim");
        badgeText.setFont(LunenTheme.FONT_SMALL_BOLD);
        badgeText.setForeground(LunenTheme.ACCENT);
        adminBadge.add(badgeText);

        leftGroup.add(brandBtn);
        leftGroup.add(Box.createHorizontalStrut(10));
        leftGroup.add(adminBadge);

        // 2. Orta Grup: Dinamik RBAC Menü Başlıkları
        navBar = new ResponsiveWrapPanel(FlowLayout.CENTER, 4, 4);
        navBar.setOpaque(false);

        // 3. Sağ Grup: Mağazayı Gör + Personel Adı · Rol Rozeti + Çıkış Yap
        rightGroup = new JPanel();
        rightGroup.setOpaque(false);
        rightGroup.setLayout(new BoxLayout(rightGroup, BoxLayout.X_AXIS));

        JButton viewStoreBtn = createHeaderOutlineButton(
                "Mağazayı Gör",
                LunenTheme.TEXT_PRIMARY,
                LunenTheme.BG_CARD,
                LunenTheme.BG_SUBTLE,
                LunenTheme.BORDER_STRONG
        );
        viewStoreBtn.setToolTipText("Mağaza vitrinini müşterinin gördüğü şekilde önizle");
        viewStoreBtn.addActionListener(e -> {
            if (onViewStoreClick != null) {
                onViewStoreClick.run();
            }
        });

        identityChip = new LunenComponents.RoundedPanel(
                new FlowLayout(FlowLayout.CENTER, 0, 0),
                16,
                LunenTheme.BG_SUBTLE,
                LunenTheme.BORDER
        );
        identityChip.setBorder(BorderFactory.createEmptyBorder(6, 11, 6, 11));

        JPanel identityInner = new JPanel();
        identityInner.setOpaque(false);
        identityInner.setLayout(new BoxLayout(identityInner, BoxLayout.X_AXIS));

        JLabel userIconLbl = new JLabel(LunenIcons.user(14, LunenTheme.TEXT_SECONDARY));
        staffNameLabel = new JLabel("Personel");
        staffNameLabel.setFont(LunenTheme.FONT_SMALL_BOLD);
        staffNameLabel.setForeground(LunenTheme.TEXT_PRIMARY);

        staffDotLabel = new JLabel(" · ");
        staffDotLabel.setFont(LunenTheme.FONT_SMALL_BOLD);
        staffDotLabel.setForeground(LunenTheme.TEXT_MUTED);

        staffRoleLabel = new JLabel("Yetkili");
        staffRoleLabel.setFont(LunenTheme.FONT_SMALL_BOLD);
        staffRoleLabel.setForeground(LunenTheme.ACCENT);

        identityInner.add(userIconLbl);
        identityInner.add(Box.createHorizontalStrut(6));
        identityInner.add(staffNameLabel);
        identityInner.add(staffDotLabel);
        identityInner.add(staffRoleLabel);
        identityChip.add(identityInner);

        JButton logoutBtn = createHeaderOutlineButton(
                "Çıkış Yap",
                LunenTheme.DANGER,
                LunenTheme.BG_CARD,
                LunenTheme.DANGER_SOFT,
                new Color(0xFE, 0xCA, 0xCA)
        );
        logoutBtn.addActionListener(e -> {
            int res = JOptionPane.showConfirmDialog(
                    this,
                    "Personel oturumunuzu kapatıp mağaza misafir görünümüne dönmek istiyor musunuz?",
                    "Çıkış Yap",
                    JOptionPane.YES_NO_OPTION,
                    JOptionPane.QUESTION_MESSAGE
            );
            if (res == JOptionPane.YES_OPTION && onLogoutConfirmed != null) {
                onLogoutConfirmed.run();
            }
        });

        rightGroup.add(viewStoreBtn);
        rightGroup.add(Box.createHorizontalStrut(8));
        rightGroup.add(identityChip);
        rightGroup.add(Box.createHorizontalStrut(8));
        rightGroup.add(logoutBtn);

        add(leftGroup);
        add(navBar);
        add(rightGroup);

        addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                boolean twoRow = shouldUseTwoRowLayout(getWidth());
                if (twoRow != lastTwoRowState) {
                    lastTwoRowState = twoRow;
                    revalidate();
                    if (getParent() != null) {
                        getParent().revalidate();
                        getParent().repaint();
                    }
                }
            }
        });
    }

    public void setStaffUser(User user) {
        if (user == null || !user.canAccessAdminPanel()) {
            staffNameLabel.setText("Yetkisiz");
            staffRoleLabel.setText("Erişim Yok");
            identityChip.setToolTipText(null);
        } else {
            String fullName = (user.getFullName() != null && !user.getFullName().isBlank())
                    ? user.getFullName().trim()
                    : "Personel #" + user.getId();
            String roleName = (user.getRoleDisplayName() != null && !user.getRoleDisplayName().isBlank())
                    ? user.getRoleDisplayName().trim()
                    : String.valueOf(user.getRole());
            staffNameLabel.setText(fullName);
            staffRoleLabel.setText(roleName);
            identityChip.setToolTipText(fullName + " (" + user.getEmail() + ") — " + roleName);
        }
        identityChip.revalidate();
        rightGroup.revalidate();
        revalidate();
        repaint();
    }

    public void setTabs(List<NavTabItem> items) {
        navBar.removeAll();
        tabButtons.clear();
        activeTabKey = null;

        if (items != null) {
            for (NavTabItem item : items) {
                AdminTabButton btn = new AdminTabButton(item.title());
                btn.addActionListener(e -> {
                    if (onTabSelected != null) {
                        onTabSelected.accept(item.key());
                    }
                });
                tabButtons.put(item.key(), btn);
                navBar.add(btn);
            }
        }
        navBar.revalidate();
        revalidate();
        repaint();
    }

    public void setActiveTab(String key) {
        this.activeTabKey = key;
        for (Map.Entry<String, AdminTabButton> entry : tabButtons.entrySet()) {
            entry.getValue().setActiveTab(entry.getKey().equals(key));
        }
        navBar.repaint();
    }

    public String getActiveTabKey() {
        return activeTabKey;
    }

    public void setOnTabSelected(Consumer<String> onTabSelected) {
        this.onTabSelected = onTabSelected;
    }

    public void setOnBrandClick(Runnable onBrandClick) {
        this.onBrandClick = onBrandClick;
    }

    public void setOnViewStoreClick(Runnable onViewStoreClick) {
        this.onViewStoreClick = onViewStoreClick;
    }

    public void setOnLogoutConfirmed(Runnable onLogoutConfirmed) {
        this.onLogoutConfirmed = onLogoutConfirmed;
    }

    private int computeSingleLineNavWidth() {
        int total = 0;
        int count = navBar.getComponentCount();
        for (int i = 0; i < count; i++) {
            total += navBar.getComponent(i).getPreferredSize().width;
        }
        if (count > 0) {
            total += (count + 1) * 4;
        }
        return total;
    }

    private boolean shouldUseTwoRowLayout(int containerWidth) {
        if (containerWidth <= 0 || navBar.getComponentCount() == 0) {
            return false;
        }
        Insets in = getInsets();
        int innerW = containerWidth - in.left - in.right;
        int needed = leftGroup.getPreferredSize().width
                + computeSingleLineNavWidth()
                + rightGroup.getPreferredSize().width
                + 28;
        return innerW < needed;
    }

    private JButton createHeaderOutlineButton(String text, Color fg, Color bg, Color hoverBg, Color borderCol) {
        JButton btn = new JButton(text) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                RoundRectangle2D rect = new RoundRectangle2D.Float(0.5f, 0.5f, getWidth() - 1f, getHeight() - 1f, 14, 14);
                g2.setColor(getModel().isRollover() ? hoverBg : bg);
                g2.fill(rect);
                g2.setColor(borderCol);
                g2.setStroke(new BasicStroke(1f));
                g2.draw(rect);
                g2.dispose();
                super.paintComponent(g);
            }
        };
        btn.setFont(LunenTheme.FONT_SMALL_BOLD);
        btn.setForeground(fg);
        btn.setOpaque(false);
        btn.setContentAreaFilled(false);
        btn.setBorderPainted(false);
        btn.setFocusPainted(false);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        btn.setBorder(BorderFactory.createEmptyBorder(7, 12, 7, 12));
        return btn;
    }

    /**
     * Aktif sekmeyi yüksek kontrastlı koyu kapsül olarak net şekilde vurgulayan üst menü sekme butonu.
     */
    private static final class AdminTabButton extends JButton {
        private boolean activeTab = false;

        AdminTabButton(String title) {
            super(title);
            setFont(LunenTheme.FONT_SMALL_BOLD);
            setForeground(LunenTheme.TEXT_SECONDARY);
            setOpaque(false);
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setBorder(BorderFactory.createEmptyBorder(7, 11, 7, 11));
            addMouseListener(new MouseAdapter() {
                @Override
                public void mouseEntered(MouseEvent e) {
                    repaint();
                }

                @Override
                public void mouseExited(MouseEvent e) {
                    repaint();
                }
            });
        }

        void setActiveTab(boolean active) {
            this.activeTab = active;
            setForeground(active ? Color.WHITE : LunenTheme.TEXT_SECONDARY);
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            RoundRectangle2D pill = new RoundRectangle2D.Float(0.5f, 0.5f, getWidth() - 1f, getHeight() - 1f, 12, 12);
            if (activeTab) {
                g2.setColor(LunenTheme.PRIMARY);
                g2.fill(pill);
                setForeground(Color.WHITE);
            } else if (getModel().isRollover()) {
                g2.setColor(LunenTheme.BG_SUBTLE);
                g2.fill(pill);
                setForeground(LunenTheme.TEXT_PRIMARY);
            } else {
                setForeground(LunenTheme.TEXT_SECONDARY);
            }
            g2.dispose();
            super.paintComponent(g);
        }
    }

    /**
     * Geniş ekranda tek satırda (Sol Logo | Tam Ortalı Sekmeler | Sağ Aksiyonlar),
     * dar ekranda ise iki satırda hiçbir öğeyi kesmeden hizalayan duyarlı düzen.
     */
    private final class ResponsiveAdminHeaderLayout implements LayoutManager {
        @Override
        public void addLayoutComponent(String name, Component comp) {
        }

        @Override
        public void removeLayoutComponent(Component comp) {
        }

        @Override
        public Dimension preferredLayoutSize(Container parent) {
            Insets in = parent.getInsets();
            int w = parent.getWidth();
            Dimension leftDim = leftGroup.getPreferredSize();
            Dimension rightDim = rightGroup.getPreferredSize();
            int topRowH = Math.max(36, Math.max(leftDim.height, rightDim.height));

            if (shouldUseTwoRowLayout(w)) {
                int innerW = Math.max(320, w - in.left - in.right);
                navBar.setSize(innerW, Math.max(1, navBar.getHeight()));
                int navH = navBar.getPreferredSize().height;
                return new Dimension(960, topRowH + 8 + navH + in.top + in.bottom);
            }

            int singleH = Math.max(topRowH, navBar.getPreferredSize().height);
            return new Dimension(1120, singleH + in.top + in.bottom);
        }

        @Override
        public Dimension minimumLayoutSize(Container parent) {
            return new Dimension(760, 56);
        }

        @Override
        public void layoutContainer(Container parent) {
            Insets in = parent.getInsets();
            int w = parent.getWidth();
            int h = parent.getHeight();
            int innerW = Math.max(0, w - in.left - in.right);

            Dimension leftDim = leftGroup.getPreferredSize();
            Dimension rightDim = rightGroup.getPreferredSize();

            if (shouldUseTwoRowLayout(w)) {
                int topRowH = Math.max(leftDim.height, rightDim.height);
                int leftY = in.top + (topRowH - leftDim.height) / 2;
                leftGroup.setBounds(in.left, leftY, leftDim.width, leftDim.height);

                int rightX = Math.max(in.left + leftDim.width + 12, w - in.right - rightDim.width);
                int rightY = in.top + (topRowH - rightDim.height) / 2;
                rightGroup.setBounds(rightX, rightY, rightDim.width, rightDim.height);

                int navY = in.top + topRowH + 8;
                navBar.setSize(innerW, Math.max(1, navBar.getHeight()));
                int navH = navBar.getPreferredSize().height;
                navBar.setBounds(in.left, navY, innerW, navH);
            } else {
                int innerH = Math.max(0, h - in.top - in.bottom);
                int leftX = in.left;
                int leftY = in.top + (innerH - leftDim.height) / 2;
                leftGroup.setBounds(leftX, leftY, leftDim.width, leftDim.height);

                int rightX = Math.max(leftX + leftDim.width + 16, w - in.right - rightDim.width);
                int rightY = in.top + (innerH - rightDim.height) / 2;
                rightGroup.setBounds(rightX, rightY, rightDim.width, rightDim.height);

                int navSingleW = computeSingleLineNavWidth();
                int gapStart = leftX + leftDim.width + 12;
                int gapEnd = rightX - 12;
                int availW = Math.max(0, gapEnd - gapStart);
                int navW = Math.min(navSingleW, availW);

                int idealCenterX = (w - navW) / 2;
                int navX = Math.max(gapStart, Math.min(idealCenterX, gapEnd - navW));
                int navH = navBar.getPreferredSize().height;
                int navY = in.top + (innerH - navH) / 2;
                navBar.setBounds(navX, navY, navW, navH);
            }
        }
    }
}
