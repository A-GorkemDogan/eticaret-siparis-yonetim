package com.lunen.ui.customer;

import com.lunen.dao.AddressDAO;
import com.lunen.dao.CartDAO;
import com.lunen.model.CartItem;
import com.lunen.model.Order;
import com.lunen.model.User;
import com.lunen.model.UserAddress;
import com.lunen.security.SessionManager;
import com.lunen.ui.theme.LunenComponents;
import com.lunen.ui.theme.LunenFooter;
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
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.IntConsumer;

/**
 * Çizime uygun, responsive LUNEN Sepet sayfası.
 */
public class CartPanel extends JPanel {

    private final CartDAO cartDAO;
    private final AddressDAO addressDAO;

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

    private Runnable onBack;
    private BiConsumer<UserAddress, String> onProceedToCheckout;
    private IntConsumer onCartCountChanged;
    private Runnable onRequestNewAddress;
    private Consumer<UserAddress> onRequestEditAddress;
    private IntConsumer onProductClick;

    public CartPanel(CartDAO cartDAO, AddressDAO addressDAO) {
        super(new BorderLayout());
        this.cartDAO = cartDAO;
        this.addressDAO = addressDAO;
        setBackground(LunenTheme.BG_PAGE);

        LunenComponents.ResponsivePageContainer page = new LunenComponents.ResponsivePageContainer(1280);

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
            for (int i = 0; i < currentItems.size(); i++) {
                CartItem item = currentItems.get(i);
                JPanel rowPanel = buildCartItemRow(item, i < currentItems.size() - 1);
                GridBagConstraints gbc = new GridBagConstraints();
                gbc.gridx = 0;
                gbc.gridy = i;
                gbc.weightx = 1.0;
                gbc.fill = GridBagConstraints.HORIZONTAL;
                gbc.anchor = GridBagConstraints.NORTH;
                itemsListPanel.add(rowPanel, gbc);
            }
        }

        itemsListPanel.revalidate();
        itemsListPanel.repaint();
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
            int totalQty = 0;
            for (CartItem item : currentItems) {
                totalQty += item.getQuantity();
            }
            onCartCountChanged.accept(totalQty);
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
}