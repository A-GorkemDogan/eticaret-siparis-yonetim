package com.lunen.ui.customer;

import com.lunen.model.CartItem;
import com.lunen.model.Order;
import com.lunen.model.UserAddress;
import com.lunen.patterns.facade.CheckoutFacade;
import com.lunen.security.ValidationUtil;
import com.lunen.ui.theme.LunenComponents;
import com.lunen.ui.theme.LunenFooter;
import com.lunen.ui.theme.LunenSplitCapsule;
import com.lunen.ui.theme.LunenTheme;
import com.lunen.ui.theme.ResponsiveSplitPanel;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSeparator;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.time.Year;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Çizime uygun 2 adımlı responsive LUNEN Ödeme ekranı:
 * Adım 1: Ödeme Yöntemi Seçimi (Kredi/Banka Kartı | IBAN)
 * Adım 2: Seçilen Yöntem Formu + Sözleşme Onayı + Satın Al
 */
public class CheckoutPanel extends JPanel {

    private static final String VIEW_FORM = "FORM";
    private static final String VIEW_SUCCESS = "SUCCESS";

    private static final String STEP_METHOD = "METHOD";
    private static final String STEP_CARD = "CARD";
    private static final String STEP_IBAN = "IBAN";

    private final LunenComponents.ResponsivePageContainer page;
    private final JScrollPane pageScrollPane;
    private final CardLayout viewCardLayout;
    private final JPanel viewCardHost;

    private final JButton topBackBtn;
    private final CardLayout leftCardLayout;
    private final JPanel leftCardHost;
    private String activeStep = STEP_METHOD;

    // Kart formu bileşenleri
    private JTextField cardHolderField;
    private JTextField cardNumberField;
    private JComboBox<String> cardExpMonthCombo;
    private JComboBox<String> cardExpYearCombo;
    private JTextField cardCvvField;
    private JCheckBox cardAgreementBox;
    private JLabel cardErrorLabel;
    private LunenSplitCapsule cardBuyCapsule;

    // IBAN formu bileşenleri
    private JTextField ibanSenderNameField;
    private JTextField ibanNumberField;
    private JCheckBox ibanAgreementBox;
    private JLabel ibanErrorLabel;
    private LunenSplitCapsule ibanBuyCapsule;

    // Başarı ekranı bileşenleri
    private JLabel successOrderIdValLbl;
    private JLabel successTotalValLbl;
    private JLabel successMethodValLbl;

    // Sağ özet bileşenleri
    private final JLabel selectedAddrTitleLbl;
    private final JLabel selectedAddrBodyLbl;
    private final JPanel summaryItemsPanel;
    private final JLabel summarySubtotalLbl;
    private final JLabel summaryShippingLbl;
    private final JLabel summaryGrandTotalLbl;
    private final LunenFooter footer;

    // Aktif checkout verisi
    private UserAddress selectedAddress;
    private String orderNote;
    private List<CartItem> checkoutItems = new ArrayList<>();
    private double subtotalAmount;
    private double shippingFee;
    private double grandTotalAmount;

    private final CheckoutFacade checkoutFacade;

    private Runnable onBackToCart;
    private Consumer<Order> onOrderCompleted;
    private Runnable onGoToOrders;
    private Runnable onContinueShopping;

    public CheckoutPanel() {
        this(new CheckoutFacade());
    }

    public CheckoutPanel(CheckoutFacade checkoutFacade) {
        super(new BorderLayout());
        this.checkoutFacade = checkoutFacade != null ? checkoutFacade : new CheckoutFacade();
        setBackground(LunenTheme.BG_PAGE);

        page = new LunenComponents.ResponsivePageContainer(1280);

        // 1. Üst Geri Tuşu + Başlık (FORM görünümüne ait)
        JPanel topRow = new JPanel(new BorderLayout(0, 6));
        topRow.setOpaque(false);

        topBackBtn = LunenComponents.createBackButton("Sepete Dön");
        topBackBtn.addActionListener(e -> handleBackNavigation());
        JPanel backWrap = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        backWrap.setOpaque(false);
        backWrap.add(topBackBtn);

        JLabel titleLbl = new JLabel("Ödeme");
        titleLbl.setFont(LunenTheme.FONT_H1);
        titleLbl.setForeground(LunenTheme.TEXT_PRIMARY);

        topRow.add(backWrap, BorderLayout.NORTH);
        topRow.add(titleLbl, BorderLayout.SOUTH);

        // 2. Sol Alan (Adım 1 <-> Adım 2A <-> Adım 2B)
        leftCardLayout = new CardLayout();
        leftCardHost = new JPanel(leftCardLayout);
        leftCardHost.setOpaque(false);
        leftCardHost.add(buildMethodSelectionStep(), STEP_METHOD);
        leftCardHost.add(buildCreditCardStep(), STEP_CARD);
        leftCardHost.add(buildIbanStep(), STEP_IBAN);

        // 3. Sağ Alan: Seçili Adres Kutusu + Sipariş Özeti Kartı
        JPanel rightColumn = new JPanel(new GridBagLayout());
        rightColumn.setOpaque(false);

        JPanel addrCard = LunenComponents.createCardPanel(new BorderLayout(0, 4), 16);
        selectedAddrTitleLbl = new JLabel("Seçili Adres");
        selectedAddrTitleLbl.setFont(LunenTheme.FONT_H3);
        selectedAddrTitleLbl.setForeground(LunenTheme.PRIMARY);
        selectedAddrBodyLbl = new JLabel(" ");
        selectedAddrBodyLbl.setFont(LunenTheme.FONT_SMALL);
        selectedAddrBodyLbl.setForeground(LunenTheme.TEXT_SECONDARY);
        addrCard.add(selectedAddrTitleLbl, BorderLayout.NORTH);
        addrCard.add(selectedAddrBodyLbl, BorderLayout.CENTER);

        JPanel summaryCard = LunenComponents.createCardPanel(new BorderLayout(0, 14), 18);
        JLabel sumHeading = new JLabel("Sipariş Özeti");
        sumHeading.setFont(LunenTheme.FONT_H3);
        sumHeading.setForeground(LunenTheme.TEXT_PRIMARY);

        summaryItemsPanel = new JPanel(new GridBagLayout());
        summaryItemsPanel.setOpaque(false);

        JPanel totalsPanel = new JPanel(new GridBagLayout());
        totalsPanel.setOpaque(false);
        int tr = 0;

        JSeparator sep = new JSeparator();
        sep.setForeground(LunenTheme.BORDER);
        addFullRow(totalsPanel, sep, tr++, 2, 10);

        summarySubtotalLbl = new JLabel("0,00 TL", SwingConstants.RIGHT);
        summarySubtotalLbl.setFont(LunenTheme.FONT_BODY_BOLD);
        addFullRow(totalsPanel, createPairRow("Alt Toplam", summarySubtotalLbl), tr++, 0, 6);

        summaryShippingLbl = new JLabel("0,00 TL", SwingConstants.RIGHT);
        summaryShippingLbl.setFont(LunenTheme.FONT_BODY_BOLD);
        addFullRow(totalsPanel, createPairRow("Kargo", summaryShippingLbl), tr++, 0, 10);

        summaryGrandTotalLbl = new JLabel("0,00 TL", SwingConstants.RIGHT);
        summaryGrandTotalLbl.setFont(LunenTheme.FONT_H2);
        summaryGrandTotalLbl.setForeground(LunenTheme.PRIMARY);
        JLabel totalText = new JLabel("Toplam Fiyat");
        totalText.setFont(LunenTheme.FONT_H3);
        totalText.setForeground(LunenTheme.TEXT_PRIMARY);

        JPanel grandRow = new JPanel(new BorderLayout());
        grandRow.setOpaque(false);
        grandRow.add(totalText, BorderLayout.WEST);
        grandRow.add(summaryGrandTotalLbl, BorderLayout.EAST);
        addFullRow(totalsPanel, grandRow, tr++, 0, 0);

        summaryCard.add(sumHeading, BorderLayout.NORTH);
        summaryCard.add(summaryItemsPanel, BorderLayout.CENTER);
        summaryCard.add(totalsPanel, BorderLayout.SOUTH);

        addFullRow(rightColumn, addrCard, 0, 0, 14);
        addFullRow(rightColumn, summaryCard, 1, 0, 0);

        ResponsiveSplitPanel split = new ResponsiveSplitPanel(leftCardHost, rightColumn, 0.60, 0.40, 860, 22);

        JPanel formView = new JPanel(new BorderLayout(0, 18));
        formView.setOpaque(false);
        formView.add(topRow, BorderLayout.NORTH);
        formView.add(split, BorderLayout.CENTER);

        // 4. Ana Görünüm CardLayout ("FORM" <-> "SUCCESS")
        viewCardLayout = new ActiveViewCardLayout();
        viewCardHost = new JPanel(viewCardLayout);
        viewCardHost.setOpaque(false);
        viewCardHost.add(formView, VIEW_FORM);
        viewCardHost.add(buildSuccessView(), VIEW_SUCCESS);
        viewCardLayout.show(viewCardHost, VIEW_FORM);

        page.addSection(viewCardHost, 28);

        footer = new LunenFooter();
        page.setFooter(footer);

        pageScrollPane = LunenComponents.createCleanScrollPane(page);
        add(pageScrollPane, BorderLayout.CENTER);
    }

    /**
     * Sepetten gelen verilerle ödeme ekranını hazırlar ve 1. adıma sıfırlar.
     */
    public void loadCheckout(UserAddress address, String note, List<CartItem> items) {
        this.selectedAddress = address;
        this.orderNote = note != null ? note.trim() : "";
        this.checkoutItems = items != null ? new ArrayList<>(items) : new ArrayList<>();

        subtotalAmount = 0.0;
        for (CartItem item : checkoutItems) {
            subtotalAmount += item.getLineTotal();
        }
        shippingFee = Order.calculateShippingFee(subtotalAmount);
        grandTotalAmount = subtotalAmount + shippingFee;

        // Adres bilgisini sağ üst kutuya yaz
        if (selectedAddress != null) {
            selectedAddrTitleLbl.setText(selectedAddress.getTitle());
            selectedAddrBodyLbl.setText(
                    "<html>" + escapeHtml(selectedAddress.getRecipientFullName()) + " · "
                            + escapeHtml(selectedAddress.getPhone()) + "<br>"
                            + escapeHtml(selectedAddress.getFormattedAddress()) + "</html>"
            );
            cardHolderField.setText(selectedAddress.getRecipientFullName());
            ibanSenderNameField.setText(selectedAddress.getRecipientFullName());
        }

        // Sağ ürün özetini çiz (toplama PC paketleri tek satırda gruplanır; checkoutItems tam listeyi korur)
        summaryItemsPanel.removeAll();
        List<CartItem> displayRows = new ArrayList<>();
        Map<String, List<CartItem>> bundleMap = new LinkedHashMap<>();
        for (CartItem item : checkoutItems) {
            if (item.getBundleName() != null && !item.getBundleName().isBlank()) {
                bundleMap.computeIfAbsent(item.getBundleName(), k -> new ArrayList<>()).add(item);
            } else {
                displayRows.add(item);
            }
        }
        for (Map.Entry<String, List<CartItem>> entry : bundleMap.entrySet()) {
            double total = 0.0;
            for (CartItem p : entry.getValue()) {
                total += p.getLineTotal();
            }
            CartItem summaryBundle = new CartItem();
            summaryBundle.setProductName(entry.getKey());
            summaryBundle.setVariantName("Özel Toplama PC · " + entry.getValue().size() + " Bileşen");
            summaryBundle.setQuantity(1);
            summaryBundle.setUnitPrice(total);
            summaryBundle.setImagePath("images/pc_nova.png");
            displayRows.add(summaryBundle);
        }
        for (int i = 0; i < displayRows.size(); i++) {
            addFullRow(summaryItemsPanel, buildSummaryItemRow(displayRows.get(i)), i, 0, 10);
        }
        summaryItemsPanel.revalidate();
        summaryItemsPanel.repaint();

        summarySubtotalLbl.setText(LunenTheme.formatPrice(subtotalAmount));
        if (shippingFee == 0.0) {
            summaryShippingLbl.setText("Ücretsiz");
            summaryShippingLbl.setForeground(LunenTheme.SUCCESS);
        } else {
            summaryShippingLbl.setText(LunenTheme.formatPrice(shippingFee));
            summaryShippingLbl.setForeground(LunenTheme.TEXT_PRIMARY);
        }

        String grandText = LunenTheme.formatPrice(grandTotalAmount);
        summaryGrandTotalLbl.setText(grandText);
        cardBuyCapsule.setLeftText(grandText);
        ibanBuyCapsule.setLeftText(grandText);

        // Formları temizle, görünümü FORM kartına ve Adım 1'e sıfırla
        populateExpiryYearOptions();
        cardNumberField.setText("");
        cardExpMonthCombo.setSelectedIndex(0);
        cardExpYearCombo.setSelectedIndex(0);
        cardCvvField.setText("");
        cardAgreementBox.setSelected(false);
        cardBuyCapsule.setEnabled(false);
        cardErrorLabel.setText(" ");

        ibanNumberField.setText("");
        ibanAgreementBox.setSelected(false);
        ibanBuyCapsule.setEnabled(false);
        ibanErrorLabel.setText(" ");

        switchStep(STEP_METHOD);
        viewCardLayout.show(viewCardHost, VIEW_FORM);
        page.revalidate();
        page.repaint();
        SwingUtilities.invokeLater(() -> pageScrollPane.getVerticalScrollBar().setValue(0));
    }

    /**
     * Sipariş başarıyla oluşturulduğunda yeni pencere/popup açmadan aynı panel içinde "SUCCESS" kartına geçer.
     */
    public void showOrderSuccess(int orderId, double totalAmount, String paymentMethodLabel) {
        successOrderIdValLbl.setText("#" + orderId);
        successTotalValLbl.setText(LunenTheme.formatPrice(totalAmount));
        successMethodValLbl.setText(paymentMethodLabel != null && !paymentMethodLabel.isBlank() ? paymentMethodLabel : "-");

        viewCardLayout.show(viewCardHost, VIEW_SUCCESS);
        viewCardHost.revalidate();
        page.revalidate();
        page.repaint();
        SwingUtilities.invokeLater(() -> pageScrollPane.getVerticalScrollBar().setValue(0));
    }

    private JPanel buildMethodSelectionStep() {
        JPanel card = LunenComponents.createCardPanel(new BorderLayout(0, 20), 26);

        JPanel head = new JPanel(new BorderLayout(0, 4));
        head.setOpaque(false);
        JLabel title = new JLabel("Ödeme Yöntemi");
        title.setFont(LunenTheme.FONT_H2);
        title.setForeground(LunenTheme.TEXT_PRIMARY);
        JLabel sub = new JLabel("Devam etmek istediğiniz ödeme yöntemini seçin.");
        sub.setFont(LunenTheme.FONT_BODY);
        sub.setForeground(LunenTheme.TEXT_SECONDARY);
        head.add(title, BorderLayout.NORTH);
        head.add(sub, BorderLayout.SOUTH);

        JPanel choices = new JPanel(new GridLayout(1, 2, 18, 0));
        choices.setOpaque(false);

        choices.add(createPaymentChoiceCard(
                "Kredi / Banka Kartı",
                "Anında onaylanan güvenli kart ödemesi",
                createCardVectorIcon(54, 38),
                () -> switchStep(STEP_CARD)
        ));
        choices.add(createPaymentChoiceCard(
                "IBAN",
                "Havale / EFT ile doğrudan banka transferi",
                createIbanVectorIcon(54, 38),
                () -> switchStep(STEP_IBAN)
        ));

        card.add(head, BorderLayout.NORTH);
        card.add(choices, BorderLayout.CENTER);
        return card;
    }

    private JPanel createPaymentChoiceCard(String title, String subtitle, Icon icon, Runnable onSelect) {
        LunenComponents.RoundedPanel tile = new LunenComponents.RoundedPanel(
                new GridBagLayout(), LunenTheme.RADIUS_LG, LunenTheme.BG_PAGE, LunenTheme.BORDER_STRONG
        );
        tile.setPreferredSize(new Dimension(220, 220));
        tile.setBorder(BorderFactory.createEmptyBorder(24, 18, 24, 18));
        tile.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

        JPanel center = new JPanel();
        center.setOpaque(false);
        center.setLayout(new BoxLayout(center, BoxLayout.Y_AXIS));

        JLabel iconLbl = new JLabel(icon, SwingConstants.CENTER);
        iconLbl.setAlignmentX(CENTER_ALIGNMENT);

        JLabel titleLbl = new JLabel(title, SwingConstants.CENTER);
        titleLbl.setFont(LunenTheme.FONT_H2);
        titleLbl.setForeground(LunenTheme.TEXT_PRIMARY);
        titleLbl.setAlignmentX(CENTER_ALIGNMENT);

        JLabel subLbl = new JLabel("<html><div style='text-align:center; width:170px'>" + subtitle + "</div></html>", SwingConstants.CENTER);
        subLbl.setFont(LunenTheme.FONT_SMALL);
        subLbl.setForeground(LunenTheme.TEXT_SECONDARY);
        subLbl.setAlignmentX(CENTER_ALIGNMENT);

        center.add(iconLbl);
        center.add(Box.createVerticalStrut(16));
        center.add(titleLbl);
        center.add(Box.createVerticalStrut(8));
        center.add(subLbl);

        tile.add(center);

        MouseAdapter listener = new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                tile.setBorderColor(LunenTheme.PRIMARY);
                tile.setFillColor(LunenTheme.BG_CARD);
            }
            @Override
            public void mouseExited(MouseEvent e) {
                tile.setBorderColor(LunenTheme.BORDER_STRONG);
                tile.setFillColor(LunenTheme.BG_PAGE);
            }
            @Override
            public void mouseClicked(MouseEvent e) {
                onSelect.run();
            }
        };
        tile.addMouseListener(listener);
        center.addMouseListener(listener);
        iconLbl.addMouseListener(listener);
        titleLbl.addMouseListener(listener);
        subLbl.addMouseListener(listener);
        return tile;
    }

    private JPanel buildCreditCardStep() {
        JPanel card = LunenComponents.createCardPanel(new GridBagLayout(), 26);
        int r = 0;

        JLabel title = new JLabel("Kart Bilgileri");
        title.setFont(LunenTheme.FONT_H2);
        title.setForeground(LunenTheme.TEXT_PRIMARY);
        addFullRow(card, title, r++, 0, 16);

        addFullRow(card, createLabel("Kart Üzerindeki İsim"), r++, 0, 6);
        cardHolderField = createInputField("Ad Soyad");
        addFullRow(card, cardHolderField, r++, 0, 14);

        addFullRow(card, createLabel("Kart Numarası"), r++, 0, 6);
        cardNumberField = createInputField("0000 0000 0000 0000");
        addFullRow(card, cardNumberField, r++, 0, 14);

        JPanel expCvvRow = new JPanel(new GridLayout(1, 2, 16, 0));
        expCvvRow.setOpaque(false);

        JPanel expCol = new JPanel(new BorderLayout(0, 6));
        expCol.setOpaque(false);
        expCol.add(createLabel("Son Kullanma Tarihi"), BorderLayout.NORTH);

        JPanel expCombosRow = new JPanel(new GridLayout(1, 2, 8, 0));
        expCombosRow.setOpaque(false);

        cardExpMonthCombo = createStyledComboBox(new String[]{
                "Ay", "01", "02", "03", "04", "05", "06", "07", "08", "09", "10", "11", "12"
        });
        cardExpYearCombo = createStyledComboBox(new String[]{"Yıl"});
        populateExpiryYearOptions();

        expCombosRow.add(cardExpMonthCombo);
        expCombosRow.add(cardExpYearCombo);
        expCol.add(expCombosRow, BorderLayout.CENTER);

        JPanel cvvCol = new JPanel(new BorderLayout(0, 6));
        cvvCol.setOpaque(false);
        cvvCol.add(createLabel("CVV"), BorderLayout.NORTH);
        cardCvvField = createInputField("3 hane");
        cvvCol.add(cardCvvField, BorderLayout.CENTER);

        expCvvRow.add(expCol);
        expCvvRow.add(cvvCol);
        addFullRow(card, expCvvRow, r++, 0, 16);

        cardAgreementBox = new JCheckBox("Ön Bilgilendirme Formu ve Mesafeli Satış Sözleşmesini okudum, onaylıyorum.");
        cardAgreementBox.setFont(LunenTheme.FONT_SMALL);
        cardAgreementBox.setForeground(LunenTheme.TEXT_PRIMARY);
        cardAgreementBox.setOpaque(false);
        cardAgreementBox.addActionListener(e -> cardBuyCapsule.setEnabled(cardAgreementBox.isSelected()));
        addFullRow(card, cardAgreementBox, r++, 0, 10);

        cardErrorLabel = new JLabel(" ");
        cardErrorLabel.setFont(LunenTheme.FONT_SMALL_BOLD);
        cardErrorLabel.setForeground(LunenTheme.DANGER);
        cardErrorLabel.setPreferredSize(new Dimension(10, 22));
        addFullRow(card, cardErrorLabel, r++, 0, 12);

        cardBuyCapsule = new LunenSplitCapsule("0,00 TL", "Satın Al", 0.42, 360, 620, 48, 16);
        cardBuyCapsule.setEnabled(false);
        cardBuyCapsule.setOnClick(this::submitCardPayment);
        addFullRow(card, cardBuyCapsule, r++, 0, 0);

        return card;
    }

    private JPanel buildIbanStep() {
        JPanel card = LunenComponents.createCardPanel(new GridBagLayout(), 26);
        int r = 0;

        JLabel title = new JLabel("IBAN ile Havale / EFT");
        title.setFont(LunenTheme.FONT_H2);
        title.setForeground(LunenTheme.TEXT_PRIMARY);
        addFullRow(card, title, r++, 0, 14);

        // LUNEN banka bilgisi kutusu
        LunenComponents.RoundedPanel bankInfo = new LunenComponents.RoundedPanel(
                new BorderLayout(0, 4), 12, LunenTheme.BG_PAGE, LunenTheme.BORDER
        );
        bankInfo.setBorder(BorderFactory.createEmptyBorder(12, 14, 12, 14));
        JLabel bTitle = new JLabel("LUNEN Teknoloji A.Ş. — Alıcı IBAN");
        bTitle.setFont(LunenTheme.FONT_SMALL_BOLD);
        bTitle.setForeground(LunenTheme.TEXT_SECONDARY);
        JLabel bIban = new JLabel("TR33 0006 1005 1978 6457 8413 26");
        bIban.setFont(LunenTheme.FONT_H3);
        bIban.setForeground(LunenTheme.PRIMARY);
        bankInfo.add(bTitle, BorderLayout.NORTH);
        bankInfo.add(bIban, BorderLayout.SOUTH);
        addFullRow(card, bankInfo, r++, 0, 16);

        addFullRow(card, createLabel("Gönderen Ad Soyad"), r++, 0, 6);
        ibanSenderNameField = createInputField("Havale/EFT gönderen ad soyad");
        addFullRow(card, ibanSenderNameField, r++, 0, 14);

        addFullRow(card, createLabel("Gönderen IBAN (TR ile başlayan 26 karakter)"), r++, 0, 6);
        ibanNumberField = createInputField("TR00 0000 0000 0000 0000 0000 00");
        addFullRow(card, ibanNumberField, r++, 0, 16);

        ibanAgreementBox = new JCheckBox("Ön Bilgilendirme Formu ve Mesafeli Satış Sözleşmesini okudum, onaylıyorum.");
        ibanAgreementBox.setFont(LunenTheme.FONT_SMALL);
        ibanAgreementBox.setForeground(LunenTheme.TEXT_PRIMARY);
        ibanAgreementBox.setOpaque(false);
        ibanAgreementBox.addActionListener(e -> ibanBuyCapsule.setEnabled(ibanAgreementBox.isSelected()));
        addFullRow(card, ibanAgreementBox, r++, 0, 10);

        ibanErrorLabel = new JLabel(" ");
        ibanErrorLabel.setFont(LunenTheme.FONT_SMALL_BOLD);
        ibanErrorLabel.setForeground(LunenTheme.DANGER);
        ibanErrorLabel.setPreferredSize(new Dimension(10, 22));
        addFullRow(card, ibanErrorLabel, r++, 0, 12);

        ibanBuyCapsule = new LunenSplitCapsule("0,00 TL", "Satın Al", 0.42, 360, 620, 48, 16);
        ibanBuyCapsule.setEnabled(false);
        ibanBuyCapsule.setOnClick(this::submitIbanPayment);
        addFullRow(card, ibanBuyCapsule, r++, 0, 0);

        return card;
    }

    private void populateExpiryYearOptions() {
        if (cardExpYearCombo == null) {
            return;
        }
        cardExpYearCombo.removeAllItems();
        cardExpYearCombo.addItem("Yıl");
        int baseYear = Year.now().getValue();
        for (int y = baseYear; y <= baseYear + 10; y++) {
            cardExpYearCombo.addItem(String.valueOf(y));
        }
        cardExpYearCombo.setSelectedIndex(0);
    }

    private JComboBox<String> createStyledComboBox(String[] items) {
        JComboBox<String> combo = new JComboBox<>(items);
        combo.setFont(LunenTheme.FONT_BODY);
        combo.setForeground(LunenTheme.TEXT_PRIMARY);
        combo.setBackground(LunenTheme.BG_CARD);
        combo.setPreferredSize(new Dimension(84, 40));
        combo.setMinimumSize(new Dimension(72, 40));
        combo.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return combo;
    }

    private JPanel buildSuccessView() {
        JPanel outerHost = new JPanel(null) {
            @Override
            public Dimension getPreferredSize() {
                Component card = getComponentCount() > 0 ? getComponent(0) : null;
                int cardH = card != null ? card.getPreferredSize().height : 420;
                return new Dimension(560, cardH + 56);
            }

            @Override
            public Dimension getMinimumSize() {
                return getPreferredSize();
            }

            @Override
            public void doLayout() {
                if (getComponentCount() == 0) return;
                Component card = getComponent(0);
                int w = getWidth();
                int h = getHeight();
                int targetW = Math.min(540, Math.max(320, w - 24));
                card.setSize(targetW, Math.max(1, card.getHeight()));
                int targetH = card.getPreferredSize().height;
                int x = Math.max(0, (w - targetW) / 2);
                int y = Math.max(24, (h - targetH) / 2);
                card.setBounds(x, y, targetW, targetH);
            }
        };
        outerHost.setOpaque(false);

        JPanel successCard = LunenComponents.createCardPanel(new GridBagLayout(), 36);
        int r = 0;

        // 1. Graphics2D ile keskin çizilmiş yeşil daire + yumuşak yeşil hale + beyaz tik simgesi
        JLabel checkIconLbl = new JLabel(createSuccessCheckIcon(76), SwingConstants.CENTER);
        addCenteredRow(successCard, checkIconLbl, r++, 0, 18);

        // 2. Başlık
        JLabel heading = new JLabel("Siparişiniz Başarıyla Oluşturuldu!", SwingConstants.CENTER);
        heading.setFont(LunenTheme.FONT_H1);
        heading.setForeground(LunenTheme.TEXT_PRIMARY);
        addCenteredRow(successCard, heading, r++, 0, 10);

        // 3. Açıklama metni
        JLabel desc = new JLabel("Siparişinizin durumunu buradan görüntüleyebilirsiniz.", SwingConstants.CENTER);
        desc.setFont(LunenTheme.FONT_BODY);
        desc.setForeground(LunenTheme.TEXT_SECONDARY);
        addCenteredRow(successCard, desc, r++, 0, 22);

        // 4. Özet Kutusu (#Sipariş No, Toplam Tutar, Ödeme Yöntemi)
        LunenComponents.RoundedPanel summaryBox = new LunenComponents.RoundedPanel(
                new GridBagLayout(), LunenTheme.RADIUS_MD, LunenTheme.BG_PAGE, LunenTheme.BORDER
        );
        summaryBox.setBorder(BorderFactory.createEmptyBorder(14, 18, 14, 18));

        successOrderIdValLbl = new JLabel("#0", SwingConstants.RIGHT);
        successOrderIdValLbl.setFont(LunenTheme.FONT_BODY_BOLD);
        successOrderIdValLbl.setForeground(LunenTheme.PRIMARY);

        successTotalValLbl = new JLabel("0,00 TL", SwingConstants.RIGHT);
        successTotalValLbl.setFont(LunenTheme.FONT_BODY_BOLD);
        successTotalValLbl.setForeground(LunenTheme.ACCENT);

        successMethodValLbl = new JLabel("-", SwingConstants.RIGHT);
        successMethodValLbl.setFont(LunenTheme.FONT_BODY_BOLD);
        successMethodValLbl.setForeground(LunenTheme.TEXT_PRIMARY);

        int sr = 0;
        addFullRow(summaryBox, createPairRow("Sipariş Numarası", successOrderIdValLbl), sr++, 0, 8);
        addFullRow(summaryBox, createPairRow("Toplam Tutar", successTotalValLbl), sr++, 0, 8);
        addFullRow(summaryBox, createPairRow("Ödeme Yöntemi", successMethodValLbl), sr, 0, 0);
        addFullRow(successCard, summaryBox, r++, 0, 24);

        // 5. Aksiyon Butonları
        JButton goToOrdersBtn = LunenComponents.createPrimaryButton("Siparişlerime Git");
        goToOrdersBtn.setPreferredSize(new Dimension(200, 44));
        goToOrdersBtn.addActionListener(e -> {
            if (onGoToOrders != null) onGoToOrders.run();
        });
        addFullRow(successCard, goToOrdersBtn, r++, 0, 10);

        JButton continueShoppingBtn = LunenComponents.createSecondaryButton("Alışverişe Devam Et");
        continueShoppingBtn.setPreferredSize(new Dimension(200, 42));
        continueShoppingBtn.addActionListener(e -> {
            if (onContinueShopping != null) onContinueShopping.run();
        });
        addFullRow(successCard, continueShoppingBtn, r, 0, 0);

        outerHost.add(successCard);
        return outerHost;
    }

    private Icon createSuccessCheckIcon(int size) {
        return new Icon() {
            @Override
            public void paintIcon(Component c, Graphics g, int x, int y) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.translate(x, y);
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);

                // Yumuşak yeşil dış hale
                g2.setColor(LunenTheme.SUCCESS_SOFT);
                g2.fill(new Ellipse2D.Float(0, 0, size, size));

                // İç koyu yeşil daire
                float innerPad = size * 0.14f;
                float innerD = size - (innerPad * 2f);
                g2.setColor(LunenTheme.SUCCESS);
                g2.fill(new Ellipse2D.Float(innerPad, innerPad, innerD, innerD));

                // Beyaz pürüzsüz tik işareti
                g2.setColor(Color.WHITE);
                g2.setStroke(new BasicStroke(3.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                Path2D check = new Path2D.Float();
                check.moveTo(size * 0.33f, size * 0.52f);
                check.lineTo(size * 0.46f, size * 0.65f);
                check.lineTo(size * 0.68f, size * 0.38f);
                g2.draw(check);

                g2.dispose();
            }

            @Override
            public int getIconWidth() {
                return size;
            }

            @Override
            public int getIconHeight() {
                return size;
            }
        };
    }

    private void addCenteredRow(JPanel panel, JComponent comp, int row, int topGap, int bottomGap) {
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridx = 0;
        gbc.gridy = row;
        gbc.weightx = 1.0;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.anchor = GridBagConstraints.CENTER;
        gbc.insets = new Insets(topGap, 0, bottomGap, 0);
        panel.add(comp, gbc);
    }

    private void submitCardPayment() {
        cardErrorLabel.setText(" ");
        try {
            if (cardExpMonthCombo.getSelectedIndex() <= 0 || cardExpYearCombo.getSelectedIndex() <= 0) {
                cardErrorLabel.setText("Lütfen kartın son kullanma ay ve yılını seçin.");
                return;
            }
            String monthStr = String.valueOf(cardExpMonthCombo.getSelectedItem());
            String yearStr = String.valueOf(cardExpYearCombo.getSelectedItem());
            String shortYear = yearStr.length() >= 2 ? yearStr.substring(yearStr.length() - 2) : yearStr;
            String combinedExpiry = monthStr + "/" + shortYear;

            if (!ValidationUtil.isValidCardExpiry(combinedExpiry)) {
                cardErrorLabel.setText("Kartın son kullanma tarihi geçmiş olamaz. Lütfen geçerli bir ay/yıl seçin.");
                return;
            }

            Order createdOrder = checkoutFacade.completeCreditCardCheckout(
                    selectedAddress,
                    orderNote,
                    cardHolderField.getText().trim(),
                    cardNumberField.getText().trim(),
                    combinedExpiry,
                    cardCvvField.getText().trim()
            );
            handleCheckoutCompleted(createdOrder, "Kredi / Banka Kartı");
        } catch (IllegalArgumentException | IllegalStateException | SecurityException ex) {
            cardErrorLabel.setText(ex.getMessage());
        } catch (Exception ex) {
            cardErrorLabel.setText("Ödeme tamamlanırken beklenmeyen bir hata oluştu.");
        }
    }

    private void submitIbanPayment() {
        ibanErrorLabel.setText(" ");
        try {
            Order createdOrder = checkoutFacade.completeIbanCheckout(
                    selectedAddress,
                    orderNote,
                    ibanSenderNameField.getText().trim(),
                    ibanNumberField.getText().trim()
            );
            handleCheckoutCompleted(createdOrder, "Havale / EFT (IBAN)");
        } catch (IllegalArgumentException | IllegalStateException | SecurityException ex) {
            ibanErrorLabel.setText(ex.getMessage());
        } catch (Exception ex) {
            ibanErrorLabel.setText("Havale/EFT bildirimi tamamlanamadı.");
        }
    }

    private void handleCheckoutCompleted(Order createdOrder, String paymentMethodLabel) {
        if (onOrderCompleted != null) {
            onOrderCompleted.accept(createdOrder);
        }
        showOrderSuccess(createdOrder.getId(), createdOrder.getTotalAmount(), paymentMethodLabel);
    }

    private void switchStep(String step) {
        this.activeStep = step;
        leftCardLayout.show(leftCardHost, step);
        topBackBtn.setText(STEP_METHOD.equals(step) ? "Sepete Dön" : "Ödeme Yöntemine Dön");
    }

    private void handleBackNavigation() {
        if (!STEP_METHOD.equals(activeStep)) {
            switchStep(STEP_METHOD);
        } else if (onBackToCart != null) {
            onBackToCart.run();
        }
    }

    /** Sağ sipariş özetindeki ürün satırı: küçük görsel + sağ üstte dairesel adet rozeti + ad + fiyat */
   /** Sağ sipariş özetindeki ürün satırı: küçük görsel + sağ üstte dairesel adet rozeti + ad + fiyat */
    private JPanel buildSummaryItemRow(CartItem item) {
        JPanel row = new JPanel(new BorderLayout(10, 0));
        row.setOpaque(false);

        JPanel thumbWrap = new JPanel(null) {
            @Override
            public boolean isOptimizedDrawingEnabled() {
                return false; // Üst üste binen rozetin görselin altında kalmasını engeller
            }

            @Override
            public Dimension getPreferredSize() {
                return new Dimension(64, 64);
            }

            @Override
            protected void paintChildren(Graphics g) {
                super.paintChildren(g);
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

                int badgeSize = 22;
                int bx = 40;
                int by = 2;

                // Beyaz dış halka + koyu daire
                g2.setColor(LunenTheme.BG_CARD);
                g2.fillOval(bx - 2, by - 2, badgeSize + 4, badgeSize + 4);
                g2.setColor(LunenTheme.PRIMARY);
                g2.fillOval(bx, by, badgeSize, badgeSize);

                // Ortalanmış adet sayısı
                String qtyText = String.valueOf(item.getQuantity());
                g2.setFont(new Font("Segoe UI", Font.BOLD, 11));
                g2.setColor(Color.WHITE);
                java.awt.FontMetrics fm = g2.getFontMetrics();
                int tx = bx + (badgeSize - fm.stringWidth(qtyText)) / 2;
                int ty = by + (badgeSize - fm.getHeight()) / 2 + fm.getAscent();
                g2.drawString(qtyText, tx, ty);

                g2.dispose();
            }
        };
        thumbWrap.setOpaque(false);

        JLabel img = LunenComponents.createProductImageBox(item.getImagePath(), "Görsel", 52, 52);
        img.setFont(new Font("Segoe UI", Font.BOLD, 10));
        img.setBounds(0, 10, 52, 52);
        thumbWrap.add(img);

        JPanel mid = new JPanel();
        mid.setOpaque(false);
        mid.setLayout(new BoxLayout(mid, BoxLayout.Y_AXIS));
        mid.setBorder(BorderFactory.createEmptyBorder(10, 0, 0, 0));

        JLabel name = new JLabel(item.getProductName());
        name.setFont(LunenTheme.FONT_SMALL_BOLD);
        name.setForeground(LunenTheme.TEXT_PRIMARY);
        JLabel var = new JLabel(item.getVariantName());
        var.setFont(LunenTheme.FONT_SMALL);
        var.setForeground(LunenTheme.TEXT_SECONDARY);
        mid.add(name);
        mid.add(var);

        JLabel price = new JLabel(LunenTheme.formatPrice(item.getLineTotal()), SwingConstants.RIGHT);
        price.setFont(LunenTheme.FONT_BODY_BOLD);
        price.setForeground(LunenTheme.TEXT_PRIMARY);

        row.add(thumbWrap, BorderLayout.WEST);
        row.add(mid, BorderLayout.CENTER);
        row.add(price, BorderLayout.EAST);
        return row;
    }

    private Icon createCardVectorIcon(int w, int h) {
        return new Icon() {
            @Override
            public void paintIcon(Component c, Graphics g, int x, int y) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.translate(x, y);
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(LunenTheme.PRIMARY);
                g2.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g2.draw(new RoundRectangle2D.Float(2, 2, w - 4, h - 4, 8, 8));
                g2.drawLine(2, 13, w - 2, 13);
                g2.draw(new RoundRectangle2D.Float(8, 20, 10, 8, 3, 3));
                g2.drawLine(24, 25, w - 9, 25);
                g2.dispose();
            }
            @Override public int getIconWidth() { return w; }
            @Override public int getIconHeight() { return h; }
        };
    }

    private Icon createIbanVectorIcon(int w, int h) {
        return new Icon() {
            @Override
            public void paintIcon(Component c, Graphics g, int x, int y) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.translate(x, y);
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(LunenTheme.PRIMARY);
                g2.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g2.draw(new RoundRectangle2D.Float(2, 4, w - 4, h - 8, 6, 6));
                Path2D flap = new Path2D.Float();
                flap.moveTo(4, 6);
                flap.lineTo(w / 2f, h * 0.56f);
                flap.lineTo(w - 4, 6);
                g2.draw(flap);
                g2.dispose();
            }
            @Override public int getIconWidth() { return w; }
            @Override public int getIconHeight() { return h; }
        };
    }

    private JPanel createPairRow(String leftText, JLabel rightLabel) {
        JPanel p = new JPanel(new BorderLayout());
        p.setOpaque(false);
        JLabel l = new JLabel(leftText);
        l.setFont(LunenTheme.FONT_BODY);
        l.setForeground(LunenTheme.TEXT_SECONDARY);
        p.add(l, BorderLayout.WEST);
        p.add(rightLabel, BorderLayout.EAST);
        return p;
    }

    private JTextField createInputField(String placeholder) {
        JTextField f = LunenComponents.createTextField(placeholder);
        f.setPreferredSize(new Dimension(100, 40));
        f.setMinimumSize(new Dimension(80, 40));
        return f;
    }

    private JLabel createLabel(String text) {
        JLabel lbl = new JLabel(text);
        lbl.setFont(LunenTheme.FONT_SMALL_BOLD);
        lbl.setForeground(LunenTheme.TEXT_PRIMARY);
        return lbl;
    }

    private void addFullRow(JPanel panel, JComponent comp, int row, int topGap, int bottomGap) {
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
    public void setOnBackToCart(Runnable onBackToCart) { this.onBackToCart = onBackToCart; }
    public void setOnOrderCompleted(Consumer<Order> onOrderCompleted) { this.onOrderCompleted = onOrderCompleted; }
    public void setOnGoToOrders(Runnable onGoToOrders) { this.onGoToOrders = onGoToOrders; }
    public void setOnContinueShopping(Runnable onContinueShopping) { this.onContinueShopping = onContinueShopping; }

    /**
     * Yalnızca o an görünür olan kartın yüksekliğini baz alan CardLayout;
     * böylece kısa başarı ekranında uzun ödeme formunun boş yüksekliği kalmaz.
     */
    private static class ActiveViewCardLayout extends CardLayout {
        @Override
        public Dimension preferredLayoutSize(Container parent) {
            Insets in = parent.getInsets();
            for (Component comp : parent.getComponents()) {
                if (comp.isVisible()) {
                    Dimension d = comp.getPreferredSize();
                    return new Dimension(d.width + in.left + in.right, d.height + in.top + in.bottom);
                }
            }
            return super.preferredLayoutSize(parent);
        }

        @Override
        public Dimension minimumLayoutSize(Container parent) {
            return preferredLayoutSize(parent);
        }
    }
}