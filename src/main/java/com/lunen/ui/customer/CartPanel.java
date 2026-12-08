package com.lunen.ui.customer;

import com.lunen.dao.AddressDAO;
import com.lunen.dao.CartDAO;
import com.lunen.model.CartItem;
import com.lunen.model.Order;
import com.lunen.model.User;
import com.lunen.model.UserAddress;
import com.lunen.patterns.builder.CustomPCBuilder;
import com.lunen.security.SessionManager;
import com.lunen.ui.theme.LunenComponents;
import com.lunen.ui.theme.LunenFooter;
import com.lunen.ui.theme.LunenIcons;
import com.lunen.ui.theme.LunenSplitCapsule;
import com.lunen.ui.theme.LunenTheme;
import com.lunen.ui.theme.ResponsiveSplitPanel;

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
import javax.swing.JSeparator;
import javax.swing.JTextField;
import javax.swing.SwingConstants;

import java.util.function.Consumer;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.IntConsumer;

/**
 * Çizime uygun, responsive LUNEN Sepet sayfası.
 */
public class CartPanel extends JPanel {

    private final CartDAO cartDAO;
    private final AddressDAO addressDAO;

    private final LunenComponents.ResponsivePageContainer page;
    private final JPanel itemsListPanel;
    private final JTextField orderNoteField;
    private final JComboBox<UserAddress> addressCombo;
    private final JLabel selectedAddressDetailLbl;
    private final JButton editAddressBtn;

    private final JLabel subtotalValueLbl;
    private final JLabel shippingValueLbl;
    private final JLabel shippingHintLbl;
    private final JLabel grandTotalValueLbl;
    private final LunenSplitCapsule checkoutCapsule;
    private final LunenFooter footer;

    private List<CartItem> currentItems = new ArrayList<>();
    private List<UserAddress> currentAddresses = new ArrayList<>();
    private final Set<String> expandedBundles = new HashSet<>();

    private Runnable onBack;
    private BiConsumer<UserAddress, String> onProceedToCheckout;
    private IntConsumer onCartCountChanged;
    private Runnable onRequestNewAddress;
    private Consumer<UserAddress> onRequestEditAddress;
    private IntConsumer onProductClick;
    private BiConsumer<String, List<CartItem>> onEditBundle;

    public CartPanel(CartDAO cartDAO, AddressDAO addressDAO) {
        super(new BorderLayout());
        this.cartDAO = cartDAO;
        this.addressDAO = addressDAO;
        setBackground(LunenTheme.BG_PAGE);

        page = new LunenComponents.ResponsivePageContainer(1280);

        // 1. Üst Geri Tuşu + Sayfa Başlığı
        JPanel topRow = new JPanel(new BorderLayout(0, 6));
        topRow.setOpaque(false);

        JButton backBtn = LunenComponents.createBackButton("Alışverişe Dön");
        backBtn.addActionListener(e -> {
            if (onBack != null) onBack.run();
        });
        JPanel backWrap = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        backWrap.setOpaque(false);
        backWrap.add(backBtn);

        JLabel titleLbl = new JLabel("Sepetiniz");
        titleLbl.setFont(LunenTheme.FONT_H1);
        titleLbl.setForeground(LunenTheme.TEXT_PRIMARY);

        topRow.add(backWrap, BorderLayout.NORTH);
        topRow.add(titleLbl, BorderLayout.SOUTH);
        page.addSection(topRow, 18);

        // 2. Sol Kart: Ürün Listesi + Sipariş Notu
        JPanel leftCard = LunenComponents.createCardPanel(new BorderLayout(0, 14), 22);

        JPanel tableHeader = new JPanel(new GridBagLayout());
        tableHeader.setOpaque(false);
        tableHeader.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, LunenTheme.BORDER),
                BorderFactory.createEmptyBorder(0, 0, 10, 0)
        ));
        addHeaderCell(tableHeader, "Ürün", 0, 0.56, SwingConstants.LEFT);
        addHeaderCell(tableHeader, "Adet", 1, 0.22, SwingConstants.CENTER);
        addHeaderCell(tableHeader, "Fiyat", 2, 0.22, SwingConstants.RIGHT);

        itemsListPanel = new JPanel(new GridBagLayout());
        itemsListPanel.setOpaque(false);

        JPanel noteWrap = new JPanel(new BorderLayout(0, 6));
        noteWrap.setOpaque(false);
        noteWrap.setBorder(BorderFactory.createEmptyBorder(8, 0, 0, 0));

        JLabel noteLbl = new JLabel("Sipariş Notu");
        noteLbl.setFont(LunenTheme.FONT_SMALL_BOLD);
        noteLbl.setForeground(LunenTheme.TEXT_SECONDARY);

        orderNoteField = LunenComponents.createTextField("Teslimat veya paketleme ile ilgili notunuzu buraya yazabilirsiniz...");
        orderNoteField.setPreferredSize(new Dimension(100, 40));

        noteWrap.add(noteLbl, BorderLayout.NORTH);
        noteWrap.add(orderNoteField, BorderLayout.CENTER);

        leftCard.add(tableHeader, BorderLayout.NORTH);
        leftCard.add(itemsListPanel, BorderLayout.CENTER);
        leftCard.add(noteWrap, BorderLayout.SOUTH);

        // 3. Sağ Kart: Adres Seçici + Toplamlar + Ödeme Yap Kapsülü
        JPanel rightCard = LunenComponents.createCardPanel(new GridBagLayout(), 22);
        int r = 0;

        // Adres Kutusu
        LunenComponents.RoundedPanel addressBox = new LunenComponents.RoundedPanel(
                new BorderLayout(0, 8), 12, LunenTheme.BG_PAGE, LunenTheme.BORDER
        );
        addressBox.setBorder(BorderFactory.createEmptyBorder(12, 14, 12, 14));

        JPanel addrTop = new JPanel(new BorderLayout(8, 0));
        addrTop.setOpaque(false);
        JLabel addrTitle = new JLabel("Teslimat Adresi & İletişim");
        addrTitle.setFont(LunenTheme.FONT_SMALL_BOLD);
        addrTitle.setForeground(LunenTheme.TEXT_PRIMARY);

        JPanel addrActions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        addrActions.setOpaque(false);

        editAddressBtn = createInlineActionBtn("Düzenle");
        editAddressBtn.addActionListener(e -> openEditAddressDialog());

        JButton addAddressBtn = createInlineActionBtn("+ Ekle");
        addAddressBtn.addActionListener(e -> openNewAddressDialog());

        addrActions.add(editAddressBtn);
        addrActions.add(addAddressBtn);

        addrTop.add(addrTitle, BorderLayout.WEST);
        addrTop.add(addrActions, BorderLayout.EAST);

        addressCombo = new JComboBox<>();
        addressCombo.setFont(LunenTheme.FONT_BODY);
        addressCombo.setPreferredSize(new Dimension(100, 36));
        addressCombo.addActionListener(e -> updateSelectedAddressPreview());

        selectedAddressDetailLbl = new JLabel(" ");
        selectedAddressDetailLbl.setFont(LunenTheme.FONT_SMALL);
        selectedAddressDetailLbl.setForeground(LunenTheme.TEXT_SECONDARY);

        addressBox.add(addrTop, BorderLayout.NORTH);
        addressBox.add(addressCombo, BorderLayout.CENTER);
        addressBox.add(selectedAddressDetailLbl, BorderLayout.SOUTH);

        addRightRow(rightCard, addressBox, r++, 0, 16);

        JLabel summaryHeading = new JLabel("Sipariş Özeti");
        summaryHeading.setFont(LunenTheme.FONT_H3);
        summaryHeading.setForeground(LunenTheme.TEXT_PRIMARY);
        addRightRow(rightCard, summaryHeading, r++, 0, 12);

        subtotalValueLbl = new JLabel("0,00 TL", SwingConstants.RIGHT);
        subtotalValueLbl.setFont(LunenTheme.FONT_BODY_BOLD);
        addRightRow(rightCard, createSummaryRow("Alt Toplam", subtotalValueLbl), r++, 0, 8);

        shippingValueLbl = new JLabel("0,00 TL", SwingConstants.RIGHT);
        shippingValueLbl.setFont(LunenTheme.FONT_BODY_BOLD);
        addRightRow(rightCard, createSummaryRow("Kargo", shippingValueLbl), r++, 0, 6);

        shippingHintLbl = new JLabel(" ");
        shippingHintLbl.setFont(LunenTheme.FONT_SMALL);
        shippingHintLbl.setForeground(LunenTheme.TEXT_MUTED);
        addRightRow(rightCard, shippingHintLbl, r++, 0, 12);

        JSeparator sep = new JSeparator();
        sep.setForeground(LunenTheme.BORDER);
        addRightRow(rightCard, sep, r++, 0, 12);

        grandTotalValueLbl = new JLabel("0,00 TL", SwingConstants.RIGHT);
        grandTotalValueLbl.setFont(LunenTheme.FONT_H2);
        grandTotalValueLbl.setForeground(LunenTheme.PRIMARY);
        JLabel grandLabel = new JLabel("Toplam Ücret");
        grandLabel.setFont(LunenTheme.FONT_H3);
        grandLabel.setForeground(LunenTheme.TEXT_PRIMARY);

        JPanel grandRow = new JPanel(new BorderLayout());
        grandRow.setOpaque(false);
        grandRow.add(grandLabel, BorderLayout.WEST);
        grandRow.add(grandTotalValueLbl, BorderLayout.EAST);
        addRightRow(rightCard, grandRow, r++, 0, 18);

        checkoutCapsule = new LunenSplitCapsule("0,00 TL", "Ödeme Yap", 0.44, 320, 500, 46, 16);
        checkoutCapsule.setOnClick(this::handleProceedToCheckout);
        addRightRow(rightCard, checkoutCapsule, r++, 0, 0);

        // 4. Responsive İki Sütun (Dar pencerede özet kartı otomatik alta geçer)
        ResponsiveSplitPanel split = new ResponsiveSplitPanel(leftCard, rightCard, 0.64, 0.36, 860, 20);
        page.addSection(split, 28);

        // 5. En Altta Tam Genişlikli Footer
        footer = new LunenFooter();
        page.setFooter(footer);

        JScrollPane scrollPane = LunenComponents.createCleanScrollPane(page);
        add(scrollPane, BorderLayout.CENTER);
    }

    public void refreshData() {
    refreshData(null);
}

public void refreshData(Integer selectAddressId) {
    User current = SessionManager.getInstance().getCurrentUser();
    if (current == null || !SessionManager.getInstance().isCustomer()) {
        return;
    }
    currentItems = cartDAO.getCartItems(current.getId());
    loadAddresses(current.getId(), selectAddressId);
    renderCartItems();
    updateTotals();
    notifyCartCount();
}

    private void loadAddresses(int userId, Integer selectAddressId) {
        currentAddresses = addressDAO.getAddressesByUserId(userId);
        DefaultComboBoxModel<UserAddress> model = new DefaultComboBoxModel<>();
        int indexToSelect = 0;
        for (int i = 0; i < currentAddresses.size(); i++) {
            UserAddress addr = currentAddresses.get(i);
            model.addElement(addr);
            if (selectAddressId != null && addr.getId() == selectAddressId) {
                indexToSelect = i;
            }
        }
        addressCombo.setModel(model);
        boolean hasAddress = !currentAddresses.isEmpty();
        addressCombo.setVisible(hasAddress);
        editAddressBtn.setVisible(hasAddress);
        if (hasAddress) {
            addressCombo.setSelectedIndex(indexToSelect);
        }
        updateSelectedAddressPreview();
    }

    private void updateSelectedAddressPreview() {
        UserAddress selected = (UserAddress) addressCombo.getSelectedItem();
        if (selected == null) {
            selectedAddressDetailLbl.setText("<html>Kayıtlı adresiniz yok. Devam etmek için <b>+ Ekle</b> ile adres ekleyin.</html>");
            selectedAddressDetailLbl.setForeground(LunenTheme.DANGER);
        } else {
            selectedAddressDetailLbl.setText(
                    "<html><b>" + escapeHtml(selected.getRecipientFullName()) + "</b> · "
                            + escapeHtml(selected.getPhone()) + "<br>"
                            + escapeHtml(selected.getFormattedAddress()) + "</html>"
            );
            selectedAddressDetailLbl.setForeground(LunenTheme.TEXT_SECONDARY);
        }
    }

    private void renderCartItems() {
        itemsListPanel.removeAll();

        if (currentItems.isEmpty()) {
            JPanel emptyWrap = new JPanel();
            emptyWrap.setOpaque(false);
            emptyWrap.setLayout(new BoxLayout(emptyWrap, BoxLayout.Y_AXIS));
            emptyWrap.setBorder(BorderFactory.createEmptyBorder(40, 12, 40, 12));

            JLabel emptyTitle = new JLabel("Sepetiniz şu an boş");
            emptyTitle.setFont(LunenTheme.FONT_H3);
            emptyTitle.setForeground(LunenTheme.TEXT_PRIMARY);
            emptyTitle.setAlignmentX(CENTER_ALIGNMENT);

            JLabel emptySub = new JLabel("Beğendiğiniz ürünleri veya kendi topladığınız PC'yi sepete ekleyebilirsiniz.");
            emptySub.setFont(LunenTheme.FONT_BODY);
            emptySub.setForeground(LunenTheme.TEXT_SECONDARY);
            emptySub.setAlignmentX(CENTER_ALIGNMENT);

            emptyWrap.add(emptyTitle);
            emptyWrap.add(Box.createVerticalStrut(6));
            emptyWrap.add(emptySub);

            GridBagConstraints gbc = new GridBagConstraints();
            gbc.gridx = 0;
            gbc.gridy = 0;
            gbc.weightx = 1.0;
            gbc.fill = GridBagConstraints.HORIZONTAL;
            itemsListPanel.add(emptyWrap, gbc);
        } else {
            List<CartItem> regularItems = new ArrayList<>();
            Map<String, List<CartItem>> bundleGroups = new LinkedHashMap<>();
            for (CartItem item : currentItems) {
                if (item.getBundleName() != null && !item.getBundleName().isBlank()) {
                    bundleGroups.computeIfAbsent(item.getBundleName(), k -> new ArrayList<>()).add(item);
                } else {
                    regularItems.add(item);
                }
            }

            int totalDisplayRows = regularItems.size() + bundleGroups.size();
            int rowIdx = 0;

            for (CartItem item : regularItems) {
                JPanel rowPanel = buildCartItemRow(item, rowIdx < totalDisplayRows - 1);
                addCartRow(rowPanel, rowIdx++);
            }

            for (Map.Entry<String, List<CartItem>> entry : bundleGroups.entrySet()) {
                JPanel bundleRow = buildBundleRow(entry.getKey(), entry.getValue(), rowIdx < totalDisplayRows - 1);
                addCartRow(bundleRow, rowIdx++);
            }
        }

        itemsListPanel.revalidate();
        itemsListPanel.repaint();
        page.revalidate();
        page.repaint();
    }

    private void addCartRow(JPanel rowPanel, int rowIndex) {
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridx = 0;
        gbc.gridy = rowIndex;
        gbc.weightx = 1.0;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.anchor = GridBagConstraints.NORTH;
        itemsListPanel.add(rowPanel, gbc);
    }

    /**
     * Bir toplama PC paketini sepette tek satır olarak gösterir:
     * - Adına veya görseline tıklandığında CustomPCPanel düzenleme moduna kaldığı yerden geçer.
     * - Açılır "Parçaları Göster" butonuyla tüm seçili bileşenler yalnızca okunur (ekleme/çıkarma olmadan) listelenir.
     * - Paket yalnızca bir bütün olarak kaldırılabilir; tekil parça silinerek eksik PC bırakılamaz.
     */
    private JPanel buildBundleRow(String bundleName, List<CartItem> bundleItems, boolean showBottomBorder) {
        List<CartItem> sortedParts = new ArrayList<>(bundleItems);
        sortedParts.sort(Comparator.comparingInt(c -> partOrderIndex(c.getPcPartType())));

        double bundleTotal = 0.0;
        Set<String> presentTypes = new HashSet<>();
        for (CartItem part : sortedParts) {
            bundleTotal += part.getLineTotal();
            if (part.getPcPartType() != null) {
                presentTypes.add(part.getPcPartType());
            }
        }
        boolean complete = presentTypes.containsAll(CustomPCBuilder.REQUIRED_PARTS);
        boolean expanded = expandedBundles.contains(bundleName);

        JPanel container = new JPanel(new BorderLayout(0, 10));
        container.setOpaque(false);
        container.setBorder(BorderFactory.createCompoundBorder(
                showBottomBorder
                        ? BorderFactory.createMatteBorder(0, 0, 1, 0, LunenTheme.BORDER)
                        : BorderFactory.createEmptyBorder(),
                BorderFactory.createEmptyBorder(14, 0, 14, 0)
        ));

        // 1. Ana Paket Satırı (Ürün | Adet | Fiyat)
        JPanel mainRow = new JPanel(new GridBagLayout());
        mainRow.setOpaque(false);

        JPanel productCol = new JPanel(new BorderLayout(12, 0));
        productCol.setOpaque(false);

        JLabel thumb = LunenComponents.createProductImageBox("images/pc_nova.png", "PC", 68, 68);
        thumb.setPreferredSize(new Dimension(68, 68));
        thumb.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        thumb.setToolTipText("Toplama PC parçalarını düzenlemek için tıklayın");

        JPanel textCol = new JPanel();
        textCol.setOpaque(false);
        textCol.setLayout(new BoxLayout(textCol, BoxLayout.Y_AXIS));

        JLabel badgeLbl = new JLabel(complete
                ? "Özel Toplama PC · " + sortedParts.size() + " Bileşen"
                : "Eksik Parçalı Sistem (" + presentTypes.size() + "/6) — Düzenleyin");
        badgeLbl.setFont(new Font("Segoe UI", Font.BOLD, 10));
        badgeLbl.setForeground(complete ? LunenTheme.ACCENT : LunenTheme.DANGER);
        badgeLbl.setAlignmentX(LEFT_ALIGNMENT);

        JLabel nameLbl = new JLabel(bundleName);
        nameLbl.setFont(LunenTheme.FONT_BODY_BOLD);
        nameLbl.setForeground(LunenTheme.TEXT_PRIMARY);
        nameLbl.setAlignmentX(LEFT_ALIGNMENT);
        nameLbl.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        nameLbl.setToolTipText("Toplama PC parçalarını düzenlemek için tıklayın");

        java.awt.event.MouseAdapter editBundleListener = new java.awt.event.MouseAdapter() {
            @Override
            public void mouseEntered(java.awt.event.MouseEvent e) {
                nameLbl.setForeground(LunenTheme.ACCENT);
            }

            @Override
            public void mouseExited(java.awt.event.MouseEvent e) {
                nameLbl.setForeground(LunenTheme.TEXT_PRIMARY);
            }

            @Override
            public void mouseClicked(java.awt.event.MouseEvent e) {
                if (onEditBundle != null) {
                    onEditBundle.accept(bundleName, sortedParts);
                }
            }
        };
        thumb.addMouseListener(editBundleListener);
        nameLbl.addMouseListener(editBundleListener);

        // Açılır parça detay butonu + düzenleme ipucu
        JPanel controlsRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        controlsRow.setOpaque(false);
        controlsRow.setAlignmentX(LEFT_ALIGNMENT);

        JButton togglePartsBtn = new JButton(
                expanded ? "Parçaları Gizle" : "Parçaları Göster (" + sortedParts.size() + ")",
                expanded
                        ? LunenIcons.chevronUp(12, LunenTheme.ACCENT)
                        : LunenIcons.chevronDown(12, LunenTheme.TEXT_SECONDARY)
        );
        togglePartsBtn.setFont(LunenTheme.FONT_SMALL_BOLD);
        togglePartsBtn.setForeground(expanded ? LunenTheme.ACCENT : LunenTheme.TEXT_SECONDARY);
        togglePartsBtn.setHorizontalTextPosition(SwingConstants.LEFT);
        togglePartsBtn.setIconTextGap(5);
        togglePartsBtn.setContentAreaFilled(false);
        togglePartsBtn.setBorderPainted(false);
        togglePartsBtn.setFocusPainted(false);
        togglePartsBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        togglePartsBtn.setBorder(BorderFactory.createEmptyBorder(3, 0, 2, 10));
        togglePartsBtn.addActionListener(e -> {
            if (expandedBundles.contains(bundleName)) {
                expandedBundles.remove(bundleName);
            } else {
                expandedBundles.add(bundleName);
            }
            renderCartItems();
        });

        JButton editLinkBtn = createInlineActionBtn("Düzenle");
        editLinkBtn.addActionListener(e -> {
            if (onEditBundle != null) {
                onEditBundle.accept(bundleName, sortedParts);
            }
        });

        controlsRow.add(togglePartsBtn);
        controlsRow.add(editLinkBtn);

        textCol.add(badgeLbl);
        textCol.add(Box.createVerticalStrut(2));
        textCol.add(nameLbl);
        textCol.add(Box.createVerticalStrut(4));
        textCol.add(controlsRow);

        productCol.add(thumb, BorderLayout.WEST);
        productCol.add(textCol, BorderLayout.CENTER);

        // 2. Orta Sütun: Tek kutu içinde adet ("1") ve çöp kutusu kaldırma ikonu
        JPanel qtyWrap = new JPanel(new FlowLayout(FlowLayout.CENTER, 0, 0));
        qtyWrap.setOpaque(false);
        qtyWrap.add(createBundleActionBox(bundleName));

        // 3. Sağ Sütun: Paket Toplam Fiyatı
        JLabel priceLbl = new JLabel(LunenTheme.formatPrice(bundleTotal), SwingConstants.RIGHT);
        priceLbl.setFont(LunenTheme.FONT_PRICE);
        priceLbl.setForeground(LunenTheme.PRIMARY);

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridy = 0;
        gbc.anchor = GridBagConstraints.CENTER;

        gbc.gridx = 0;
        gbc.weightx = 0.56;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        mainRow.add(productCol, gbc);

        gbc.gridx = 1;
        gbc.weightx = 0.22;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        mainRow.add(qtyWrap, gbc);

        gbc.gridx = 2;
        gbc.weightx = 0.22;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        mainRow.add(priceLbl, gbc);

        container.add(mainRow, BorderLayout.NORTH);

        // 4. Açılır Salt-Okunur Parça Listesi (Ekleme / Çıkarma Yok)
        if (expanded) {
            LunenComponents.RoundedPanel drawer = new LunenComponents.RoundedPanel(
                    new BorderLayout(0, 8), 12, LunenTheme.BG_PAGE, LunenTheme.BORDER
            );
            drawer.setBorder(BorderFactory.createEmptyBorder(12, 16, 12, 16));

            JPanel partsList = new JPanel();
            partsList.setOpaque(false);
            partsList.setLayout(new BoxLayout(partsList, BoxLayout.Y_AXIS));

            for (int i = 0; i < sortedParts.size(); i++) {
                CartItem part = sortedParts.get(i);
                JPanel pRow = new JPanel(new BorderLayout(10, 0));
                pRow.setOpaque(false);
                pRow.setBorder(BorderFactory.createCompoundBorder(
                        i < sortedParts.size() - 1
                                ? BorderFactory.createMatteBorder(0, 0, 1, 0, LunenTheme.BORDER)
                                : BorderFactory.createEmptyBorder(),
                        BorderFactory.createEmptyBorder(6, 0, 6, 0)
                ));

                JPanel pLeft = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
                pLeft.setOpaque(false);

                JLabel slotChip = new JLabel(partSlotLabel(part.getPcPartType()));
                slotChip.setFont(new Font("Segoe UI", Font.BOLD, 10));
                slotChip.setForeground(LunenTheme.TEXT_SECONDARY);
                slotChip.setBackground(LunenTheme.BG_CARD);
                slotChip.setOpaque(true);
                slotChip.setBorder(BorderFactory.createCompoundBorder(
                        BorderFactory.createLineBorder(LunenTheme.BORDER),
                        BorderFactory.createEmptyBorder(2, 7, 2, 7)
                ));

                String qtyPrefix = part.getQuantity() > 1 ? part.getQuantity() + "x " : "";
                JLabel pName = new JLabel(qtyPrefix + part.getProductName());
                pName.setFont(LunenTheme.FONT_SMALL_BOLD);
                pName.setForeground(LunenTheme.TEXT_PRIMARY);

                pLeft.add(slotChip);
                pLeft.add(pName);

                JLabel pPrice = new JLabel(LunenTheme.formatPrice(part.getLineTotal()), SwingConstants.RIGHT);
                pPrice.setFont(LunenTheme.FONT_SMALL_BOLD);
                pPrice.setForeground(LunenTheme.TEXT_SECONDARY);

                pRow.add(pLeft, BorderLayout.CENTER);
                pRow.add(pPrice, BorderLayout.EAST);
                partsList.add(pRow);
            }

            JLabel editNote = new JLabel("Parçaları değiştirmek için sistem adına veya görseline tıklayın.");
            editNote.setFont(new Font("Segoe UI", Font.ITALIC, 11));
            editNote.setForeground(LunenTheme.TEXT_MUTED);
            editNote.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            editNote.addMouseListener(editBundleListener);

            drawer.add(partsList, BorderLayout.CENTER);
            drawer.add(editNote, BorderLayout.SOUTH);
            container.add(drawer, BorderLayout.CENTER);
        }

        return container;
    }

    private JPanel createBundleActionBox(String bundleName) {
        LunenComponents.RoundedPanel box = new LunenComponents.RoundedPanel(
                new BorderLayout(), 10, LunenTheme.BG_CARD, LunenTheme.BORDER_STRONG
        );
        box.setPreferredSize(new Dimension(102, 34));

        JLabel countLbl = new JLabel("1", SwingConstants.CENTER);
        countLbl.setFont(LunenTheme.FONT_BODY_BOLD);
        countLbl.setForeground(LunenTheme.TEXT_PRIMARY);
        countLbl.setBorder(BorderFactory.createMatteBorder(0, 0, 0, 1, LunenTheme.BORDER));

        JButton trashBtn = new JButton(LunenIcons.trash(15, LunenTheme.TEXT_SECONDARY));
        trashBtn.setPreferredSize(new Dimension(40, 32));
        trashBtn.setContentAreaFilled(false);
        trashBtn.setBorderPainted(false);
        trashBtn.setFocusPainted(false);
        trashBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        trashBtn.setToolTipText("Sistemi sepetten kaldır");
        trashBtn.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override
            public void mouseEntered(java.awt.event.MouseEvent e) {
                trashBtn.setIcon(LunenIcons.trash(15, LunenTheme.DANGER));
            }

            @Override
            public void mouseExited(java.awt.event.MouseEvent e) {
                trashBtn.setIcon(LunenIcons.trash(15, LunenTheme.TEXT_SECONDARY));
            }
        });
        trashBtn.addActionListener(e -> handleRemoveBundle(bundleName));

        box.add(countLbl, BorderLayout.CENTER);
        box.add(trashBtn, BorderLayout.EAST);
        return box;
    }

    private void handleRemoveBundle(String bundleName) {
        int choice = JOptionPane.showConfirmDialog(
                this,
                "\"" + bundleName + "\" toplama PC sistemini tüm parçalarıyla birlikte sepetten çıkarmak istiyor musunuz?",
                "Sistemi Sepetten Çıkar",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.QUESTION_MESSAGE
        );
        if (choice != JOptionPane.YES_OPTION) {
            return;
        }
        int userId = SessionManager.getInstance().getCurrentUser().getId();
        cartDAO.removeBundle(userId, bundleName);
        expandedBundles.remove(bundleName);
        refreshData();
    }

    private static int partOrderIndex(String partType) {
        if (partType == null) return 99;
        int idx = CustomPCBuilder.REQUIRED_PARTS.indexOf(partType);
        return idx >= 0 ? idx : 99;
    }

    private static String partSlotLabel(String partType) {
        if (partType == null) return "Bileşen";
        return switch (partType) {
            case CustomPCBuilder.PART_CPU -> "İşlemci";
            case CustomPCBuilder.PART_GPU -> "Ekran Kartı";
            case CustomPCBuilder.PART_MOTHERBOARD -> "Anakart";
            case CustomPCBuilder.PART_RAM -> "RAM";
            case CustomPCBuilder.PART_SSD -> "SSD";
            case CustomPCBuilder.PART_CASE_PSU -> "Kasa & PSU";
            default -> partType;
        };
    }

    private JPanel buildCartItemRow(CartItem item, boolean showBottomBorder) {
        JPanel row = new JPanel(new GridBagLayout());
        row.setOpaque(false);
        row.setBorder(BorderFactory.createCompoundBorder(
                showBottomBorder
                        ? BorderFactory.createMatteBorder(0, 0, 1, 0, LunenTheme.BORDER)
                        : BorderFactory.createEmptyBorder(),
                BorderFactory.createEmptyBorder(14, 0, 14, 0)
        ));

        // 1. Ürün Görseli + Adı + Varyantı (+ varsa PC Paketi rozeti)
        JPanel productCol = new JPanel(new BorderLayout(12, 0));
        productCol.setOpaque(false);

        JLabel thumb = LunenComponents.createProductImageBox(item.getImagePath(), item.getProductName(), 68, 68);
        thumb.setPreferredSize(new Dimension(68, 68));

        JPanel textCol = new JPanel();
        textCol.setOpaque(false);
        textCol.setLayout(new BoxLayout(textCol, BoxLayout.Y_AXIS));

        if (item.getBundleName() != null && !item.getBundleName().isBlank()) {
            JLabel bundleBadge = new JLabel(item.getBundleName());
            bundleBadge.setFont(new java.awt.Font("Segoe UI", java.awt.Font.BOLD, 10));
            bundleBadge.setForeground(LunenTheme.ACCENT);
            bundleBadge.setAlignmentX(LEFT_ALIGNMENT);
            textCol.add(bundleBadge);
        }

        JLabel nameLbl = new JLabel(item.getProductName());
        nameLbl.setFont(LunenTheme.FONT_BODY_BOLD);
        nameLbl.setForeground(LunenTheme.TEXT_PRIMARY);
        nameLbl.setAlignmentX(LEFT_ALIGNMENT);

        JLabel varLbl = new JLabel(item.getVariantName());
        varLbl.setFont(LunenTheme.FONT_SMALL);
        varLbl.setForeground(LunenTheme.TEXT_SECONDARY);
        varLbl.setAlignmentX(LEFT_ALIGNMENT);

        thumb.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
     nameLbl.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

     java.awt.event.MouseAdapter openProductListener = new java.awt.event.MouseAdapter() {
         @Override
         public void mouseEntered(java.awt.event.MouseEvent e) {
             nameLbl.setForeground(LunenTheme.ACCENT);
         }

         @Override
         public void mouseExited(java.awt.event.MouseEvent e) {
             nameLbl.setForeground(LunenTheme.TEXT_PRIMARY);
         }

         @Override
         public void mouseClicked(java.awt.event.MouseEvent e) {
             if (onProductClick != null && item.getProductId() > 0) {
                 onProductClick.accept(item.getProductId());
             }
         }
     };
     thumb.addMouseListener(openProductListener);
     nameLbl.addMouseListener(openProductListener);

        textCol.add(nameLbl);
        textCol.add(Box.createVerticalStrut(3));
        textCol.add(varLbl);

        if (item.getAvailableStock() > 0 && item.getAvailableStock() < 10) {
            JLabel stockWarn = LunenComponents.createLowStockLabel(item.getAvailableStock());
            stockWarn.setAlignmentX(LEFT_ALIGNMENT);
            textCol.add(Box.createVerticalStrut(4));
            textCol.add(stockWarn);
        }

        productCol.add(thumb, BorderLayout.WEST);
        productCol.add(textCol, BorderLayout.CENTER);

        // 2. Adet Stepper (- | 1 | +) — hızlı silme butonu yok
        JPanel qtyWrap = new JPanel(new FlowLayout(FlowLayout.CENTER, 0, 0));
        qtyWrap.setOpaque(false);
        qtyWrap.add(createQuantityStepper(item));

        // 3. Satır Fiyatı
        JLabel priceLbl = new JLabel(LunenTheme.formatPrice(item.getLineTotal()), SwingConstants.RIGHT);
        priceLbl.setFont(LunenTheme.FONT_PRICE);
        priceLbl.setForeground(LunenTheme.PRIMARY);

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridy = 0;
        gbc.anchor = GridBagConstraints.CENTER;

        gbc.gridx = 0;
        gbc.weightx = 0.56;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        row.add(productCol, gbc);

        gbc.gridx = 1;
        gbc.weightx = 0.22;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        row.add(qtyWrap, gbc);

        gbc.gridx = 2;
        gbc.weightx = 0.22;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        row.add(priceLbl, gbc);

        return row;
    }

    private JPanel createQuantityStepper(CartItem item) {
        LunenComponents.RoundedPanel box = new LunenComponents.RoundedPanel(
                new BorderLayout(), 10, LunenTheme.BG_CARD, LunenTheme.BORDER_STRONG
        );
        box.setPreferredSize(new Dimension(102, 34));

        JButton minusBtn = createStepButton("-");
        minusBtn.addActionListener(e -> handleQuantityDelta(item, -1));

        JLabel countLbl = new JLabel(String.valueOf(item.getQuantity()), SwingConstants.CENTER);
        countLbl.setFont(LunenTheme.FONT_BODY_BOLD);
        countLbl.setForeground(LunenTheme.TEXT_PRIMARY);
        countLbl.setBorder(BorderFactory.createMatteBorder(0, 1, 0, 1, LunenTheme.BORDER));

        JButton plusBtn = createStepButton("+");
        plusBtn.addActionListener(e -> handleQuantityDelta(item, +1));

        box.add(minusBtn, BorderLayout.WEST);
        box.add(countLbl, BorderLayout.CENTER);
        box.add(plusBtn, BorderLayout.EAST);
        return box;
    }

    private JButton createStepButton(String symbol) {
        JButton btn = new JButton(symbol);
        btn.setFont(LunenTheme.FONT_BODY_BOLD);
        btn.setForeground(LunenTheme.TEXT_PRIMARY);
        btn.setPreferredSize(new Dimension(32, 32));
        btn.setContentAreaFilled(false);
        btn.setBorderPainted(false);
        btn.setFocusPainted(false);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return btn;
    }

    private void handleQuantityDelta(CartItem item, int delta) {
        int userId = SessionManager.getInstance().getCurrentUser().getId();
        int targetQty = item.getQuantity() + delta;

        if (targetQty <= 0) {
            int choice = JOptionPane.showConfirmDialog(
                    this,
                    "\"" + item.getProductName() + "\" ürününü sepetinizden çıkarmak istiyor musunuz?",
                    "Sepetten Çıkar",
                    JOptionPane.YES_NO_OPTION,
                    JOptionPane.QUESTION_MESSAGE
            );
            if (choice != JOptionPane.YES_OPTION) {
                return;
            }
            cartDAO.removeCartItem(userId, item.getId());
            refreshData();
            return;
        }

        try {
            cartDAO.updateQuantity(userId, item.getId(), targetQty);
            refreshData();
        } catch (IllegalStateException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Stok Sınırı", JOptionPane.WARNING_MESSAGE);
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Adet güncellenemedi.", "Hata", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void updateTotals() {
        double subtotal = 0.0;
        for (CartItem item : currentItems) {
            subtotal += item.getLineTotal();
        }

        double shipping = Order.calculateShippingFee(subtotal);
        double grandTotal = subtotal + shipping;

        subtotalValueLbl.setText(LunenTheme.formatPrice(subtotal));
        if (subtotal > 0 && shipping == 0.0) {
            shippingValueLbl.setText("Ücretsiz");
            shippingValueLbl.setForeground(LunenTheme.SUCCESS);
            shippingHintLbl.setText("1.500 TL üzeri ücretsiz kargo avantajı uygulandı.");
            shippingHintLbl.setForeground(LunenTheme.SUCCESS);
        } else if (subtotal > 0) {
            shippingValueLbl.setText(LunenTheme.formatPrice(shipping));
            shippingValueLbl.setForeground(LunenTheme.TEXT_PRIMARY);
            double remaining = Math.max(0, Order.FREE_SHIPPING_THRESHOLD - subtotal);
            shippingHintLbl.setText("Ücretsiz kargo için " + LunenTheme.formatPrice(remaining) + " daha ekleyin.");
            shippingHintLbl.setForeground(LunenTheme.TEXT_MUTED);
        } else {
            shippingValueLbl.setText(LunenTheme.formatPrice(0.0));
            shippingValueLbl.setForeground(LunenTheme.TEXT_SECONDARY);
            shippingHintLbl.setText("1.500 TL ve üzeri siparişlerde kargo ücretsizdir.");
            shippingHintLbl.setForeground(LunenTheme.TEXT_MUTED);
        }

        String formattedGrand = LunenTheme.formatPrice(grandTotal);
        grandTotalValueLbl.setText(formattedGrand);
        checkoutCapsule.setLeftText(formattedGrand);
        checkoutCapsule.setEnabled(!currentItems.isEmpty());
    }

    private void handleProceedToCheckout() {
        if (currentItems.isEmpty()) {
            return;
        }

        // Toplama PC bütünlük kontrolü: 6 zorunlu bileşenden eksik parçalı paket satın alınamaz
        Map<String, List<CartItem>> bundles = new LinkedHashMap<>();
        for (CartItem item : currentItems) {
            if (item.getBundleName() != null && !item.getBundleName().isBlank()) {
                bundles.computeIfAbsent(item.getBundleName(), k -> new ArrayList<>()).add(item);
            }
        }
        for (Map.Entry<String, List<CartItem>> entry : bundles.entrySet()) {
            Set<String> types = new HashSet<>();
            for (CartItem part : entry.getValue()) {
                if (part.getPcPartType() != null) {
                    types.add(part.getPcPartType());
                }
            }
            if (!types.containsAll(CustomPCBuilder.REQUIRED_PARTS)) {
                int res = JOptionPane.showConfirmDialog(
                        this,
                        "\"" + entry.getKey() + "\" sisteminde eksik bileşenler bulunuyor (" + types.size() + "/6).\n"
                                + "Ödemeye geçmeden önce eksik parçaları tamamlamak için düzenleme ekranına gitmek ister misiniz?",
                        "Eksik Parçalı Toplama PC",
                        JOptionPane.YES_NO_OPTION,
                        JOptionPane.WARNING_MESSAGE
                );
                if (res == JOptionPane.YES_OPTION && onEditBundle != null) {
                    onEditBundle.accept(entry.getKey(), entry.getValue());
                }
                return;
            }
        }

        UserAddress selected = (UserAddress) addressCombo.getSelectedItem();
        if (selected == null) {
            int res = JOptionPane.showConfirmDialog(
                    this,
                    "Ödemeye geçmeden önce bir teslimat adresi eklemelisiniz. Şimdi eklemek ister misiniz?",
                    "Adres Gerekli",
                    JOptionPane.YES_NO_OPTION
            );
            if (res == JOptionPane.YES_OPTION) {
                openNewAddressDialog();
            }
            return;
        }

        if (onProceedToCheckout != null) {
            onProceedToCheckout.accept(selected, orderNoteField.getText().trim());
        }
    }

    private void openNewAddressDialog() {
    if (onRequestNewAddress != null) {
        onRequestNewAddress.run();
    }
}

private void openEditAddressDialog() {
    UserAddress selected = (UserAddress) addressCombo.getSelectedItem();
    if (selected != null && onRequestEditAddress != null) {
        onRequestEditAddress.accept(selected);
    }
}

    private void notifyCartCount() {
        if (onCartCountChanged != null) {
            int count = 0;
            Set<String> seenBundles = new HashSet<>();
            for (CartItem item : currentItems) {
                if (item.getBundleName() != null && !item.getBundleName().isBlank()) {
                    seenBundles.add(item.getBundleName());
                } else {
                    count += item.getQuantity();
                }
            }
            onCartCountChanged.accept(count + seenBundles.size());
        }
    }

    private void addHeaderCell(JPanel parent, String text, int col, double weight, int align) {
        JLabel lbl = new JLabel(text, align);
        lbl.setFont(LunenTheme.FONT_SMALL_BOLD);
        lbl.setForeground(LunenTheme.TEXT_MUTED);
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridx = col;
        gbc.gridy = 0;
        gbc.weightx = weight;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        parent.add(lbl, gbc);
    }

    private JPanel createSummaryRow(String title, JLabel valueLabel) {
        JPanel row = new JPanel(new BorderLayout());
        row.setOpaque(false);
        JLabel left = new JLabel(title);
        left.setFont(LunenTheme.FONT_BODY);
        left.setForeground(LunenTheme.TEXT_SECONDARY);
        row.add(left, BorderLayout.WEST);
        row.add(valueLabel, BorderLayout.EAST);
        return row;
    }

    private JButton createInlineActionBtn(String text) {
        JButton btn = new JButton(text);
        btn.setFont(LunenTheme.FONT_SMALL_BOLD);
        btn.setForeground(LunenTheme.ACCENT);
        btn.setContentAreaFilled(false);
        btn.setBorderPainted(false);
        btn.setFocusPainted(false);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        btn.setBorder(BorderFactory.createEmptyBorder(2, 4, 2, 4));
        return btn;
    }

    private void addRightRow(JPanel panel, java.awt.Component comp, int row, int topGap, int bottomGap) {
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridx = 0;
        gbc.gridy = row;
        gbc.weightx = 1.0;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.anchor = GridBagConstraints.NORTHWEST;
        gbc.insets = new Insets(topGap, 0, bottomGap, 0);
        panel.add(comp, gbc);
    }

    private static String escapeHtml(String s) {
        return s == null ? "" : s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    public LunenFooter getFooter() { return footer; }
    public void setOnBack(Runnable onBack) { this.onBack = onBack; }
    public void setOnProceedToCheckout(BiConsumer<UserAddress, String> onProceedToCheckout) { this.onProceedToCheckout = onProceedToCheckout; }
    public void setOnCartCountChanged(IntConsumer onCartCountChanged) { this.onCartCountChanged = onCartCountChanged; }
    public void setOnRequestNewAddress(Runnable onRequestNewAddress) { this.onRequestNewAddress = onRequestNewAddress; }
    public void setOnRequestEditAddress(Consumer<UserAddress> onRequestEditAddress) { this.onRequestEditAddress = onRequestEditAddress; }
    public void setOnProductClick(IntConsumer onProductClick) { this.onProductClick = onProductClick; }
    public void setOnEditBundle(BiConsumer<String, List<CartItem>> onEditBundle) { this.onEditBundle = onEditBundle; }
}