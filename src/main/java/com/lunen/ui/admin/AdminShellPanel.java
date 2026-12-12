package com.lunen.ui.admin;

import com.lunen.dao.BannerDAO;
import com.lunen.model.User;
import com.lunen.security.Permission;
import com.lunen.security.SessionManager;
import com.lunen.ui.theme.LunenComponents;
import com.lunen.ui.theme.LunenIcons;
import com.lunen.ui.theme.LunenTheme;
import com.lunen.ui.theme.ResponsiveWrapPanel;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.Scrollable;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Insets;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Tüm yetkili personel rolleri (ADMIN, EDITOR, PRODUCT_MANAGER, ORDER_OPERATOR) için
 * mağaza vitrininden tamamen ayrılmış, tam ekran tek pencere (SPA) yönetim uygulaması kabuğu.
 * Üstte yalnızca {@link LunenAdminHeader} yer alır; mağaza üst çubuğu, tekrar eden alt sekme barı
 * veya mağaza footer'ı bu kabukta bulunmaz.
 */
public class AdminShellPanel extends JPanel {

    public static final String TAB_OVERVIEW = "OVERVIEW";
    private static final int MAX_WORKSPACE_WIDTH = 1440;

    private final LunenAdminHeader adminHeader;
    private final ViewportWorkspaceContainer workspaceContainer;
    private final ActiveOnlyCardLayout tabCards;
    private final JPanel tabHost;

    private final BannerManagementPanel bannerManagementPanel;
    private final Map<Permission, JComponent> registeredModules = new EnumMap<>(Permission.class);
    private final Map<Permission, Runnable> moduleRefreshHooks = new EnumMap<>(Permission.class);
    private final Set<String> activeTabKeys = new LinkedHashSet<>();

    private JComponent customOverviewPanel;
    private Runnable overviewRefreshHook;

    private Integer lastSessionUserId;
    private String currentTabKey;

    private Runnable onBackToStore;
    private Runnable onLogout;

    public AdminShellPanel(BannerDAO bannerDAO) {
        super(new BorderLayout());
        setBackground(LunenTheme.BG_PAGE);

        this.bannerManagementPanel = new BannerManagementPanel(bannerDAO);
        registerModulePanel(Permission.MANAGE_BANNERS, bannerManagementPanel, bannerManagementPanel::refreshData);

        // 1. Özel Tam Ekran Yönetim Üst Çubuğu (LunenAdminHeader)
        this.adminHeader = new LunenAdminHeader();
        this.adminHeader.setOnBrandClick(() -> selectTabByKey(TAB_OVERVIEW));
        this.adminHeader.setOnTabSelected(this::selectTabByKey);
        this.adminHeader.setOnViewStoreClick(() -> {
            if (onBackToStore != null) {
                onBackToStore.run();
            }
        });
        this.adminHeader.setOnLogoutConfirmed(() -> {
            if (onLogout != null) {
                onLogout.run();
            }
        });

        // 2. Aktif Sekme Çalışma Alanı (Geniş ekranda tam yükseklik doldurur, dar ekranda dikey kayar)
        this.tabCards = new ActiveOnlyCardLayout();
        this.tabHost = new JPanel(tabCards);
        this.tabHost.setOpaque(false);

        this.workspaceContainer = new ViewportWorkspaceContainer(tabHost, MAX_WORKSPACE_WIDTH);
        JScrollPane workspaceScroll = LunenComponents.createCleanScrollPane(workspaceContainer);

        add(adminHeader, BorderLayout.NORTH);
        add(workspaceScroll, BorderLayout.CENTER);
    }

    /**
     * Yönetim modüllerini belirli bir Permission yetkisine bağlar.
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
     * Aşama 3'te eklenecek canlı Genel Bakış (Dashboard) panelini bağlamak için kanca.
     */
    public void registerOverviewPanel(JComponent panel, Runnable onTabOpened) {
        this.customOverviewPanel = panel;
        this.overviewRefreshHook = onTabOpened;
    }

    /**
     * Aktif personel oturumunun yetkilerine göre üst menü sekmelerini ve içerik kartlarını oluşturur.
     */
    public void refreshForCurrentUser() {
        SessionManager sm = SessionManager.getInstance();
        User user = sm.getCurrentUser();

        tabHost.removeAll();
        activeTabKeys.clear();
        adminHeader.setStaffUser(user);

        if (user == null || !user.canAccessAdminPanel()) {
            lastSessionUserId = null;
            currentTabKey = null;
            adminHeader.setTabs(List.of());
            tabHost.add(buildAccessDeniedCard(), "EMPTY");
            tabCards.show(tabHost, "EMPTY");
            revalidateAndRepaint();
            return;
        }

        boolean isSameSession = (lastSessionUserId != null && lastSessionUserId == user.getId());
        lastSessionUserId = user.getId();

        List<LunenAdminHeader.NavTabItem> navItems = new ArrayList<>();
        List<LunenAdminHeader.NavTabItem> quickModuleItems = new ArrayList<>();

        // 1. Genel Bakış (Tüm personel rollerine açık)
        navItems.add(new LunenAdminHeader.NavTabItem(TAB_OVERVIEW, "Genel Bakış"));
        activeTabKeys.add(TAB_OVERVIEW);

        // 2. Permission Bazlı Yönetim Sekmeleri
        maybeRegisterAuthorizedTab(
                user, Permission.MANAGE_BANNERS, "Duyuru & Bannerlar",
                "Mağaza vitrini kampanya ve duyuru banner yönetimi modülü.",
                navItems, quickModuleItems
        );
        maybeRegisterAuthorizedTab(
                user, Permission.MANAGE_PRODUCTS, "Ürün & Stok",
                "Ürün kataloğu, dinamik seçenek grupları, varyant fiyatlandırma ve stok yönetimi modülü.",
                navItems, quickModuleItems
        );
        maybeRegisterAuthorizedTab(
                user, Permission.MANAGE_ORDERS, "Siparişler",
                "Sipariş operasyonları, State Pattern durum geçişleri ve Observer kritik stok uyarıları modülü.",
                navItems, quickModuleItems
        );
        maybeRegisterAuthorizedTab(
                user, Permission.MANAGE_CATEGORIES, "Kategoriler",
                "Mağaza ürün kategorileri oluşturma, düzenleme ve veri bütünlüğü korumalı silme modülü.",
                navItems, quickModuleItems
        );
        maybeRegisterAuthorizedTab(
                user, Permission.MANAGE_USERS, "Kullanıcı & Roller",
                "Aşama 3 entegrasyon noktası: Müşteri ve personel hesaplarını listeleme, yeni personel oluşturma ve rol/yetki atama ekranı bu sekmede yer alacaktır.",
                navItems, quickModuleItems
        );

        JComponent overviewComp = customOverviewPanel != null
                ? customOverviewPanel
                : buildOverviewPlaceholder(user, quickModuleItems);
        tabHost.add(overviewComp, TAB_OVERVIEW);

        adminHeader.setTabs(navItems);

        String targetKey = (isSameSession && currentTabKey != null && activeTabKeys.contains(currentTabKey))
                ? currentTabKey
                : TAB_OVERVIEW;
        selectTabByKey(targetKey);
    }

    private void maybeRegisterAuthorizedTab(User user, Permission permission, String tabTitle,
                                            String placeholderDesc,
                                            List<LunenAdminHeader.NavTabItem> navItems,
                                            List<LunenAdminHeader.NavTabItem> quickModuleItems) {
        if (!user.hasPermission(permission)) {
            return;
        }
        String key = permission.name();
        LunenAdminHeader.NavTabItem item = new LunenAdminHeader.NavTabItem(key, tabTitle);
        navItems.add(item);
        quickModuleItems.add(item);
        activeTabKeys.add(key);

        JComponent module = registeredModules.get(permission);
        if (module == null) {
            module = buildModulePlaceholderCard(tabTitle, permission, placeholderDesc);
        }
        tabHost.add(module, key);
    }

    public void selectTab(Permission permission) {
        if (permission != null) {
            selectTabByKey(permission.name());
        }
    }

    public void selectTabByKey(String tabKey) {
        if (tabKey == null || !activeTabKeys.contains(tabKey)) {
            return;
        }
        this.currentTabKey = tabKey;
        adminHeader.setActiveTab(tabKey);
        tabCards.show(tabHost, tabKey);

        if (TAB_OVERVIEW.equals(tabKey)) {
            if (overviewRefreshHook != null) {
                overviewRefreshHook.run();
            }
        } else {
            try {
                Permission perm = Permission.valueOf(tabKey);
                Runnable hook = moduleRefreshHooks.get(perm);
                if (hook != null) {
                    hook.run();
                }
            } catch (IllegalArgumentException ignored) {
            }
        }

        revalidateAndRepaint();
    }

    private JPanel buildOverviewPlaceholder(User user, List<LunenAdminHeader.NavTabItem> quickModules) {
        JPanel wrapper = new JPanel(new BorderLayout());
        wrapper.setOpaque(false);

        JPanel stack = new JPanel();
        stack.setOpaque(false);
        stack.setLayout(new BoxLayout(stack, BoxLayout.Y_AXIS));

        // Karşılama & Aşama 3 Bilgilendirme Kartı
        JPanel heroCard = LunenComponents.createCardPanel(new BorderLayout(0, 14), 28);
        heroCard.setAlignmentX(Component.LEFT_ALIGNMENT);

        JPanel textCol = new JPanel();
        textCol.setOpaque(false);
        textCol.setLayout(new BoxLayout(textCol, BoxLayout.Y_AXIS));

        JLabel pill = new JLabel("YÖNETİM UYGULAMASI · GENEL BAKIŞ");
        pill.setFont(LunenTheme.FONT_SMALL_BOLD);
        pill.setForeground(LunenTheme.ACCENT);
        pill.setBackground(new Color(0xF3, 0xF0, 0xFF));
        pill.setOpaque(true);
        pill.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(0xDD, 0xD6, 0xFE)),
                BorderFactory.createEmptyBorder(4, 10, 4, 10)
        ));
        pill.setAlignmentX(Component.LEFT_ALIGNMENT);

        String fullName = (user.getFullName() != null && !user.getFullName().isBlank())
                ? user.getFullName()
                : "Personel";
        JLabel welcomeTitle = new JLabel("Hoş geldiniz, " + fullName);
        welcomeTitle.setFont(LunenTheme.FONT_H1);
        welcomeTitle.setForeground(LunenTheme.TEXT_PRIMARY);
        welcomeTitle.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel subtitle = new JLabel(
                "<html><body style='width:680px'>Aktif rolünüz: <b>" + user.getRoleDisplayName()
                        + "</b>. Canlı satış metrikleri, sipariş özetleri ve kritik stok göstergelerini içeren "
                        + "Genel Bakış panosu <b>Aşama 3</b> kapsamında bu alanda yer alacaktır. "
                        + "Yetkili olduğunuz yönetim modüllerine üst menüden veya aşağıdaki hızlı erişim kartlarından geçebilirsiniz.</body></html>"
        );
        subtitle.setFont(LunenTheme.FONT_BODY);
        subtitle.setForeground(LunenTheme.TEXT_SECONDARY);
        subtitle.setAlignmentX(Component.LEFT_ALIGNMENT);

        textCol.add(pill);
        textCol.add(Box.createVerticalStrut(12));
        textCol.add(welcomeTitle);
        textCol.add(Box.createVerticalStrut(8));
        textCol.add(subtitle);
        heroCard.add(textCol, BorderLayout.CENTER);

        // Hızlı Modül Geçiş Kartları
        if (!quickModules.isEmpty()) {
            ResponsiveWrapPanel quickRow = new ResponsiveWrapPanel(FlowLayout.LEFT, 14, 14);
            quickRow.setOpaque(false);
            quickRow.setAlignmentX(Component.LEFT_ALIGNMENT);

            for (LunenAdminHeader.NavTabItem mod : quickModules) {
                JPanel modCard = LunenComponents.createCardPanel(new BorderLayout(0, 10), 20);
                modCard.setPreferredSize(new Dimension(255, 132));

                JLabel modTitle = new JLabel(mod.title(), LunenIcons.grid(16, LunenTheme.ACCENT), JLabel.LEFT);
                modTitle.setIconTextGap(8);
                modTitle.setFont(LunenTheme.FONT_H3);
                modTitle.setForeground(LunenTheme.TEXT_PRIMARY);

                JLabel modHint = new JLabel("Modülü açmak ve kayıtları yönetmek için tıklayın.");
                modHint.setFont(LunenTheme.FONT_SMALL);
                modHint.setForeground(LunenTheme.TEXT_SECONDARY);

                JButton openBtn = LunenComponents.createSecondaryButton(mod.title() + " →");
                openBtn.setFont(LunenTheme.FONT_SMALL_BOLD);
                openBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
                openBtn.addActionListener(e -> selectTabByKey(mod.key()));

                JPanel btnWrap = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
                btnWrap.setOpaque(false);
                btnWrap.add(openBtn);

                modCard.add(modTitle, BorderLayout.NORTH);
                modCard.add(modHint, BorderLayout.CENTER);
                modCard.add(btnWrap, BorderLayout.SOUTH);
                quickRow.add(modCard);
            }

            stack.add(heroCard);
            stack.add(Box.createVerticalStrut(18));
            stack.add(quickRow);
        } else {
            stack.add(heroCard);
        }

        wrapper.add(stack, BorderLayout.NORTH);
        return wrapper;
    }

    private JPanel buildModulePlaceholderCard(String title, Permission permission, String description) {
        JPanel wrapper = new JPanel(new BorderLayout());
        wrapper.setOpaque(false);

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
        badge.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel heading = new JLabel(title);
        heading.setFont(LunenTheme.FONT_H2);
        heading.setForeground(LunenTheme.TEXT_PRIMARY);
        heading.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel desc = new JLabel("<html><body style='width:640px'>" + description + "</body></html>");
        desc.setFont(LunenTheme.FONT_BODY);
        desc.setForeground(LunenTheme.TEXT_SECONDARY);
        desc.setAlignmentX(Component.LEFT_ALIGNMENT);

        inner.add(badge);
        inner.add(Box.createVerticalStrut(12));
        inner.add(heading);
        inner.add(Box.createVerticalStrut(8));
        inner.add(desc);

        card.add(inner, BorderLayout.CENTER);
        wrapper.add(card, BorderLayout.NORTH);
        return wrapper;
    }

    private JPanel buildAccessDeniedCard() {
        JPanel wrapper = new JPanel(new BorderLayout());
        wrapper.setOpaque(false);

        JPanel card = LunenComponents.createCardPanel(new BorderLayout(0, 8), 28);
        JLabel h = new JLabel("Erişim Engellendi");
        h.setFont(LunenTheme.FONT_H2);
        h.setForeground(LunenTheme.DANGER);
        JLabel m = new JLabel("Yönetim ekranına yalnızca yetkili personel hesapları erişebilir.");
        m.setFont(LunenTheme.FONT_BODY);
        m.setForeground(LunenTheme.TEXT_SECONDARY);
        card.add(h, BorderLayout.NORTH);
        card.add(m, BorderLayout.CENTER);

        wrapper.add(card, BorderLayout.NORTH);
        return wrapper;
    }

    private void revalidateAndRepaint() {
        tabHost.revalidate();
        workspaceContainer.revalidate();
        revalidate();
        repaint();
    }

    public LunenAdminHeader getAdminHeader() {
        return adminHeader;
    }

    public BannerManagementPanel getBannerManagementPanel() {
        return bannerManagementPanel;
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

    /**
     * Geniş ekranda içeriği maxWidth ortalı ve görünüm yüksekliğini %100 dolduracak şekilde yayan,
     * küçük pencerelerde ise içerik sıkışmadan dikey kaydırmayı devreye sokan çalışma alanı konteyneri.
     */
    private static final class ViewportWorkspaceContainer extends JPanel implements Scrollable {
        private final JComponent content;
        private final int maxWidth;
        private static final int PAD_TOP = 20;
        private static final int PAD_BOTTOM = 22;
        private static final int PAD_SIDE = 24;

        ViewportWorkspaceContainer(JComponent content, int maxWidth) {
            super(null);
            this.content = content;
            this.maxWidth = maxWidth;
            setBackground(LunenTheme.BG_PAGE);
            add(content);
        }

        private int resolveContentWidth(int containerWidth) {
            int w = containerWidth > 0 ? containerWidth : maxWidth;
            int avail = Math.max(320, w - PAD_SIDE * 2);
            return Math.min(avail, maxWidth);
        }

        private int computeNaturalContentHeight(int targetWidth) {
            if (content.getWidth() != targetWidth) {
                content.setSize(targetWidth, Math.max(1, content.getHeight()));
            }
            return Math.max(content.getPreferredSize().height, content.getMinimumSize().height);
        }

        @Override
        public Dimension getPreferredSize() {
            int containerW = getWidth();
            if (containerW <= 0 && getParent() != null) {
                containerW = getParent().getWidth();
            }
            int contentW = resolveContentWidth(containerW);
            int naturalH = computeNaturalContentHeight(contentW) + PAD_TOP + PAD_BOTTOM;
            int viewportH = getParent() != null ? getParent().getHeight() : 0;
            return new Dimension(Math.max(containerW, 640), Math.max(naturalH, viewportH));
        }

        @Override
        public void doLayout() {
            int containerW = getWidth();
            int containerH = getHeight();
            int contentW = resolveContentWidth(containerW);
            int x = Math.max(PAD_SIDE, (containerW - contentW) / 2);
            int availH = Math.max(240, containerH - PAD_TOP - PAD_BOTTOM);
            int naturalH = computeNaturalContentHeight(contentW);
            int targetH = Math.max(availH, naturalH);
            content.setBounds(x, PAD_TOP, contentW, targetH);
            content.doLayout();
        }

        @Override
        public Dimension getPreferredScrollableViewportSize() {
            return getPreferredSize();
        }

        @Override
        public int getScrollableUnitIncrement(Rectangle visibleRect, int orientation, int direction) {
            return 24;
        }

        @Override
        public int getScrollableBlockIncrement(Rectangle visibleRect, int orientation, int direction) {
            return 120;
        }

        @Override
        public boolean getScrollableTracksViewportWidth() {
            return true;
        }

        @Override
        public boolean getScrollableTracksViewportHeight() {
            if (getParent() == null) {
                return false;
            }
            int contentW = resolveContentWidth(getParent().getWidth());
            int requiredH = computeNaturalContentHeight(contentW) + PAD_TOP + PAD_BOTTOM;
            return getParent().getHeight() >= requiredH;
        }
    }

    /** Yalnızca aktif sekmenin doğal boyutunu hesaplayan CardLayout. */
    private static final class ActiveOnlyCardLayout extends CardLayout {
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
