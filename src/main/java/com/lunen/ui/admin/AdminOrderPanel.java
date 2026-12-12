package com.lunen.ui.admin;

import com.lunen.dao.NotificationDAO;
import com.lunen.dao.OrderDAO;
import com.lunen.model.Notification;
import com.lunen.model.Order;
import com.lunen.model.OrderItem;
import com.lunen.model.OrderStatus;
import com.lunen.model.OrderStatusHistory;
import com.lunen.patterns.observer.OrderSubject;
import com.lunen.patterns.state.OrderState;
import com.lunen.patterns.state.OrderStateHelper;
import com.lunen.security.Permission;
import com.lunen.security.SessionManager;
import com.lunen.ui.theme.LunenComponents;
import com.lunen.ui.theme.LunenTheme;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.DefaultComboBoxModel;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.SwingConstants;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Yönetici Sipariş, Durum Geçişi (State), Denetim İzi ve Kritik Stok Uyarıları (Observer) Paneli.
 */
public class AdminOrderPanel extends JPanel {

    private static final Pattern ISO_DATE_PATTERN = Pattern.compile("^\\d{4}-\\d{2}-\\d{2}$");

    private final OrderDAO orderDAO;
    private final NotificationDAO notificationDAO;
    private final OrderSubject orderSubject;
    private final Runnable onOrderDataChanged;

    private List<Order> currentOrders = new ArrayList<>();
    private Order selectedOrder;

    // Üst filtre çubuğu
    private final JLabel countLabel;
    private final JTextField customerSearchField;
    private final JComboBox<StatusFilterItem> statusFilterCombo;
    private final JTextField startDateField;
    private final JTextField endDateField;

    // Sol sipariş tablosu
    private final DefaultTableModel orderTableModel;
    private final JTable orderTable;

    // Sağ sekmeler
    private final JTabbedPane rightTabs;

    // Sekme 1: Sipariş Detayı & State Kontrolleri
    private final JLabel detailHeaderLabel;
    private final JPanel statusBadgeSlot;
    private final JLabel customerInfoLabel;
    private final JLabel paymentInfoLabel;
    private final JLabel addressInfoLabel;
    private final JTextArea orderNoteArea;

    private final DefaultTableModel itemTableModel;
    private final JTable itemTable;

    private final JLabel subtotalValueLabel;
    private final JLabel shippingValueLabel;
    private final JLabel totalValueLabel;

    private final JLabel stateHintLabel;
    private final JButton nextStateButton;
    private final JButton cancelOrderButton;

    // Sekme 2: Durum Geçmişi (Audit Log)
    private final JLabel historyHeaderLabel;
    private final DefaultTableModel historyTableModel;
    private final JTable historyTable;

    // Sekme 3: Kritik Stok Uyarıları (<10)
    private final DefaultTableModel alertTableModel;
    private final JTable alertTable;

    public AdminOrderPanel() {
        this(null);
    }

    public AdminOrderPanel(Runnable onOrderDataChanged) {
        this.orderDAO = new OrderDAO();
        this.notificationDAO = new NotificationDAO();
        this.orderSubject = OrderSubject.createDefault();
        this.onOrderDataChanged = onOrderDataChanged;

        setLayout(new BorderLayout(0, 14));
        setBackground(LunenTheme.BG_PAGE);
        setBorder(BorderFactory.createEmptyBorder(20, 24, 20, 24));

        // 1. Üst Başlık ve Filtre Şeridi
        JPanel topSection = new JPanel(new BorderLayout(0, 10));
        topSection.setOpaque(false);

        JPanel titleRow = new JPanel(new BorderLayout());
        titleRow.setOpaque(false);

        JPanel titleBox = new JPanel();
        titleBox.setOpaque(false);
        titleBox.setLayout(new BoxLayout(titleBox, BoxLayout.Y_AXIS));

        JLabel pageTitle = new JLabel("Sipariş & Operasyon Yönetimi");
        pageTitle.setFont(LunenTheme.FONT_H2);
        pageTitle.setForeground(LunenTheme.TEXT_PRIMARY);

        countLabel = new JLabel("Toplam 0 sipariş");
        countLabel.setFont(LunenTheme.FONT_SMALL);
        countLabel.setForeground(LunenTheme.TEXT_SECONDARY);

        titleBox.add(pageTitle);
        titleBox.add(Box.createVerticalStrut(2));
        titleBox.add(countLabel);

        JButton refreshBtn = LunenComponents.createSecondaryButton("Tümünü Yenile");
        refreshBtn.addActionListener(e -> refreshData());

        titleRow.add(titleBox, BorderLayout.WEST);
        titleRow.add(refreshBtn, BorderLayout.EAST);

        // Filtre kartı
        JPanel filterCard = LunenComponents.createCardPanel(new FlowLayout(FlowLayout.LEFT, 10, 6), 8);

        customerSearchField = LunenComponents.createTextField("Müşteri, e-posta veya #ID...");
        customerSearchField.setPreferredSize(new Dimension(210, 36));
        customerSearchField.addActionListener(e -> handleFilter());

        DefaultComboBoxModel<StatusFilterItem> statusModel = new DefaultComboBoxModel<>();
        statusModel.addElement(new StatusFilterItem(null, "Tüm Durumlar"));
        for (OrderStatus status : OrderStatus.values()) {
            statusModel.addElement(new StatusFilterItem(status, status.getDisplayName()));
        }
        statusFilterCombo = new JComboBox<>(statusModel);
        statusFilterCombo.setFont(LunenTheme.FONT_BODY);
        statusFilterCombo.setPreferredSize(new Dimension(155, 36));

        startDateField = LunenComponents.createTextField("Başlangıç (YYYY-AA-GG)");
        startDateField.setPreferredSize(new Dimension(160, 36));
        startDateField.addActionListener(e -> handleFilter());

        endDateField = LunenComponents.createTextField("Bitiş (YYYY-AA-GG)");
        endDateField.setPreferredSize(new Dimension(150, 36));
        endDateField.addActionListener(e -> handleFilter());

        JButton filterBtn = LunenComponents.createPrimaryButton("Filtrele");
        filterBtn.addActionListener(e -> handleFilter());

        JButton clearFilterBtn = LunenComponents.createSecondaryButton("Temizle");
        clearFilterBtn.addActionListener(e -> handleClearFilters());

        filterCard.add(customerSearchField);
        filterCard.add(statusFilterCombo);
        filterCard.add(startDateField);
        filterCard.add(endDateField);
        filterCard.add(filterBtn);
        filterCard.add(clearFilterBtn);

        topSection.add(titleRow, BorderLayout.NORTH);
        topSection.add(filterCard, BorderLayout.CENTER);
        add(topSection, BorderLayout.NORTH);

        // 2. Sol Kart: Sipariş Tablosu
        JPanel leftCard = LunenComponents.createCardPanel(new BorderLayout(0, 10), 16);

        orderTableModel = new DefaultTableModel(
                new Object[]{"#", "Müşteri", "Tarih", "Ödeme", "Toplam", "Durum"}, 0
        ) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };

        orderTable = new JTable(orderTableModel);
        LunenComponents.styleTable(orderTable);
        orderTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        orderTable.setAutoCreateRowSorter(true);
        orderTable.getColumnModel().getColumn(0).setMaxWidth(55);
        orderTable.getColumnModel().getColumn(1).setPreferredWidth(155);
        orderTable.getColumnModel().getColumn(2).setPreferredWidth(130);
        orderTable.getColumnModel().getColumn(3).setPreferredWidth(65);
        orderTable.getColumnModel().getColumn(4).setPreferredWidth(100);
        orderTable.getColumnModel().getColumn(5).setPreferredWidth(120);
        orderTable.getColumnModel().getColumn(5).setCellRenderer(new OrderStatusCellRenderer());

        orderTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                onOrderSelected();
            }
        });

        JScrollPane orderScroll = LunenComponents.createCleanScrollPane(orderTable);
        orderScroll.getViewport().setBackground(LunenTheme.BG_CARD);
        leftCard.add(orderScroll, BorderLayout.CENTER);

        // 3. Sağ Kart: 3 Sekmeli Detay, Geçmiş ve Stok Uyarıları
        JPanel rightCard = LunenComponents.createCardPanel(new BorderLayout(), 12);
        rightCard.setMinimumSize(new Dimension(450, 480));

        rightTabs = new JTabbedPane();
        rightTabs.setFont(LunenTheme.FONT_BODY_BOLD);

        // --- SEKME 1: SİPARİŞ DETAYI & DURUM YÖNETİMİ ---
        JPanel detailContent = new JPanel();
        detailContent.setOpaque(false);
        detailContent.setLayout(new BoxLayout(detailContent, BoxLayout.Y_AXIS));
        detailContent.setBorder(BorderFactory.createEmptyBorder(12, 10, 14, 10));

        JPanel detailTopRow = new JPanel(new BorderLayout(8, 0));
        detailTopRow.setOpaque(false);
        detailTopRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        detailTopRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));

        detailHeaderLabel = new JLabel("Listeden bir sipariş seçin");
        detailHeaderLabel.setFont(LunenTheme.FONT_H3);
        detailHeaderLabel.setForeground(LunenTheme.TEXT_PRIMARY);

        statusBadgeSlot = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        statusBadgeSlot.setOpaque(false);

        detailTopRow.add(detailHeaderLabel, BorderLayout.WEST);
        detailTopRow.add(statusBadgeSlot, BorderLayout.EAST);

        // Bilgi özeti kutusu
        JPanel infoBox = new JPanel();
        infoBox.setOpaque(true);
        infoBox.setBackground(LunenTheme.BG_SUBTLE);
        infoBox.setLayout(new BoxLayout(infoBox, BoxLayout.Y_AXIS));
        infoBox.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(LunenTheme.BORDER, 1, true),
                BorderFactory.createEmptyBorder(10, 12, 10, 12)
        ));
        infoBox.setAlignmentX(Component.LEFT_ALIGNMENT);
        infoBox.setMaximumSize(new Dimension(Integer.MAX_VALUE, 120));

        customerInfoLabel = createInfoLine("Müşteri: -");
        paymentInfoLabel = createInfoLine("Ödeme: -");
        addressInfoLabel = createInfoLine("Teslimat Adresi: -");

        infoBox.add(customerInfoLabel);
        infoBox.add(Box.createVerticalStrut(4));
        infoBox.add(paymentInfoLabel);
        infoBox.add(Box.createVerticalStrut(4));
        infoBox.add(addressInfoLabel);

        // Sipariş notu
        orderNoteArea = new JTextArea(2, 20);
        orderNoteArea.setEditable(false);
        orderNoteArea.setFont(LunenTheme.FONT_SMALL);
        orderNoteArea.setForeground(LunenTheme.TEXT_SECONDARY);
        orderNoteArea.setBackground(LunenTheme.BG_CARD);
        orderNoteArea.setLineWrap(true);
        orderNoteArea.setWrapStyleWord(true);
        orderNoteArea.setBorder(BorderFactory.createEmptyBorder(6, 8, 6, 8));

        JScrollPane noteScroll = new JScrollPane(orderNoteArea);
        noteScroll.setBorder(BorderFactory.createLineBorder(LunenTheme.BORDER, 1, true));
        noteScroll.setAlignmentX(Component.LEFT_ALIGNMENT);
        noteScroll.setMaximumSize(new Dimension(Integer.MAX_VALUE, 64));

        // Sipariş kalemleri tablosu
        itemTableModel = new DefaultTableModel(
                new Object[]{"Ürün", "Varyant", "Paket", "Adet", "Birim Fiyat", "Tutar"}, 0
        ) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };

        itemTable = new JTable(itemTableModel);
        LunenComponents.styleTable(itemTable);
        itemTable.setRowHeight(32);
        itemTable.getColumnModel().getColumn(0).setPreferredWidth(145);
        itemTable.getColumnModel().getColumn(1).setPreferredWidth(100);
        itemTable.getColumnModel().getColumn(2).setPreferredWidth(85);
        itemTable.getColumnModel().getColumn(3).setMaxWidth(50);
        itemTable.getColumnModel().getColumn(4).setPreferredWidth(85);
        itemTable.getColumnModel().getColumn(5).setPreferredWidth(90);

        JScrollPane itemScroll = LunenComponents.createCleanScrollPane(itemTable);
        itemScroll.getViewport().setBackground(LunenTheme.BG_CARD);
        itemScroll.setPreferredSize(new Dimension(420, 150));
        itemScroll.setMaximumSize(new Dimension(Integer.MAX_VALUE, 175));
        itemScroll.setBorder(BorderFactory.createLineBorder(LunenTheme.BORDER, 1, true));
        itemScroll.setAlignmentX(Component.LEFT_ALIGNMENT);

        // Finansal özet kartı
        JPanel totalsPanel = new JPanel(new GridLayout(3, 2, 8, 4));
        totalsPanel.setOpaque(true);
        totalsPanel.setBackground(LunenTheme.BG_SUBTLE);
        totalsPanel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(LunenTheme.BORDER, 1, true),
                BorderFactory.createEmptyBorder(8, 12, 8, 12)
        ));
        totalsPanel.setAlignmentX(Component.LEFT_ALIGNMENT);
        totalsPanel.setMaximumSize(new Dimension(Integer.MAX_VALUE, 84));

        subtotalValueLabel = createRightAlignedLabel("0,00 TL", LunenTheme.FONT_BODY);
        shippingValueLabel = createRightAlignedLabel("0,00 TL", LunenTheme.FONT_BODY);
        totalValueLabel = createRightAlignedLabel("0,00 TL", LunenTheme.FONT_PRICE);

        totalsPanel.add(createFieldLabel("Ara Toplam:"));
        totalsPanel.add(subtotalValueLabel);
        totalsPanel.add(createFieldLabel("Kargo Ücreti:"));
        totalsPanel.add(shippingValueLabel);
        totalsPanel.add(createFieldLabel("Genel Toplam:"));
        totalsPanel.add(totalValueLabel);

        // State Deseni Aksiyon Kutusu
        JPanel stateActionBox = new JPanel();
        stateActionBox.setOpaque(false);
        stateActionBox.setLayout(new BoxLayout(stateActionBox, BoxLayout.Y_AXIS));
        stateActionBox.setAlignmentX(Component.LEFT_ALIGNMENT);

        stateHintLabel = new JLabel("Durum güncellemek için sol listeden bir sipariş seçin.");
        stateHintLabel.setFont(LunenTheme.FONT_SMALL);
        stateHintLabel.setForeground(LunenTheme.TEXT_SECONDARY);
        stateHintLabel.setAlignmentX(Component.LEFT_ALIGNMENT);

        JPanel stateBtnRow = new JPanel(new GridLayout(1, 2, 10, 0));
        stateBtnRow.setOpaque(false);
        stateBtnRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        stateBtnRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 42));

        nextStateButton = LunenComponents.createPrimaryButton("Sonraki Aşamaya Geç");
        nextStateButton.setEnabled(false);
        nextStateButton.addActionListener(e -> handleAdvanceStatus());

        cancelOrderButton = LunenComponents.createDangerButton("Siparişi İptal Et");
        cancelOrderButton.setEnabled(false);
        cancelOrderButton.addActionListener(e -> handleCancelOrder());

        stateBtnRow.add(nextStateButton);
        stateBtnRow.add(cancelOrderButton);

        stateActionBox.add(stateHintLabel);
        stateActionBox.add(Box.createVerticalStrut(8));
        stateActionBox.add(stateBtnRow);

        detailContent.add(detailTopRow);
        detailContent.add(Box.createVerticalStrut(10));
        detailContent.add(infoBox);
        detailContent.add(Box.createVerticalStrut(8));
        detailContent.add(createFieldLabel("Sipariş Notu"));
        detailContent.add(Box.createVerticalStrut(4));
        detailContent.add(noteScroll);
        detailContent.add(Box.createVerticalStrut(10));
        detailContent.add(createFieldLabel("Sipariş Kalemleri"));
        detailContent.add(Box.createVerticalStrut(4));
        detailContent.add(itemScroll);
        detailContent.add(Box.createVerticalStrut(10));
        detailContent.add(totalsPanel);
        detailContent.add(Box.createVerticalStrut(12));
        detailContent.add(stateActionBox);

        JScrollPane tab1Scroll = LunenComponents.createCleanScrollPane(detailContent);
        tab1Scroll.getViewport().setBackground(LunenTheme.BG_CARD);
        rightTabs.addTab("1. Sipariş Detayı", tab1Scroll);

        // --- SEKME 2: DURUM GEÇMİŞİ (AUDIT LOG) ---
        JPanel historyTab = new JPanel(new BorderLayout(0, 10));
        historyTab.setBackground(LunenTheme.BG_CARD);
        historyTab.setBorder(BorderFactory.createEmptyBorder(12, 10, 12, 10));

        historyHeaderLabel = new JLabel("Durum geçmişini görmek için bir sipariş seçin.");
        historyHeaderLabel.setFont(LunenTheme.FONT_BODY_BOLD);
        historyHeaderLabel.setForeground(LunenTheme.TEXT_PRIMARY);

        historyTableModel = new DefaultTableModel(
                new Object[]{"Tarih", "Eski Durum", "Yeni Durum", "İşlemi Yapan"}, 0
        ) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };

        historyTable = new JTable(historyTableModel);
        LunenComponents.styleTable(historyTable);
        historyTable.getColumnModel().getColumn(0).setPreferredWidth(135);
        historyTable.getColumnModel().getColumn(1).setPreferredWidth(110);
        historyTable.getColumnModel().getColumn(2).setPreferredWidth(115);
        historyTable.getColumnModel().getColumn(3).setPreferredWidth(130);

        JScrollPane historyScroll = LunenComponents.createCleanScrollPane(historyTable);
        historyScroll.getViewport().setBackground(LunenTheme.BG_CARD);

        historyTab.add(historyHeaderLabel, BorderLayout.NORTH);
        historyTab.add(historyScroll, BorderLayout.CENTER);
        rightTabs.addTab("2. Durum Geçmişi", historyTab);

        // --- SEKME 3: KRİTİK STOK UYARILARI (<10) ---
        JPanel alertsTab = new JPanel(new BorderLayout(0, 10));
        alertsTab.setBackground(LunenTheme.BG_CARD);
        alertsTab.setBorder(BorderFactory.createEmptyBorder(12, 10, 12, 10));

        JPanel alertsHeader = new JPanel(new BorderLayout());
        alertsHeader.setOpaque(false);

        JLabel alertsTitle = new JLabel("Stok Eşiği Altına (<10) Düşen Ürün Uyarıları");
        alertsTitle.setFont(LunenTheme.FONT_BODY_BOLD);
        alertsTitle.setForeground(LunenTheme.DANGER);

        JButton refreshAlertsBtn = LunenComponents.createSecondaryButton("Uyarıları Yenile");
        refreshAlertsBtn.addActionListener(e -> refreshStockAlerts());

        alertsHeader.add(alertsTitle, BorderLayout.WEST);
        alertsHeader.add(refreshAlertsBtn, BorderLayout.EAST);

        alertTableModel = new DefaultTableModel(
                new Object[]{"Tarih", "Sipariş #", "Uyarı Mesajı"}, 0
        ) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };

        alertTable = new JTable(alertTableModel);
        LunenComponents.styleTable(alertTable);
        alertTable.getColumnModel().getColumn(0).setPreferredWidth(135);
        alertTable.getColumnModel().getColumn(1).setMaxWidth(80);
        alertTable.getColumnModel().getColumn(2).setPreferredWidth(320);

        JScrollPane alertScroll = LunenComponents.createCleanScrollPane(alertTable);
        alertScroll.getViewport().setBackground(LunenTheme.BG_CARD);

        alertsTab.add(alertsHeader, BorderLayout.NORTH);
        alertsTab.add(alertScroll, BorderLayout.CENTER);
        rightTabs.addTab("3. Stok Uyarıları", alertsTab);

        rightCard.add(rightTabs, BorderLayout.CENTER);

        // Responsive SplitPane
        JSplitPane splitPane = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, leftCard, rightCard);
        splitPane.setResizeWeight(0.50);
        splitPane.setDividerSize(10);
        splitPane.setBorder(BorderFactory.createEmptyBorder());
        splitPane.setOpaque(false);
        splitPane.setContinuousLayout(true);

        add(splitPane, BorderLayout.CENTER);

        refreshData();
    }

    public void refreshData() {
        Integer keepOrderId = selectedOrder != null ? selectedOrder.getId() : null;
        loadFilteredOrders(keepOrderId);
        refreshStockAlerts();
    }

    private void handleFilter() {
        loadFilteredOrders(selectedOrder != null ? selectedOrder.getId() : null);
    }

    private void handleClearFilters() {
        customerSearchField.setText("");
        statusFilterCombo.setSelectedIndex(0);
        startDateField.setText("");
        endDateField.setText("");
        loadFilteredOrders(null);
    }

    private void loadFilteredOrders(Integer keepOrderId) {
        if (!hasOrderPermission()) {
            countLabel.setText("Sipariş görüntüleme yetkiniz bulunmuyor.");
            orderTableModel.setRowCount(0);
            clearOrderDetail();
            return;
        }

        String query = customerSearchField.getText().trim();
        StatusFilterItem statusItem = (StatusFilterItem) statusFilterCombo.getSelectedItem();
        OrderStatus status = statusItem != null ? statusItem.status : null;
        String startDate = startDateField.getText().trim();
        String endDate = endDateField.getText().trim();

        if (!startDate.isEmpty() && !ISO_DATE_PATTERN.matcher(startDate).matches()) {
            showWarning("Başlangıç tarihi YYYY-AA-GG formatında olmalıdır (ör. 2026-12-01).");
            startDateField.requestFocusInWindow();
            return;
        }
        if (!endDate.isEmpty() && !ISO_DATE_PATTERN.matcher(endDate).matches()) {
            showWarning("Bitiş tarihi YYYY-AA-GG formatında olmalıdır (ör. 2026-12-31).");
            endDateField.requestFocusInWindow();
            return;
        }

        try {
            currentOrders = orderDAO.filterOrders(
                    query.isEmpty() ? null : query,
                    status,
                    startDate.isEmpty() ? null : startDate,
                    endDate.isEmpty() ? null : endDate
            );

            orderTableModel.setRowCount(0);
            for (Order order : currentOrders) {
                orderTableModel.addRow(new Object[]{
                        order.getId(),
                        order.getCustomerName() != null ? order.getCustomerName() : ("Kullanıcı #" + order.getUserId()),
                        order.getCreatedAt() != null ? order.getCreatedAt() : "-",
                        order.getPaymentMethod() != null ? order.getPaymentMethod() : "-",
                        LunenTheme.formatPrice(order.getTotalAmount()),
                        order.getStatus()
                });
            }

            countLabel.setText("Toplam " + currentOrders.size() + " sipariş listeleniyor");

            if (keepOrderId != null) {
                reselectOrderById(keepOrderId);
            } else {
                clearOrderDetail();
            }

        } catch (SecurityException ex) {
            showWarning(ex.getMessage());
        } catch (RuntimeException ex) {
            showError("Siparişler yüklenirken hata oluştu: " + ex.getMessage());
        }
    }

    private void onOrderSelected() {
        int viewRow = orderTable.getSelectedRow();
        if (viewRow < 0) {
            return;
        }
        int modelRow = orderTable.convertRowIndexToModel(viewRow);
        if (modelRow < 0 || modelRow >= currentOrders.size()) {
            return;
        }

        selectedOrder = currentOrders.get(modelRow);
        populateOrderDetail(selectedOrder);
        loadStatusHistory(selectedOrder.getId());
    }

    private void populateOrderDetail(Order order) {
        detailHeaderLabel.setText("Sipariş #" + order.getId() + " (" + safeText(order.getCreatedAt(), "-") + ")");

        statusBadgeSlot.removeAll();
        statusBadgeSlot.add(LunenComponents.createStatusBadge(order.getStatus()));
        statusBadgeSlot.revalidate();
        statusBadgeSlot.repaint();

        String emailPart = order.getCustomerEmail() != null && !order.getCustomerEmail().isBlank()
                ? " · " + order.getCustomerEmail()
                : "";
        customerInfoLabel.setText("Müşteri: " + safeText(order.getCustomerName(), "Kullanıcı #" + order.getUserId()) + emailPart);

        String refPart = order.getPaymentRef() != null && !order.getPaymentRef().isBlank()
                ? " (Ref: " + order.getPaymentRef() + ")"
                : "";
        paymentInfoLabel.setText("Ödeme: " + safeText(order.getPaymentMethod(), "-") + refPart);

        String addrTitle = order.getShippingAddressTitle() != null && !order.getShippingAddressTitle().isBlank()
                ? "[" + order.getShippingAddressTitle() + "] "
                : "";
        addressInfoLabel.setText("<html>Teslimat Adresi: " + addrTitle + safeText(order.getShippingAddress(), "-") + "</html>");

        orderNoteArea.setText(safeText(order.getOrderNote(), "Müşteri sipariş notu bırakmamış."));

        // Kalemler tablosu
        itemTableModel.setRowCount(0);
        List<OrderItem> items = order.getItems() != null && !order.getItems().isEmpty()
                ? order.getItems()
                : orderDAO.getOrderItems(order.getId());
        order.setItems(items);

        for (OrderItem item : items) {
            itemTableModel.addRow(new Object[]{
                    item.getProductName(),
                    safeText(item.getVariantName(), "Standart"),
                    safeText(item.getBundleName(), "-"),
                    item.getQuantity(),
                    LunenTheme.formatPrice(item.getUnitPrice()),
                    LunenTheme.formatPrice(item.getLineTotal())
            });
        }

        subtotalValueLabel.setText(LunenTheme.formatPrice(order.getSubtotalAmount()));
        shippingValueLabel.setText(order.getShippingFee() <= 0
                ? "Ücretsiz"
                : LunenTheme.formatPrice(order.getShippingFee()));
        totalValueLabel.setText(LunenTheme.formatPrice(order.getTotalAmount()));

        updateStateControls(order);
    }

    /**
     * State Tasarım Deseni:
     * Arayüz if-else yazmaz; izinli geçişleri doğrudan aktif OrderState nesnesinden sorgular.
     */
    private void updateStateControls(Order order) {
        boolean canManage = hasOrderPermission();
        OrderState currentState = OrderStateHelper.fromStatus(order.getStatus());
        List<OrderStatus> allowedNext = currentState.getAllowedNextStatuses(true);

        OrderStatus forwardStatus = null;
        boolean canCancel = false;
        for (OrderStatus candidate : allowedNext) {
            if (candidate == OrderStatus.CANCELLED) {
                canCancel = true;
            } else {
                forwardStatus = candidate;
            }
        }

        if (forwardStatus != null) {
            nextStateButton.setText("İlerlet → " + forwardStatus.getDisplayName());
            nextStateButton.setEnabled(canManage);
        } else {
            nextStateButton.setText("Sonraki Aşama Yok");
            nextStateButton.setEnabled(false);
        }

        cancelOrderButton.setEnabled(canManage && canCancel);

        if (allowedNext.isEmpty()) {
            stateHintLabel.setText("Bu sipariş terminal durumdadır (" + order.getStatus().getDisplayName()
                    + "); durum değişikliği yapılamaz.");
        } else {
            stateHintLabel.setText("Mevcut durum: " + order.getStatus().getDisplayName()
                    + " — State deseni üzerinden geçerli aksiyonlar aktif edildi.");
        }
    }

    private void handleAdvanceStatus() {
        if (!hasOrderPermission() || selectedOrder == null) {
            return;
        }

        OrderStatus oldStatus = selectedOrder.getStatus();
        try {
            OrderState currentState = OrderStateHelper.fromStatus(oldStatus);
            currentState.next(selectedOrder);
            OrderStatus newStatus = selectedOrder.getStatus();

            orderDAO.updateOrderStatus(selectedOrder.getId(), newStatus);

            int actorId = SessionManager.getInstance().getCurrentUser().getId();
            orderSubject.notifyObservers(
                    selectedOrder,
                    selectedOrder.getItems(),
                    oldStatus,
                    newStatus,
                    actorId,
                    OrderSubject.EVENT_STATUS_CHANGED
            );

            showInfo("Sipariş #" + selectedOrder.getId() + " durumu '"
                    + newStatus.getDisplayName() + "' olarak güncellendi.");

            int keepId = selectedOrder.getId();
            loadFilteredOrders(keepId);
            refreshStockAlerts();
            notifyExternalListeners();

        } catch (IllegalStateException | SecurityException ex) {
            selectedOrder.setStatus(oldStatus);
            showWarning(ex.getMessage());
        } catch (RuntimeException ex) {
            selectedOrder.setStatus(oldStatus);
            showError("Durum güncellenirken hata oluştu: " + ex.getMessage());
        }
    }

    private void handleCancelOrder() {
        if (!hasOrderPermission() || selectedOrder == null) {
            return;
        }

        int confirm = JOptionPane.showConfirmDialog(
                this,
                "Sipariş #" + selectedOrder.getId() + " iptal edilecek ve ürün stokları otomatik iade edilecektir.\n"
                        + "Onaylıyor musunuz?",
                "Sipariş İptal Onayı",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.WARNING_MESSAGE
        );
        if (confirm != JOptionPane.YES_OPTION) {
            return;
        }

        OrderStatus oldStatus = selectedOrder.getStatus();
        try {
            OrderState currentState = OrderStateHelper.fromStatus(oldStatus);
            currentState.cancel(selectedOrder, true);
            OrderStatus newStatus = selectedOrder.getStatus();

            orderDAO.updateOrderStatus(selectedOrder.getId(), newStatus);

            int actorId = SessionManager.getInstance().getCurrentUser().getId();
            orderSubject.notifyObservers(
                    selectedOrder,
                    selectedOrder.getItems(),
                    oldStatus,
                    newStatus,
                    actorId,
                    OrderSubject.EVENT_ORDER_CANCELLED
            );

            showInfo("Sipariş #" + selectedOrder.getId() + " iptal edildi ve ürün stokları geri yüklendi.");

            int keepId = selectedOrder.getId();
            loadFilteredOrders(keepId);
            refreshStockAlerts();
            notifyExternalListeners();

        } catch (IllegalStateException | SecurityException ex) {
            selectedOrder.setStatus(oldStatus);
            showWarning(ex.getMessage());
        } catch (RuntimeException ex) {
            selectedOrder.setStatus(oldStatus);
            showError("Sipariş iptal edilirken hata oluştu: " + ex.getMessage());
        }
    }

    private void loadStatusHistory(int orderId) {
        historyHeaderLabel.setText("Sipariş #" + orderId + " Durum Değişiklik Geçmişi");
        historyTableModel.setRowCount(0);

        try {
            List<OrderStatusHistory> historyList = orderDAO.getStatusHistory(orderId);
            for (OrderStatusHistory h : historyList) {
                String oldLabel = formatStatusName(h.getOldStatus(), "İlk Kayıt");
                String newLabel = formatStatusName(h.getNewStatus(), "-");
                String actor = h.getChangedByName() != null && !h.getChangedByName().isBlank()
                        ? h.getChangedByName()
                        : ("Kullanıcı #" + h.getChangedByUserId());

                historyTableModel.addRow(new Object[]{
                        safeText(h.getChangedAt(), "-"),
                        oldLabel,
                        newLabel,
                        actor
                });
            }
        } catch (RuntimeException ex) {
            showError("Durum geçmişi yüklenemedi: " + ex.getMessage());
        }
    }

    public void refreshStockAlerts() {
        alertTableModel.setRowCount(0);
        if (!hasAlertPermission()) {
            rightTabs.setTitleAt(2, "3. Stok Uyarıları");
            return;
        }

        try {
            List<Notification> alerts = notificationDAO.getStockAlerts();
            for (Notification alert : alerts) {
                alertTableModel.addRow(new Object[]{
                        safeText(alert.getCreatedAt(), "-"),
                        "#" + alert.getOrderId(),
                        alert.getMessage()
                });
            }
            rightTabs.setTitleAt(2, alerts.isEmpty()
                    ? "3. Stok Uyarıları"
                    : "3. Stok Uyarıları (" + alerts.size() + ")");
        } catch (RuntimeException ex) {
            showError("Stok uyarıları yüklenemedi: " + ex.getMessage());
        }
    }

    // =========================================================================
    // YARDIMCI METOTLAR
    // =========================================================================

    private void clearOrderDetail() {
        selectedOrder = null;
        orderTable.clearSelection();
        detailHeaderLabel.setText("Listeden bir sipariş seçin");
        statusBadgeSlot.removeAll();
        statusBadgeSlot.revalidate();
        statusBadgeSlot.repaint();

        customerInfoLabel.setText("Müşteri: -");
        paymentInfoLabel.setText("Ödeme: -");
        addressInfoLabel.setText("Teslimat Adresi: -");
        orderNoteArea.setText("");
        itemTableModel.setRowCount(0);
        subtotalValueLabel.setText("0,00 TL");
        shippingValueLabel.setText("0,00 TL");
        totalValueLabel.setText("0,00 TL");

        nextStateButton.setText("Sonraki Aşamaya Geç");
        nextStateButton.setEnabled(false);
        cancelOrderButton.setEnabled(false);
        stateHintLabel.setText("Durum güncellemek için sol listeden bir sipariş seçin.");

        historyHeaderLabel.setText("Durum geçmişini görmek için bir sipariş seçin.");
        historyTableModel.setRowCount(0);
    }

    private void reselectOrderById(int orderId) {
        for (int i = 0; i < currentOrders.size(); i++) {
            if (currentOrders.get(i).getId() == orderId) {
                int viewRow = orderTable.convertRowIndexToView(i);
                if (viewRow >= 0) {
                    orderTable.setRowSelectionInterval(viewRow, viewRow);
                    return;
                }
            }
        }
        clearOrderDetail();
    }

    private boolean hasOrderPermission() {
        return SessionManager.getInstance().hasPermission(Permission.MANAGE_ORDERS);
    }

    private boolean hasAlertPermission() {
        SessionManager session = SessionManager.getInstance();
        return session.hasPermission(Permission.MANAGE_ORDERS)
                || session.hasPermission(Permission.MANAGE_PRODUCTS);
    }

    private void notifyExternalListeners() {
        if (onOrderDataChanged != null) {
            onOrderDataChanged.run();
        }
    }

    private String formatStatusName(String rawStatus, String fallback) {
        if (rawStatus == null || rawStatus.isBlank()) {
            return fallback;
        }
        try {
            return OrderStatus.fromString(rawStatus).getDisplayName();
        } catch (IllegalArgumentException ex) {
            return rawStatus;
        }
    }

    private String safeText(String value, String fallback) {
        return (value == null || value.isBlank()) ? fallback : value;
    }

    private JLabel createFieldLabel(String text) {
        JLabel lbl = new JLabel(text);
        lbl.setFont(LunenTheme.FONT_SMALL_BOLD);
        lbl.setForeground(LunenTheme.TEXT_SECONDARY);
        lbl.setAlignmentX(Component.LEFT_ALIGNMENT);
        return lbl;
    }

    private JLabel createInfoLine(String text) {
        JLabel lbl = new JLabel(text);
        lbl.setFont(LunenTheme.FONT_BODY);
        lbl.setForeground(LunenTheme.TEXT_PRIMARY);
        lbl.setAlignmentX(Component.LEFT_ALIGNMENT);
        return lbl;
    }

    private JLabel createRightAlignedLabel(String text, java.awt.Font font) {
        JLabel lbl = new JLabel(text, SwingConstants.RIGHT);
        lbl.setFont(font);
        lbl.setForeground(LunenTheme.TEXT_PRIMARY);
        return lbl;
    }

    private void showInfo(String message) {
        JOptionPane.showMessageDialog(this, message, "Bilgi", JOptionPane.INFORMATION_MESSAGE);
    }

    private void showWarning(String message) {
        JOptionPane.showMessageDialog(this, message, "Uyarı", JOptionPane.WARNING_MESSAGE);
    }

    private void showError(String message) {
        JOptionPane.showMessageDialog(this, message, "Hata", JOptionPane.ERROR_MESSAGE);
    }

    private static final class StatusFilterItem {
        final OrderStatus status;
        final String label;

        StatusFilterItem(OrderStatus status, String label) {
            this.status = status;
            this.label = label;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    private static final class OrderStatusCellRenderer extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected,
                                                       boolean hasFocus, int row, int column) {
            JLabel lbl = (JLabel) super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
            lbl.setHorizontalAlignment(SwingConstants.CENTER);
            lbl.setFont(LunenTheme.FONT_SMALL_BOLD);

            if (value instanceof OrderStatus status) {
                lbl.setText(status.getDisplayName());
                if (!isSelected) {
                    switch (status) {
                        case CREATED -> {
                            lbl.setBackground(LunenTheme.BG_SUBTLE);
                            lbl.setForeground(LunenTheme.TEXT_PRIMARY);
                        }
                        case APPROVED, SHIPPED -> {
                            lbl.setBackground(LunenTheme.INFO_SOFT);
                            lbl.setForeground(LunenTheme.INFO);
                        }
                        case PREPARING -> {
                            lbl.setBackground(LunenTheme.WARNING_SOFT);
                            lbl.setForeground(LunenTheme.WARNING);
                        }
                        case DELIVERED -> {
                            lbl.setBackground(LunenTheme.SUCCESS_SOFT);
                            lbl.setForeground(LunenTheme.SUCCESS);
                        }
                        case CANCELLED -> {
                            lbl.setBackground(LunenTheme.DANGER_SOFT);
                            lbl.setForeground(LunenTheme.DANGER);
                        }
                    }
                }
            } else if (!isSelected) {
                lbl.setBackground(Color.WHITE);
                lbl.setForeground(LunenTheme.TEXT_PRIMARY);
            }
            return lbl;
        }
    }
}