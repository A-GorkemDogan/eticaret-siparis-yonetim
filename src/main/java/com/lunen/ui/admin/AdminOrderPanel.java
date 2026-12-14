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
import com.lunen.ui.theme.ResponsiveWrapPanel;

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
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.SwingConstants;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableCellRenderer;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Yönetici Sipariş, Durum Geçişi (State), Denetim İzi ve Kritik Stok Uyarıları (Observer) Paneli.
 */
public class AdminOrderPanel extends JPanel {

    private static final Pattern ISO_DATE_PATTERN = Pattern.compile("^\\d{4}-\\d{2}-\\d{2}$");
    private static final String SUBTAB_DETAIL = "DETAIL";
    private static final String SUBTAB_HISTORY = "HISTORY";
    private static final String SUBTAB_ALERTS = "ALERTS";

    private final OrderDAO orderDAO;
    private final NotificationDAO notificationDAO;
    private final OrderSubject orderSubject;
    private Runnable onOrderDataChanged;

    private List<Order> currentOrders = new ArrayList<>();
    private Order selectedOrder;

    private final JLabel countTitleLabel;
    private final JTextField customerSearchField;
    private final JComboBox<StatusFilterItem> statusFilterCombo;
    private final JTextField startDateField;
    private final JTextField endDateField;

    private final DefaultTableModel orderTableModel;
    private final JTable orderTable;

    private final AdminUiSupport.SegmentedSubTabs rightTabs;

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
    private final JLabel formStatusLabel;

    private final JLabel historyHeaderLabel;
    private final DefaultTableModel historyTableModel;
    private final JTable historyTable;

    private final DefaultTableModel alertTableModel;
    private final JTable alertTable;
    private final JTextArea selectedAlertDetailArea;

    public AdminOrderPanel() {
        this(new OrderDAO(), new NotificationDAO(), OrderSubject.createDefault(), null);
    }

    public AdminOrderPanel(Runnable onOrderDataChanged) {
        this(new OrderDAO(), new NotificationDAO(), OrderSubject.createDefault(), onOrderDataChanged);
    }

    public AdminOrderPanel(OrderDAO orderDAO, NotificationDAO notificationDAO,
                           OrderSubject orderSubject, Runnable onOrderDataChanged) {
        super(new BorderLayout());
        this.orderDAO = orderDAO != null ? orderDAO : new OrderDAO();
        this.notificationDAO = notificationDAO != null ? notificationDAO : new NotificationDAO();
        this.orderSubject = orderSubject != null ? orderSubject : OrderSubject.createDefault();
        this.onOrderDataChanged = onOrderDataChanged;
        setOpaque(false);

        // =====================================================================
        // SOL KART: SİPARİŞ FİLTRELERİ VE SİPARİŞ TABLOSU
        // =====================================================================
        JPanel leftCard = LunenComponents.createCardPanel(new BorderLayout(0, 12), 22);

        JPanel leftTopBlock = new JPanel(new BorderLayout(0, 10));
        leftTopBlock.setOpaque(false);

        JPanel leftHeader = new JPanel(new BorderLayout(10, 0));
        leftHeader.setOpaque(false);

        countTitleLabel = new JLabel("Sipariş & Operasyonlar");
        countTitleLabel.setFont(LunenTheme.FONT_H2);
        countTitleLabel.setForeground(LunenTheme.TEXT_PRIMARY);

        JButton refreshBtn = LunenComponents.createSecondaryButton("Tümünü Yenile");
        refreshBtn.addActionListener(e -> refreshData());

        leftHeader.add(countTitleLabel, BorderLayout.WEST);
        leftHeader.add(refreshBtn, BorderLayout.EAST);

        ResponsiveWrapPanel filterBar = new ResponsiveWrapPanel(FlowLayout.LEFT, 8, 6);
        filterBar.setOpaque(true);
        filterBar.setBackground(LunenTheme.BG_SUBTLE);
        filterBar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(LunenTheme.BORDER, 1, true),
                BorderFactory.createEmptyBorder(6, 6, 6, 6)
        ));

        customerSearchField = LunenComponents.createTextField("Müşteri, e-posta veya #ID...");
        customerSearchField.setPreferredSize(new Dimension(185, 34));
        customerSearchField.addActionListener(e -> handleFilter());

        DefaultComboBoxModel<StatusFilterItem> statusModel = new DefaultComboBoxModel<>();
        statusModel.addElement(new StatusFilterItem(null, "Tüm Durumlar"));
        for (OrderStatus status : OrderStatus.values()) {
            statusModel.addElement(new StatusFilterItem(status, status.getDisplayName()));
        }
        statusFilterCombo = new JComboBox<>(statusModel);
        statusFilterCombo.setFont(LunenTheme.FONT_BODY);
        statusFilterCombo.setPreferredSize(new Dimension(145, 34));

        startDateField = LunenComponents.createTextField("Başlangıç (YYYY-AA-GG)");
        startDateField.setPreferredSize(new Dimension(150, 34));
        startDateField.addActionListener(e -> handleFilter());

        endDateField = LunenComponents.createTextField("Bitiş (YYYY-AA-GG)");
        endDateField.setPreferredSize(new Dimension(140, 34));
        endDateField.addActionListener(e -> handleFilter());

        JButton filterBtn = LunenComponents.createPrimaryButton("Filtrele");
        filterBtn.setBorder(BorderFactory.createEmptyBorder(8, 14, 8, 14));
        filterBtn.addActionListener(e -> handleFilter());

        JButton clearFilterBtn = LunenComponents.createSecondaryButton("Temizle");
        clearFilterBtn.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(LunenTheme.BORDER_STRONG, 1, true),
                BorderFactory.createEmptyBorder(7, 12, 7, 12)
        ));
        clearFilterBtn.addActionListener(e -> handleClearFilters());

        filterBar.add(customerSearchField);
        filterBar.add(statusFilterCombo);
        filterBar.add(startDateField);
        filterBar.add(endDateField);
        filterBar.add(filterBtn);
        filterBar.add(clearFilterBtn);

        leftTopBlock.add(leftHeader, BorderLayout.NORTH);
        leftTopBlock.add(filterBar, BorderLayout.CENTER);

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
        orderTable.getColumnModel().getColumn(0).setCellRenderer(AdminUiSupport.centeredCellRenderer());
        orderTable.getColumnModel().getColumn(1).setPreferredWidth(150);
        orderTable.getColumnModel().getColumn(2).setPreferredWidth(128);
        orderTable.getColumnModel().getColumn(3).setPreferredWidth(68);
        orderTable.getColumnModel().getColumn(4).setPreferredWidth(100);
        orderTable.getColumnModel().getColumn(5).setPreferredWidth(124);
        orderTable.getColumnModel().getColumn(5).setCellRenderer(new OrderStatusCellRenderer());

        orderTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                onOrderSelected();
            }
        });

        JScrollPane orderScroll = new JScrollPane(orderTable);
        orderScroll.setColumnHeaderView(orderTable.getTableHeader());
        orderScroll.setBorder(BorderFactory.createLineBorder(LunenTheme.BORDER));
        orderScroll.getViewport().setBackground(LunenTheme.BG_CARD);
        orderScroll.setPreferredSize(new Dimension(480, 380));

        JLabel selectionHint = new JLabel("Sipariş kalemlerini ve durum geçişlerini yönetmek için tablodan bir sipariş seçin.");
        selectionHint.setFont(LunenTheme.FONT_SMALL);
        selectionHint.setForeground(LunenTheme.TEXT_MUTED);

        leftCard.add(leftTopBlock, BorderLayout.NORTH);
        leftCard.add(orderScroll, BorderLayout.CENTER);
        leftCard.add(selectionHint, BorderLayout.SOUTH);

        // =====================================================================
        // SAĞ KART: DETAY & STATE GEÇİŞLERİ | DENETİM İZİ | KRİTİK STOK UYARILARI
        // =====================================================================
        JPanel rightCard = LunenComponents.createCardPanel(new BorderLayout(0, 8), 22);
        rightTabs = new AdminUiSupport.SegmentedSubTabs();

        // --- ALT SEKME 1: SİPARİŞ DETAYI & STATE YÖNETİMİ ---
        JPanel detailContent = new JPanel();
        detailContent.setOpaque(false);
        detailContent.setLayout(new BoxLayout(detailContent, BoxLayout.Y_AXIS));
        detailContent.setBorder(BorderFactory.createEmptyBorder(4, 2, 8, 4));

        JPanel detailTopRow = new JPanel(new BorderLayout(8, 0));
        detailTopRow.setOpaque(false);
        detailTopRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        detailTopRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));

        detailHeaderLabel = new JLabel("Listeden bir sipariş seçin");
        detailHeaderLabel.setFont(LunenTheme.FONT_H3);
        detailHeaderLabel.setForeground(LunenTheme.TEXT_PRIMARY);

        statusBadgeSlot = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        statusBadgeSlot.setOpaque(false);

        detailTopRow.add(detailHeaderLabel, BorderLayout.WEST);
        detailTopRow.add(statusBadgeSlot, BorderLayout.EAST);

        JPanel infoBox = new JPanel();
        infoBox.setOpaque(true);
        infoBox.setBackground(LunenTheme.BG_SUBTLE);
        infoBox.setLayout(new BoxLayout(infoBox, BoxLayout.Y_AXIS));
        infoBox.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(LunenTheme.BORDER, 1, true),
                BorderFactory.createEmptyBorder(10, 12, 10, 12)
        ));
        infoBox.setAlignmentX(Component.LEFT_ALIGNMENT);
        infoBox.setMaximumSize(new Dimension(Integer.MAX_VALUE, 200));

        customerInfoLabel = createInfoLine("Müşteri: -");
        paymentInfoLabel = createInfoLine("Ödeme: -");
        addressInfoLabel = createInfoLine("Teslimat Adresi: -");

        infoBox.add(customerInfoLabel);
        infoBox.add(Box.createVerticalStrut(4));
        infoBox.add(paymentInfoLabel);
        infoBox.add(Box.createVerticalStrut(4));
        infoBox.add(addressInfoLabel);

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
        noteScroll.setMaximumSize(new Dimension(Integer.MAX_VALUE, 58));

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
        itemTable.getColumnModel().getColumn(1).setPreferredWidth(95);
        itemTable.getColumnModel().getColumn(2).setPreferredWidth(85);
        itemTable.getColumnModel().getColumn(3).setMaxWidth(50);
        itemTable.getColumnModel().getColumn(3).setCellRenderer(AdminUiSupport.centeredCellRenderer());
        itemTable.getColumnModel().getColumn(4).setPreferredWidth(85);
        itemTable.getColumnModel().getColumn(5).setPreferredWidth(90);

        JScrollPane itemScroll = new JScrollPane(itemTable);
        itemScroll.setColumnHeaderView(itemTable.getTableHeader());
        itemScroll.getViewport().setBackground(LunenTheme.BG_CARD);
        itemScroll.setPreferredSize(new Dimension(420, 148));
        itemScroll.setMaximumSize(new Dimension(Integer.MAX_VALUE, 170));
        itemScroll.setBorder(BorderFactory.createLineBorder(LunenTheme.BORDER, 1, true));
        itemScroll.setAlignmentX(Component.LEFT_ALIGNMENT);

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
        stateBtnRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));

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
        detailContent.add(Box.createVerticalStrut(8));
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
        rightTabs.addSubTab(SUBTAB_DETAIL, "Sipariş Detayı", tab1Scroll);

        // --- ALT SEKME 2: DURUM GEÇMİŞİ (AUDIT LOG) ---
        JPanel historyTab = new JPanel(new BorderLayout(0, 10));
        historyTab.setOpaque(false);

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

        JScrollPane historyScroll = new JScrollPane(historyTable);
        historyScroll.setColumnHeaderView(historyTable.getTableHeader());
        historyScroll.setBorder(BorderFactory.createLineBorder(LunenTheme.BORDER));
        historyScroll.getViewport().setBackground(LunenTheme.BG_CARD);

        historyTab.add(historyHeaderLabel, BorderLayout.NORTH);
        historyTab.add(historyScroll, BorderLayout.CENTER);
        rightTabs.addSubTab(SUBTAB_HISTORY, "Durum Geçmişi", historyTab);

        // --- ALT SEKME 3: CANLI STOK & OPERASYON UYARILARI ---
        JPanel alertsTab = new JPanel(new BorderLayout(0, 10));
        alertsTab.setOpaque(false);

        JPanel alertsHeader = new JPanel(new BorderLayout(8, 0));
        alertsHeader.setOpaque(false);

        JLabel alertsTitle = new JLabel("Canlı Stok & Operasyon Bildirimleri");
        alertsTitle.setFont(LunenTheme.FONT_BODY_BOLD);
        alertsTitle.setForeground(LunenTheme.TEXT_PRIMARY);

        JButton refreshAlertsBtn = LunenComponents.createSecondaryButton("Uyarıları Yenile");
        refreshAlertsBtn.addActionListener(e -> refreshStockAlerts());

        alertsHeader.add(alertsTitle, BorderLayout.WEST);
        alertsHeader.add(refreshAlertsBtn, BorderLayout.EAST);

        alertTableModel = new DefaultTableModel(
                new Object[]{"Tarih", "Tür", "Sipariş #", "Uyarı Mesajı"}, 0
        ) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };

        alertTable = new JTable(alertTableModel);
        LunenComponents.styleTable(alertTable);
        alertTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        alertTable.getColumnModel().getColumn(0).setPreferredWidth(122);
        alertTable.getColumnModel().getColumn(0).setMaxWidth(145);
        alertTable.getColumnModel().getColumn(1).setPreferredWidth(116);
        alertTable.getColumnModel().getColumn(1).setMaxWidth(135);
        alertTable.getColumnModel().getColumn(1).setCellRenderer(new AlertTypeCellRenderer());
        alertTable.getColumnModel().getColumn(2).setPreferredWidth(64);
        alertTable.getColumnModel().getColumn(2).setMaxWidth(76);
        alertTable.getColumnModel().getColumn(2).setCellRenderer(AdminUiSupport.centeredCellRenderer());
        alertTable.getColumnModel().getColumn(3).setPreferredWidth(320);
        alertTable.getColumnModel().getColumn(3).setCellRenderer(new WrappingMessageCellRenderer());

        JScrollPane alertScroll = new JScrollPane(alertTable);
        alertScroll.setColumnHeaderView(alertTable.getTableHeader());
        alertScroll.setBorder(BorderFactory.createLineBorder(LunenTheme.BORDER));
        alertScroll.getViewport().setBackground(LunenTheme.BG_CARD);

        JPanel alertDetailBox = new JPanel(new BorderLayout(0, 6));
        alertDetailBox.setOpaque(true);
        alertDetailBox.setBackground(LunenTheme.BG_SUBTLE);
        alertDetailBox.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(LunenTheme.BORDER, 1, true),
                BorderFactory.createEmptyBorder(10, 12, 10, 12)
        ));

        JLabel detailLbl = new JLabel("Seçili Bildirim Detayı");
        detailLbl.setFont(LunenTheme.FONT_SMALL_BOLD);
        detailLbl.setForeground(LunenTheme.TEXT_SECONDARY);

        selectedAlertDetailArea = new JTextArea(3, 20);
        selectedAlertDetailArea.setEditable(false);
        selectedAlertDetailArea.setFont(LunenTheme.FONT_BODY);
        selectedAlertDetailArea.setForeground(LunenTheme.TEXT_PRIMARY);
        selectedAlertDetailArea.setOpaque(false);
        selectedAlertDetailArea.setLineWrap(true);
        selectedAlertDetailArea.setWrapStyleWord(true);
        selectedAlertDetailArea.setText("Tam mesajı incelemek için yukarıdaki listeden bir bildirime tıklayın.");

        JScrollPane alertDetailScroll = new JScrollPane(selectedAlertDetailArea);
        alertDetailScroll.setBorder(BorderFactory.createEmptyBorder());
        alertDetailScroll.setOpaque(false);
        alertDetailScroll.getViewport().setOpaque(false);
        alertDetailScroll.setPreferredSize(new Dimension(200, 74));

        alertDetailBox.add(detailLbl, BorderLayout.NORTH);
        alertDetailBox.add(alertDetailScroll, BorderLayout.CENTER);

        alertTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                int row = alertTable.getSelectedRow();
                if (row >= 0 && row < alertTableModel.getRowCount()) {
                    Object date = alertTableModel.getValueAt(row, 0);
                    Object type = alertTableModel.getValueAt(row, 1);
                    Object orderNo = alertTableModel.getValueAt(row, 2);
                    Object msg = alertTableModel.getValueAt(row, 3);
                    selectedAlertDetailArea.setText(
                            "[" + type + " · Sipariş " + orderNo + " · " + date + "]\n" + msg
                    );
                    selectedAlertDetailArea.setCaretPosition(0);
                }
            }
        });

        alertsTab.add(alertsHeader, BorderLayout.NORTH);
        alertsTab.add(alertScroll, BorderLayout.CENTER);
        alertsTab.add(alertDetailBox, BorderLayout.SOUTH);
        rightTabs.addSubTab(SUBTAB_ALERTS, "Uyarılar", alertsTab);

        formStatusLabel = new JLabel(" ");
        formStatusLabel.setFont(LunenTheme.FONT_SMALL_BOLD);
        formStatusLabel.setForeground(LunenTheme.SUCCESS);

        rightCard.add(rightTabs, BorderLayout.CENTER);
        rightCard.add(formStatusLabel, BorderLayout.SOUTH);

        AdminUiSupport.AdminWorkspaceSplit split = new AdminUiSupport.AdminWorkspaceSplit(
                leftCard, rightCard, 0.52, 0.48, 920, 20, 560
        );
        add(split, BorderLayout.CENTER);
    }

    public void refreshData() {
        showStatus(" ", false);
        Integer keepOrderId = selectedOrder != null ? selectedOrder.getId() : null;
        loadFilteredOrders(keepOrderId);
        refreshStockAlerts();
    }

    private void handleFilter() {
        showStatus(" ", false);
        loadFilteredOrders(selectedOrder != null ? selectedOrder.getId() : null);
    }

    private void handleClearFilters() {
        customerSearchField.setText("");
        statusFilterCombo.setSelectedIndex(0);
        startDateField.setText("");
        endDateField.setText("");
        showStatus(" ", false);
        loadFilteredOrders(null);
    }

    private void loadFilteredOrders(Integer keepOrderId) {
        if (!hasOrderPermission()) {
            countTitleLabel.setText("Sipariş & Operasyonlar (Yetkisiz)");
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
            showStatus("Başlangıç tarihi YYYY-AA-GG formatında olmalıdır (ör. 2026-12-01).", true);
            startDateField.requestFocusInWindow();
            return;
        }
        if (!endDate.isEmpty() && !ISO_DATE_PATTERN.matcher(endDate).matches()) {
            showStatus("Bitiş tarihi YYYY-AA-GG formatında olmalıdır (ör. 2026-12-31).", true);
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

            countTitleLabel.setText("Sipariş & Operasyonlar (" + currentOrders.size() + ")");

            if (keepOrderId != null) {
                reselectOrderById(keepOrderId);
            } else {
                clearOrderDetail();
            }

        } catch (SecurityException ex) {
            showStatus(ex.getMessage(), true);
        } catch (RuntimeException ex) {
            showStatus("Siparişler yüklenemedi: " + ex.getMessage(), true);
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
        detailHeaderLabel.setText("Sipariş #" + order.getId() + " · " + safeText(order.getCreatedAt(), "-"));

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
                    + " — State deseni üzerinden geçerli aksiyonlar etkinleştirildi.");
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

            int keepId = selectedOrder.getId();
            loadFilteredOrders(keepId);
            refreshStockAlerts();
            showStatus("Sipariş #" + keepId + " durumu '" + newStatus.getDisplayName() + "' olarak güncellendi.", false);
            notifyExternalListeners();

        } catch (IllegalStateException | SecurityException ex) {
            selectedOrder.setStatus(oldStatus);
            showStatus(ex.getMessage(), true);
        } catch (RuntimeException ex) {
            selectedOrder.setStatus(oldStatus);
            showStatus("Durum güncellenemedi: " + ex.getMessage(), true);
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

            int keepId = selectedOrder.getId();
            loadFilteredOrders(keepId);
            refreshStockAlerts();
            showStatus("Sipariş #" + keepId + " iptal edildi ve ürün stokları iade edildi.", false);
            notifyExternalListeners();

        } catch (IllegalStateException | SecurityException ex) {
            selectedOrder.setStatus(oldStatus);
            showStatus(ex.getMessage(), true);
        } catch (RuntimeException ex) {
            selectedOrder.setStatus(oldStatus);
            showStatus("Sipariş iptal edilemedi: " + ex.getMessage(), true);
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
            showStatus("Durum geçmişi yüklenemedi: " + ex.getMessage(), true);
        }
    }

    public void refreshStockAlerts() {
        alertTableModel.setRowCount(0);
        selectedAlertDetailArea.setText("Tam mesajı incelemek için yukarıdaki listeden bir bildirime tıklayın.");
        if (!hasAlertPermission()) {
            rightTabs.setSubTabTitle(SUBTAB_ALERTS, "Uyarılar");
            return;
        }

        try {
            List<Notification> alerts = notificationDAO.getAdminOperationalAlerts();
            for (Notification alert : alerts) {
                String typeLabel = Notification.TYPE_ADDRESS_CHANGE.equals(alert.getType())
                        ? "Adres Değişikliği"
                        : "Kritik Stok";
                alertTableModel.addRow(new Object[]{
                        safeText(alert.getCreatedAt(), "-"),
                        typeLabel,
                        "#" + alert.getOrderId(),
                        alert.getMessage()
                });
            }
            rightTabs.setSubTabTitle(SUBTAB_ALERTS, alerts.isEmpty()
                    ? "Uyarılar"
                    : "Uyarılar (" + alerts.size() + ")");
        } catch (RuntimeException ex) {
            showStatus("Operasyon uyarıları yüklenemedi: " + ex.getMessage(), true);
        }
    }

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

    public void setOnOrderDataChanged(Runnable onOrderDataChanged) {
        this.onOrderDataChanged = onOrderDataChanged;
    }

    private void showStatus(String message, boolean error) {
        formStatusLabel.setForeground(error ? LunenTheme.DANGER : LunenTheme.SUCCESS);
        formStatusLabel.setText(message != null && !message.isBlank() ? message : " ");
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
        lbl.setForeground(LunenTheme.TEXT_PRIMARY);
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

    private JLabel createRightAlignedLabel(String text, Font font) {
        JLabel lbl = new JLabel(text, SwingConstants.RIGHT);
        lbl.setFont(font);
        lbl.setForeground(LunenTheme.TEXT_PRIMARY);
        return lbl;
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

    private static final class OrderStatusCellRenderer extends AdminUiSupport.PillBadgeCellRenderer {
        @Override
        protected BadgeStyle resolveStyle(Object value) {
            if (value instanceof OrderStatus status) {
                return switch (status) {
                    case CREATED -> new BadgeStyle(status.getDisplayName(), LunenTheme.BG_SUBTLE, LunenTheme.TEXT_PRIMARY);
                    case APPROVED, SHIPPED -> new BadgeStyle(status.getDisplayName(), LunenTheme.INFO_SOFT, LunenTheme.INFO);
                    case PREPARING -> new BadgeStyle(status.getDisplayName(), LunenTheme.WARNING_SOFT, LunenTheme.WARNING);
                    case DELIVERED -> new BadgeStyle(status.getDisplayName(), LunenTheme.SUCCESS_SOFT, LunenTheme.SUCCESS);
                    case CANCELLED -> new BadgeStyle(status.getDisplayName(), LunenTheme.DANGER_SOFT, LunenTheme.DANGER);
                };
            }
            String text = value != null ? value.toString() : "-";
            return new BadgeStyle(text, LunenTheme.BG_SUBTLE, LunenTheme.TEXT_SECONDARY);
        }
    }

    private static final class AlertTypeCellRenderer extends AdminUiSupport.PillBadgeCellRenderer {
        @Override
        protected BadgeStyle resolveStyle(Object value) {
            String text = value != null ? value.toString() : "-";
            if ("Adres Değişikliği".equals(text)) {
                return new BadgeStyle(text, LunenTheme.INFO_SOFT, LunenTheme.INFO);
            }
            if ("Kritik Stok".equals(text)) {
                return new BadgeStyle(text, LunenTheme.DANGER_SOFT, LunenTheme.DANGER);
            }
            return new BadgeStyle(text, LunenTheme.BG_SUBTLE, LunenTheme.TEXT_SECONDARY);
        }
    }

    private static final class WrappingMessageCellRenderer extends JTextArea implements TableCellRenderer {
        WrappingMessageCellRenderer() {
            setLineWrap(true);
            setWrapStyleWord(true);
            setOpaque(true);
            setFont(LunenTheme.FONT_BODY);
            setBorder(BorderFactory.createEmptyBorder(6, 8, 6, 8));
        }

        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected,
                                                       boolean hasFocus, int row, int column) {
            String text = value != null ? value.toString() : "";
            setText(text);
            setToolTipText("<html><body style='width:320px'>" + text + "</body></html>");
            if (isSelected) {
                setBackground(table.getSelectionBackground());
                setForeground(table.getSelectionForeground());
            } else {
                setBackground(LunenTheme.BG_CARD);
                setForeground(LunenTheme.TEXT_PRIMARY);
            }

            int colWidth = Math.max(120, table.getColumnModel().getColumn(column).getWidth());
            setSize(colWidth, Short.MAX_VALUE);
            int preferredHeight = Math.max(38, getPreferredSize().height + 4);
            if (table.getRowHeight(row) != preferredHeight) {
                table.setRowHeight(row, preferredHeight);
            }
            return this;
        }
    }
}