package com.lunen.ui.admin;

import com.lunen.dao.BannerDAO;
import com.lunen.dao.NotificationDAO;
import com.lunen.dao.OrderDAO;
import com.lunen.dao.ProductDAO;
import com.lunen.dao.ReviewDAO;
import com.lunen.dao.UserDAO;
import com.lunen.model.Banner;
import com.lunen.model.Notification;
import com.lunen.model.Order;
import com.lunen.model.OrderStatus;
import com.lunen.model.Product;
import com.lunen.model.ProductVariant;
import com.lunen.model.User;
import com.lunen.security.Permission;
import com.lunen.security.SessionManager;
import com.lunen.ui.theme.LunenComponents;
import com.lunen.ui.theme.LunenTheme;
import com.lunen.ui.theme.ResponsiveWrapPanel;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Rol bazlı KPI metrikleri, Son Siparişler, Canlı Stok & Operasyon Uyarıları ve Yorum Moderasyonu sunan Genel Bakış panosu.
 */
public class AdminDashboardPanel extends JPanel {

    private final OrderDAO orderDAO;
    private final ProductDAO productDAO;
    private final BannerDAO bannerDAO;
    private final UserDAO userDAO;
    private final NotificationDAO notificationDAO;
    private final ReviewDAO reviewDAO;
    private final Consumer<String> onNavigateTab;

    private final JLabel greetingLabel;
    private final JLabel roleSummaryLabel;
    private final ResponsiveWrapPanel kpiRow;

    private final JPanel middleContainer;
    private final JPanel reviewModerationCard;
    private final JTextField reviewSearchField;
    private final DefaultTableModel reviewTableModel;
    private final JTable reviewTable;
    private final JButton deleteReviewBtn;
    private final JLabel reviewStatusLabel;

    private List<ReviewDAO.ModerationReview> currentReviews = new ArrayList<>();

    public AdminDashboardPanel(OrderDAO orderDAO, ProductDAO productDAO, BannerDAO bannerDAO,
                               UserDAO userDAO, NotificationDAO notificationDAO, ReviewDAO reviewDAO,
                               Consumer<String> onNavigateTab) {
        super(new BorderLayout());
        this.orderDAO = orderDAO;
        this.productDAO = productDAO;
        this.bannerDAO = bannerDAO;
        this.userDAO = userDAO;
        this.notificationDAO = notificationDAO;
        this.reviewDAO = reviewDAO;
        this.onNavigateTab = onNavigateTab;
        setOpaque(false);

        JPanel stack = new JPanel();
        stack.setOpaque(false);
        stack.setLayout(new BoxLayout(stack, BoxLayout.Y_AXIS));

        // 1. Üst Başlık Satırı
        JPanel topBar = new JPanel(new BorderLayout(12, 4));
        topBar.setOpaque(false);
        topBar.setAlignmentX(Component.LEFT_ALIGNMENT);

        JPanel titleCol = new JPanel();
        titleCol.setOpaque(false);
        titleCol.setLayout(new BoxLayout(titleCol, BoxLayout.Y_AXIS));

        greetingLabel = new JLabel("Genel Bakış");
        greetingLabel.setFont(LunenTheme.FONT_H1);
        greetingLabel.setForeground(LunenTheme.TEXT_PRIMARY);
        greetingLabel.setAlignmentX(Component.LEFT_ALIGNMENT);

        roleSummaryLabel = new JLabel(" ");
        roleSummaryLabel.setFont(LunenTheme.FONT_BODY);
        roleSummaryLabel.setForeground(LunenTheme.TEXT_SECONDARY);
        roleSummaryLabel.setAlignmentX(Component.LEFT_ALIGNMENT);

        titleCol.add(greetingLabel);
        titleCol.add(Box.createVerticalStrut(3));
        titleCol.add(roleSummaryLabel);

        JButton refreshBtn = LunenComponents.createSecondaryButton("Verileri Yenile");
        refreshBtn.addActionListener(e -> refreshData());
        JPanel refreshWrap = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 4));
        refreshWrap.setOpaque(false);
        refreshWrap.add(refreshBtn);

        topBar.add(titleCol, BorderLayout.CENTER);
        topBar.add(refreshWrap, BorderLayout.EAST);

        // 2. Dinamik KPI Kartları Şeridi
        kpiRow = new ResponsiveWrapPanel(FlowLayout.LEFT, 14, 14);
        kpiRow.setOpaque(false);
        kpiRow.setAlignmentX(Component.LEFT_ALIGNMENT);

        // 3. Orta Özet Alanı (Son Siparişler / Bannerlar + Canlı Stok Uyarıları)
        middleContainer = new JPanel(new BorderLayout());
        middleContainer.setOpaque(false);
        middleContainer.setAlignmentX(Component.LEFT_ALIGNMENT);

        // 4. Alt Kart: Müşteri Yorumları Moderasyonu (MANAGE_PRODUCTS veya MANAGE_USERS)
        reviewModerationCard = LunenComponents.createCardPanel(new BorderLayout(0, 12), 20);
        reviewModerationCard.setAlignmentX(Component.LEFT_ALIGNMENT);

        JPanel revHeader = new JPanel(new BorderLayout(10, 0));
        revHeader.setOpaque(false);

        JLabel revTitle = new JLabel("Müşteri Yorumları Moderasyonu");
        revTitle.setFont(LunenTheme.FONT_H2);
        revTitle.setForeground(LunenTheme.TEXT_PRIMARY);

        JPanel revActions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        revActions.setOpaque(false);

        reviewSearchField = LunenComponents.createTextField("Ürün, müşteri veya yorum ara...");
        reviewSearchField.setPreferredSize(new Dimension(230, 34));
        reviewSearchField.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { loadReviews(); }
            @Override public void removeUpdate(DocumentEvent e) { loadReviews(); }
            @Override public void changedUpdate(DocumentEvent e) { loadReviews(); }
        });

        deleteReviewBtn = LunenComponents.createDangerButton("Seçili Yorumu Pasife Al");
        deleteReviewBtn.setEnabled(false);
        deleteReviewBtn.addActionListener(e -> handleDeleteReview());

        revActions.add(reviewSearchField);
        revActions.add(deleteReviewBtn);

        revHeader.add(revTitle, BorderLayout.WEST);
        revHeader.add(revActions, BorderLayout.EAST);

        reviewTableModel = new DefaultTableModel(
                new Object[]{"ID", "Ürün", "Müşteri", "Puan", "Yorum", "Tarih"}, 0
        ) {
            @Override public boolean isCellEditable(int row, int column) { return false; }
        };

        reviewTable = new JTable(reviewTableModel);
        LunenComponents.styleTable(reviewTable);
        reviewTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        reviewTable.getColumnModel().getColumn(0).setMaxWidth(48);
        reviewTable.getColumnModel().getColumn(0).setCellRenderer(AdminUiSupport.centeredCellRenderer());
        reviewTable.getColumnModel().getColumn(1).setPreferredWidth(180);
        reviewTable.getColumnModel().getColumn(2).setPreferredWidth(130);
        reviewTable.getColumnModel().getColumn(3).setMaxWidth(68);
        reviewTable.getColumnModel().getColumn(3).setCellRenderer(AdminUiSupport.centeredCellRenderer());
        reviewTable.getColumnModel().getColumn(4).setPreferredWidth(340);
        reviewTable.getColumnModel().getColumn(5).setPreferredWidth(120);
        reviewTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                deleteReviewBtn.setEnabled(reviewTable.getSelectedRow() >= 0);
            }
        });

        JScrollPane revScroll = new JScrollPane(reviewTable);
        revScroll.setColumnHeaderView(reviewTable.getTableHeader());
        revScroll.setBorder(BorderFactory.createLineBorder(LunenTheme.BORDER));
        revScroll.getViewport().setBackground(LunenTheme.BG_CARD);
        revScroll.setPreferredSize(new Dimension(600, 190));

        reviewStatusLabel = new JLabel(" ");
        reviewStatusLabel.setFont(LunenTheme.FONT_SMALL_BOLD);

        reviewModerationCard.add(revHeader, BorderLayout.NORTH);
        reviewModerationCard.add(revScroll, BorderLayout.CENTER);
        reviewModerationCard.add(reviewStatusLabel, BorderLayout.SOUTH);

        stack.add(topBar);
        stack.add(Box.createVerticalStrut(16));
        stack.add(kpiRow);
        stack.add(Box.createVerticalStrut(18));
        stack.add(middleContainer);
        stack.add(Box.createVerticalStrut(18));
        stack.add(reviewModerationCard);

        add(stack, BorderLayout.NORTH);
    }

    public void refreshData() {
        User user = SessionManager.getInstance().getCurrentUser();
        if (user == null || !user.canAccessAdminPanel()) {
            return;
        }

        greetingLabel.setText("Hoş geldiniz, " + user.getFullName());
        roleSummaryLabel.setText("Aktif Rol: " + user.getRoleDisplayName() + " · Mağaza operasyon özeti ve canlı uyarılar");

        boolean canOrders = user.hasPermission(Permission.MANAGE_ORDERS);
        boolean canProducts = user.hasPermission(Permission.MANAGE_PRODUCTS);
        boolean canUsers = user.hasPermission(Permission.MANAGE_USERS);
        boolean canBanners = user.hasPermission(Permission.MANAGE_BANNERS);

        kpiRow.removeAll();
        List<Order> allOrders = new ArrayList<>();
        List<ProductVariant> lowStockVariants = new ArrayList<>();

        if (canOrders) {
            allOrders = orderDAO.filterOrders(null, null, null, null);
            double totalRevenue = 0.0;
            int pendingCount = 0;
            for (Order o : allOrders) {
                if (o.getStatus() != OrderStatus.CANCELLED) {
                    totalRevenue += o.getTotalAmount();
                }
                if (o.getStatus() == OrderStatus.CREATED) {
                    pendingCount++;
                }
            }
            kpiRow.add(createKpiCard("Toplam Ciro", LunenTheme.formatPrice(totalRevenue),
                    "İptal hariç tüm siparişler", LunenTheme.ACCENT));
            kpiRow.add(createKpiCard("Onay Bekleyen", String.valueOf(pendingCount),
                    "CREATED durumundaki siparişler", pendingCount > 0 ? LunenTheme.WARNING : LunenTheme.SUCCESS));
            kpiRow.add(createKpiCard("Toplam Sipariş", String.valueOf(allOrders.size()),
                    "Sistemdeki tüm sipariş kayıtları", LunenTheme.PRIMARY));
        }

        if (canProducts) {
            List<Product> activeProducts = productDAO.getAllProducts(true);
            int criticalCount = 0;
            int outOfStockCount = 0;
            for (Product p : activeProducts) {
                for (ProductVariant v : productDAO.getVariantsByProductId(p.getId(), true)) {
                    if (v.getStock() <= 0) {
                        outOfStockCount++;
                        lowStockVariants.add(v);
                    } else if (v.getStock() < 10) {
                        criticalCount++;
                        lowStockVariants.add(v);
                    }
                }
            }
            kpiRow.add(createKpiCard("Aktif Ürün", String.valueOf(activeProducts.size()),
                    "Vitrinde satışta olan ürünler", LunenTheme.INFO));
            kpiRow.add(createKpiCard("Kritik / Tükenen Stok", criticalCount + " / " + outOfStockCount,
                    "10 adet altı ve 0 stoklu varyantlar", (criticalCount + outOfStockCount) > 0 ? LunenTheme.DANGER : LunenTheme.SUCCESS));
        }

        if (canUsers) {
            int userCount = userDAO.getAllUsers(null, "ALL").size();
            kpiRow.add(createKpiCard("Kayıtlı Kullanıcı", String.valueOf(userCount),
                    "Müşteri ve personel toplamı", LunenTheme.PRIMARY));
        }

        if (canBanners) {
            List<Banner> allBanners = bannerDAO.getAllBanners();
            long activeCount = allBanners.stream().filter(Banner::isActive).count();
            kpiRow.add(createKpiCard("Aktif Banner", activeCount + " / " + allBanners.size(),
                    "Ana sayfa hero kampanyaları", LunenTheme.ACCENT));
        }

        // Orta 2 sütunlu özet alanı
        middleContainer.removeAll();
        JPanel leftPanel = canOrders
                ? buildRecentOrdersCard(allOrders)
                : (canBanners ? buildActiveBannersCard() : buildLowStockOnlyCard(lowStockVariants));
        JPanel rightPanel = (canOrders || canProducts)
                ? buildStockAlertsCard(lowStockVariants)
                : buildActiveBannersCard();

        if (leftPanel == rightPanel || (!canOrders && !canProducts)) {
            middleContainer.add(leftPanel, BorderLayout.CENTER);
        } else {
            middleContainer.add(new AdminUiSupport.AdminWorkspaceSplit(
                    leftPanel, rightPanel, 0.55, 0.45, 900, 18, 290
            ), BorderLayout.CENTER);
        }

        // Alt yorum moderasyonu kartı
        boolean canModerateReviews = canProducts || canUsers;
        reviewModerationCard.setVisible(canModerateReviews);
        if (canModerateReviews) {
            reviewStatusLabel.setText(" ");
            loadReviews();
        }

        revalidate();
        repaint();
    }

    private JPanel createKpiCard(String title, String value, String subtitle, Color accentColor) {
        JPanel card = LunenComponents.createCardPanel(new BorderLayout(0, 6), 18);
        card.setPreferredSize(new Dimension(235, 112));

        JLabel titleLbl = new JLabel(title);
        titleLbl.setFont(LunenTheme.FONT_SMALL_BOLD);
        titleLbl.setForeground(LunenTheme.TEXT_SECONDARY);

        JLabel valLbl = new JLabel(value);
        valLbl.setFont(new Font("Segoe UI", Font.BOLD, 24));
        valLbl.setForeground(accentColor);

        JLabel subLbl = new JLabel(subtitle);
        subLbl.setFont(LunenTheme.FONT_SMALL);
        subLbl.setForeground(LunenTheme.TEXT_MUTED);

        card.add(titleLbl, BorderLayout.NORTH);
        card.add(valLbl, BorderLayout.CENTER);
        card.add(subLbl, BorderLayout.SOUTH);
        return card;
    }

    private JPanel buildRecentOrdersCard(List<Order> allOrders) {
        JPanel card = LunenComponents.createCardPanel(new BorderLayout(0, 10), 20);

        JPanel head = new JPanel(new BorderLayout());
        head.setOpaque(false);
        JLabel title = new JLabel("Son Siparişler");
        title.setFont(LunenTheme.FONT_H2);
        title.setForeground(LunenTheme.TEXT_PRIMARY);

        JButton goOrdersBtn = LunenComponents.createSecondaryButton("Tüm Siparişler →");
        goOrdersBtn.addActionListener(e -> {
            if (onNavigateTab != null) onNavigateTab.accept(Permission.MANAGE_ORDERS.name());
        });

        head.add(title, BorderLayout.WEST);
        head.add(goOrdersBtn, BorderLayout.EAST);

        DefaultTableModel model = new DefaultTableModel(
                new Object[]{"No", "Müşteri", "Tutar", "Durum", "Tarih"}, 0
        ) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };

        int limit = Math.min(8, allOrders.size());
        for (int i = 0; i < limit; i++) {
            Order o = allOrders.get(i);
            model.addRow(new Object[]{
                    "#" + o.getId(),
                    o.getCustomerName(),
                    LunenTheme.formatPrice(o.getTotalAmount()),
                    o.getStatus().getDisplayName(),
                    o.getCreatedAt() != null ? o.getCreatedAt() : "-"
            });
        }

        JTable table = new JTable(model);
        LunenComponents.styleTable(table);
        table.getColumnModel().getColumn(0).setMaxWidth(58);
        JScrollPane sp = new JScrollPane(table);
        sp.setBorder(BorderFactory.createLineBorder(LunenTheme.BORDER));
        sp.getViewport().setBackground(LunenTheme.BG_CARD);
        sp.setPreferredSize(new Dimension(420, 220));

        card.add(head, BorderLayout.NORTH);
        card.add(sp, BorderLayout.CENTER);
        return card;
    }

    private JPanel buildStockAlertsCard(List<ProductVariant> lowStockVariants) {
        JPanel card = LunenComponents.createCardPanel(new BorderLayout(0, 10), 20);

        JPanel head = new JPanel(new BorderLayout());
        head.setOpaque(false);
        JLabel title = new JLabel("Canlı Stok & Operasyon Uyarıları");
        title.setFont(LunenTheme.FONT_H2);
        title.setForeground(LunenTheme.TEXT_PRIMARY);

        JButton goProductsBtn = LunenComponents.createSecondaryButton("Stok Yönetimi →");
        goProductsBtn.setVisible(SessionManager.getInstance().hasPermission(Permission.MANAGE_PRODUCTS));
        goProductsBtn.addActionListener(e -> {
            if (onNavigateTab != null) onNavigateTab.accept(Permission.MANAGE_PRODUCTS.name());
        });

        head.add(title, BorderLayout.WEST);
        head.add(goProductsBtn, BorderLayout.EAST);

        DefaultTableModel model = new DefaultTableModel(
                new Object[]{"Kaynak", "Uyarı Mesajı", "Zaman / Stok"}, 0
        ) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };

        List<Notification> alerts = notificationDAO.getAdminOperationalAlerts();
        for (int i = 0; i < Math.min(8, alerts.size()); i++) {
            Notification n = alerts.get(i);
            String sourceLabel = Notification.TYPE_ADDRESS_CHANGE.equals(n.getType())
                    ? "Adres Değişikliği"
                    : ("Sipariş #" + n.getOrderId());
            model.addRow(new Object[]{
                    sourceLabel,
                    n.getMessage(),
                    n.getCreatedAt() != null ? n.getCreatedAt() : "-"
            });
        }
        for (int i = 0; i < Math.min(6, lowStockVariants.size()); i++) {
            ProductVariant v = lowStockVariants.get(i);
            model.addRow(new Object[]{
                    "Kritik Stok",
                    v.getProductName() + " (" + v.getDisplayName() + ")",
                    v.getStock() <= 0 ? "Tükendi (0)" : ("Son " + v.getStock() + " adet")
            });
        }
        if (model.getRowCount() == 0) {
            model.addRow(new Object[]{"Durum", "Kritik stok veya operasyon uyarısı bulunmuyor.", "Normal"});
        }

        JTable table = new JTable(model);
        LunenComponents.styleTable(table);
        table.getColumnModel().getColumn(0).setPreferredWidth(118);
        table.getColumnModel().getColumn(1).setPreferredWidth(250);
        table.getColumnModel().getColumn(2).setPreferredWidth(110);

        JScrollPane sp = new JScrollPane(table);
        sp.setBorder(BorderFactory.createLineBorder(LunenTheme.BORDER));
        sp.getViewport().setBackground(LunenTheme.BG_CARD);
        sp.setPreferredSize(new Dimension(380, 220));

        card.add(head, BorderLayout.NORTH);
        card.add(sp, BorderLayout.CENTER);
        return card;
    }

    private JPanel buildActiveBannersCard() {
        JPanel card = LunenComponents.createCardPanel(new BorderLayout(0, 10), 20);
        JPanel head = new JPanel(new BorderLayout());
        head.setOpaque(false);
        JLabel title = new JLabel("Yayındaki Kampanya Bannerları");
        title.setFont(LunenTheme.FONT_H2);
        title.setForeground(LunenTheme.TEXT_PRIMARY);

        JButton goBtn = LunenComponents.createSecondaryButton("Banner Yönetimi →");
        goBtn.addActionListener(e -> {
            if (onNavigateTab != null) onNavigateTab.accept(Permission.MANAGE_BANNERS.name());
        });
        head.add(title, BorderLayout.WEST);
        head.add(goBtn, BorderLayout.EAST);

        DefaultTableModel model = new DefaultTableModel(new Object[]{"Sıra", "Başlık", "Yönlendirme"}, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        for (Banner b : bannerDAO.getActiveBanners()) {
            model.addRow(new Object[]{b.getDisplayOrder(), b.getTitle(), b.getTargetTypeDisplayName()});
        }
        JTable table = new JTable(model);
        LunenComponents.styleTable(table);
        JScrollPane sp = new JScrollPane(table);
        sp.setBorder(BorderFactory.createLineBorder(LunenTheme.BORDER));
        sp.getViewport().setBackground(LunenTheme.BG_CARD);
        sp.setPreferredSize(new Dimension(420, 200));

        card.add(head, BorderLayout.NORTH);
        card.add(sp, BorderLayout.CENTER);
        return card;
    }

    private JPanel buildLowStockOnlyCard(List<ProductVariant> lowStockVariants) {
        return buildStockAlertsCard(lowStockVariants);
    }

    private void loadReviews() {
        try {
            currentReviews = reviewDAO.getAllReviewsForModeration(reviewSearchField.getText().trim());
            reviewTableModel.setRowCount(0);
            for (ReviewDAO.ModerationReview r : currentReviews) {
                reviewTableModel.addRow(new Object[]{
                        r.id(),
                        r.productName(),
                        r.reviewerName(),
                        r.rating() + " / 5",
                        r.comment(),
                        r.createdAt() != null ? r.createdAt() : "-"
                });
            }
            deleteReviewBtn.setEnabled(false);
        } catch (RuntimeException ex) {
            reviewStatusLabel.setForeground(LunenTheme.DANGER);
            reviewStatusLabel.setText(ex.getMessage());
        }
    }

    private void handleDeleteReview() {
        int row = reviewTable.getSelectedRow();
        if (row < 0 || row >= currentReviews.size()) return;

        ReviewDAO.ModerationReview selected = currentReviews.get(row);
        int confirm = JOptionPane.showConfirmDialog(
                this,
                "\"" + selected.reviewerName() + "\" kullanıcısının yorumunu pasife alarak vitrinden gizlemek istiyor musunuz?",
                "Yorumu Pasife Al",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.WARNING_MESSAGE
        );
        if (confirm != JOptionPane.YES_OPTION) return;

        try {
            reviewDAO.deleteReview(selected.id());
            loadReviews();
            reviewStatusLabel.setForeground(LunenTheme.SUCCESS);
            reviewStatusLabel.setText("Seçili yorum moderasyon kapsamında pasife alındı.");
        } catch (RuntimeException ex) {
            reviewStatusLabel.setForeground(LunenTheme.DANGER);
            reviewStatusLabel.setText("Yorum pasife alınamadı: " + ex.getMessage());
        }
    }
}