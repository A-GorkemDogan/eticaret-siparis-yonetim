package com.lunen.ui.admin;

import com.lunen.dao.CategoryDAO;
import com.lunen.dao.ProductDAO;
import com.lunen.model.Category;
import com.lunen.model.Product;
import com.lunen.model.ProductOption;
import com.lunen.model.ProductOptionValue;
import com.lunen.model.ProductVariant;
import com.lunen.security.Permission;
import com.lunen.security.SessionManager;
import com.lunen.ui.theme.LunenComponents;
import com.lunen.ui.theme.LunenTheme;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.DefaultComboBoxModel;
import javax.swing.JButton;
import javax.swing.JCheckBox;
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
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Yönetici Ürün, Dinamik Seçenek, Varyant ve Stok Yönetim Paneli.
 */
public class AdminProductPanel extends JPanel {

    private static final String[] PC_PART_TYPES = {
            "", "CPU", "GPU", "MOTHERBOARD", "RAM", "SSD", "CASE_PSU"
    };

    private final ProductDAO productDAO;
    private final CategoryDAO categoryDAO;

    private List<Category> allCategories = new ArrayList<>();
    private List<Product> allProducts = new ArrayList<>();
    private List<Product> displayedProducts = new ArrayList<>();
    private Product selectedProduct;

    private List<ProductOption> currentOptions = new ArrayList<>();
    private List<ProductVariant> currentVariants = new ArrayList<>();
    private ProductVariant selectedVariant;

    private boolean updatingFilterControls = false;

    // Üst araç çubuğu
    private final JLabel countLabel;
    private final JTextField searchField;
    private final JComboBox<CategoryFilterItem> categoryFilterCombo;

    // Sol tablo
    private final DefaultTableModel productTableModel;
    private final JTable productTable;
    private final JButton toggleActiveButton;
    private final JButton deleteProductButton;

    // Sağ sekmeler
    private final JTabbedPane detailTabs;

    // Sekme 1: Ürün Formu
    private final JLabel productFormTitleLabel;
    private final JLabel productImagePreview;
    private final JComboBox<Category> productCategoryCombo;
    private final JTextField brandField;
    private final JTextField productNameField;
    private final JComboBox<String> pcPartTypeCombo;
    private final JTextField productImagePathField;
    private final JTextArea productDescArea;
    private final JCheckBox productActiveCheck;
    private final JPanel initialVariantBox;
    private final JTextField initialPriceField;
    private final JTextField initialStockField;
    private final JButton saveProductButton;

    // Sekme 2: Seçenekler & Varyantlar
    private final JLabel variantTabProductLabel;
    private final JTextField newOptionNameField;
    private final JButton addOptionButton;
    private final JComboBox<ProductOption> existingOptionCombo;
    private final JButton deleteOptionButton;
    private final JTextField newOptionValueField;
    private final JButton addOptionValueButton;
    private final JTextArea optionsSummaryArea;

    private final DefaultTableModel variantTableModel;
    private final JTable variantTable;
    private final JPanel dynamicOptionsPanel;
    private final Map<ProductOption, JComboBox<ProductOptionValue>> dynamicOptionCombos = new LinkedHashMap<>();

    private final JLabel variantFormTitleLabel;
    private final JTextField variantDisplayNameField;
    private final JTextField variantPriceField;
    private final JTextField variantStockField;
    private final JTextField variantImagePathField;
    private final JCheckBox variantActiveCheck;
    private final JButton saveVariantButton;
    private final JButton clearVariantButton;
    private final JButton stockMinusBtn;
    private final JButton stockPlusBtn;
    private final JButton stockCustomDeltaBtn;

    public AdminProductPanel() {
        this.productDAO = new ProductDAO();
        this.categoryDAO = new CategoryDAO();

        setLayout(new BorderLayout(0, 14));
        setBackground(LunenTheme.BG_PAGE);
        setBorder(BorderFactory.createEmptyBorder(20, 24, 20, 24));

        // 1. Üst Başlık ve Filtre Şeridi
        JPanel topBar = new JPanel(new BorderLayout(14, 8));
        topBar.setOpaque(false);

        JPanel titleBox = new JPanel();
        titleBox.setOpaque(false);
        titleBox.setLayout(new BoxLayout(titleBox, BoxLayout.Y_AXIS));

        JLabel pageTitle = new JLabel("Ürün, Seçenek & Varyant Yönetimi");
        pageTitle.setFont(LunenTheme.FONT_H2);
        pageTitle.setForeground(LunenTheme.TEXT_PRIMARY);

        countLabel = new JLabel("Toplam 0 ürün");
        countLabel.setFont(LunenTheme.FONT_SMALL);
        countLabel.setForeground(LunenTheme.TEXT_SECONDARY);

        titleBox.add(pageTitle);
        titleBox.add(Box.createVerticalStrut(2));
        titleBox.add(countLabel);

        JPanel filterBar = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        filterBar.setOpaque(false);

        searchField = LunenComponents.createTextField("Ürün adı veya marka ara...");
        searchField.setPreferredSize(new Dimension(220, 38));
        searchField.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { applyProductFilter(); }
            @Override public void removeUpdate(DocumentEvent e) { applyProductFilter(); }
            @Override public void changedUpdate(DocumentEvent e) { applyProductFilter(); }
        });

        categoryFilterCombo = new JComboBox<>();
        categoryFilterCombo.setFont(LunenTheme.FONT_BODY);
        categoryFilterCombo.setPreferredSize(new Dimension(180, 38));
        categoryFilterCombo.addActionListener(e -> {
            if (!updatingFilterControls) {
                applyProductFilter();
            }
        });

        JButton refreshBtn = LunenComponents.createSecondaryButton("Yenile");
        refreshBtn.addActionListener(e -> refreshData());

        filterBar.add(searchField);
        filterBar.add(categoryFilterCombo);
        filterBar.add(refreshBtn);

        topBar.add(titleBox, BorderLayout.WEST);
        topBar.add(filterBar, BorderLayout.EAST);
        add(topBar, BorderLayout.NORTH);

        // 2. Sol Kart: Ürün Tablosu + Hızlı Aksiyonlar
        JPanel leftCard = LunenComponents.createCardPanel(new BorderLayout(0, 12), 16);

        productTableModel = new DefaultTableModel(
                new Object[]{"ID", "Marka", "Ürün Adı", "Kategori", "Min Fiyat", "Durum"}, 0
        ) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };

        productTable = new JTable(productTableModel);
        LunenComponents.styleTable(productTable);
        productTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        productTable.setAutoCreateRowSorter(true);
        productTable.getColumnModel().getColumn(0).setMaxWidth(55);
        productTable.getColumnModel().getColumn(1).setPreferredWidth(95);
        productTable.getColumnModel().getColumn(2).setPreferredWidth(210);
        productTable.getColumnModel().getColumn(3).setPreferredWidth(120);
        productTable.getColumnModel().getColumn(4).setPreferredWidth(105);
        productTable.getColumnModel().getColumn(5).setPreferredWidth(75);
        productTable.getColumnModel().getColumn(5).setCellRenderer(new ActiveStatusRenderer());

        productTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                onProductTableSelected();
            }
        });

        JScrollPane productScroll = LunenComponents.createCleanScrollPane(productTable);
        productScroll.getViewport().setBackground(LunenTheme.BG_CARD);
        leftCard.add(productScroll, BorderLayout.CENTER);

        JPanel leftActions = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        leftActions.setOpaque(false);

        JButton newProductBtn = LunenComponents.createPrimaryButton("+ Yeni Ürün");
        newProductBtn.addActionListener(e -> openNewProductForm());

        toggleActiveButton = LunenComponents.createSecondaryButton("Aktif / Pasif");
        toggleActiveButton.setEnabled(false);
        toggleActiveButton.addActionListener(e -> handleToggleProductActive());

        deleteProductButton = LunenComponents.createDangerButton("Sil / Pasife Al");
        deleteProductButton.setEnabled(false);
        deleteProductButton.addActionListener(e -> handleDeleteOrDeactivateProduct());

        leftActions.add(newProductBtn);
        leftActions.add(toggleActiveButton);
        leftActions.add(deleteProductButton);
        leftCard.add(leftActions, BorderLayout.SOUTH);

        // 3. Sağ Kart: 2 Sekmeli Detay (1. Ürün Bilgileri | 2. Seçenekler & Varyantlar)
        JPanel rightCard = LunenComponents.createCardPanel(new BorderLayout(), 12);
        rightCard.setMinimumSize(new Dimension(420, 500));

        detailTabs = new JTabbedPane();
        detailTabs.setFont(LunenTheme.FONT_BODY_BOLD);

        // --- SEKME 1: ÜRÜN FORMU ---
        JPanel productFormContent = new JPanel();
        productFormContent.setOpaque(false);
        productFormContent.setLayout(new BoxLayout(productFormContent, BoxLayout.Y_AXIS));
        productFormContent.setBorder(BorderFactory.createEmptyBorder(12, 10, 14, 10));

        productFormTitleLabel = new JLabel("Yeni Ürün Ekle");
        productFormTitleLabel.setFont(LunenTheme.FONT_H3);
        productFormTitleLabel.setForeground(LunenTheme.TEXT_PRIMARY);
        productFormTitleLabel.setAlignmentX(Component.LEFT_ALIGNMENT);

        productImagePreview = LunenComponents.createProductImageBox(null, "Ürün Görseli", 280, 125);
        productImagePreview.setMaximumSize(new Dimension(Integer.MAX_VALUE, 130));
        productImagePreview.setAlignmentX(Component.LEFT_ALIGNMENT);
        productImagePreview.setBorder(BorderFactory.createLineBorder(LunenTheme.BORDER, 1, true));

        productCategoryCombo = new JComboBox<>();
        productCategoryCombo.setFont(LunenTheme.FONT_BODY);
        productCategoryCombo.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));
        productCategoryCombo.setAlignmentX(Component.LEFT_ALIGNMENT);

        brandField = LunenComponents.createTextField("Örn: Wraith, Logitech, LUNEN");
        brandField.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));
        brandField.setAlignmentX(Component.LEFT_ALIGNMENT);

        productNameField = LunenComponents.createTextField("Örn: Wraith W75 Mekanik Klavye");
        productNameField.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));
        productNameField.setAlignmentX(Component.LEFT_ALIGNMENT);

        pcPartTypeCombo = new JComboBox<>(PC_PART_TYPES);
        pcPartTypeCombo.setFont(LunenTheme.FONT_BODY);
        pcPartTypeCombo.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));
        pcPartTypeCombo.setAlignmentX(Component.LEFT_ALIGNMENT);

        productImagePathField = LunenComponents.createTextField("Örn: images/prod_w75.png");
        productImagePathField.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));
        productImagePathField.setAlignmentX(Component.LEFT_ALIGNMENT);
        productImagePathField.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { updateProductImagePreview(); }
            @Override public void removeUpdate(DocumentEvent e) { updateProductImagePreview(); }
            @Override public void changedUpdate(DocumentEvent e) { updateProductImagePreview(); }
        });

        productDescArea = new JTextArea(3, 20);
        productDescArea.setFont(LunenTheme.FONT_BODY);
        productDescArea.setLineWrap(true);
        productDescArea.setWrapStyleWord(true);
        productDescArea.setBorder(BorderFactory.createEmptyBorder(8, 10, 8, 10));

        JScrollPane descScroll = new JScrollPane(productDescArea);
        descScroll.setBorder(BorderFactory.createLineBorder(LunenTheme.BORDER_STRONG, 1, true));
        descScroll.setMaximumSize(new Dimension(Integer.MAX_VALUE, 90));
        descScroll.setPreferredSize(new Dimension(280, 80));
        descScroll.setAlignmentX(Component.LEFT_ALIGNMENT);

        productActiveCheck = new JCheckBox("Ürün satışta (Aktif)");
        productActiveCheck.setSelected(true);
        productActiveCheck.setOpaque(false);
        productActiveCheck.setFont(LunenTheme.FONT_BODY_BOLD);
        productActiveCheck.setAlignmentX(Component.LEFT_ALIGNMENT);

        // Yeni ürün eklerken opsiyonel otomatik 'Standart' varyant kutusu
        initialVariantBox = new JPanel(new GridLayout(2, 2, 8, 4));
        initialVariantBox.setOpaque(true);
        initialVariantBox.setBackground(LunenTheme.BG_SUBTLE);
        initialVariantBox.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(LunenTheme.BORDER, 1, true),
                BorderFactory.createEmptyBorder(8, 10, 8, 10)
        ));
        initialVariantBox.setMaximumSize(new Dimension(Integer.MAX_VALUE, 82));
        initialVariantBox.setAlignmentX(Component.LEFT_ALIGNMENT);

        initialPriceField = LunenComponents.createTextField("Örn: 2499.90");
        initialStockField = LunenComponents.createTextField("Örn: 15");

        initialVariantBox.add(createFieldLabel("Başlangıç Fiyatı (TL) — Standart Varyant"));
        initialVariantBox.add(createFieldLabel("Başlangıç Stoğu"));
        initialVariantBox.add(initialPriceField);
        initialVariantBox.add(initialStockField);

        JPanel productFormBtns = new JPanel(new GridLayout(1, 2, 10, 0));
        productFormBtns.setOpaque(false);
        productFormBtns.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
        productFormBtns.setAlignmentX(Component.LEFT_ALIGNMENT);

        saveProductButton = LunenComponents.createPrimaryButton("Ürünü Kaydet");
        saveProductButton.addActionListener(e -> handleSaveProduct());

        JButton clearProductButton = LunenComponents.createSecondaryButton("Formu Temizle");
        clearProductButton.addActionListener(e -> resetProductForm());

        productFormBtns.add(saveProductButton);
        productFormBtns.add(clearProductButton);

        productFormContent.add(productFormTitleLabel);
        productFormContent.add(Box.createVerticalStrut(10));
        productFormContent.add(productImagePreview);
        productFormContent.add(Box.createVerticalStrut(10));
        productFormContent.add(createFieldLabel("Kategori *"));
        productFormContent.add(Box.createVerticalStrut(4));
        productFormContent.add(productCategoryCombo);
        productFormContent.add(Box.createVerticalStrut(8));
        productFormContent.add(createFieldLabel("Marka"));
        productFormContent.add(Box.createVerticalStrut(4));
        productFormContent.add(brandField);
        productFormContent.add(Box.createVerticalStrut(8));
        productFormContent.add(createFieldLabel("Ürün Adı *"));
        productFormContent.add(Box.createVerticalStrut(4));
        productFormContent.add(productNameField);
        productFormContent.add(Box.createVerticalStrut(8));
        productFormContent.add(createFieldLabel("PC Parça Tipi (Sadece PC Toplama bileşenleri için)"));
        productFormContent.add(Box.createVerticalStrut(4));
        productFormContent.add(pcPartTypeCombo);
        productFormContent.add(Box.createVerticalStrut(8));
        productFormContent.add(createFieldLabel("Görsel Yolu (resources altı)"));
        productFormContent.add(Box.createVerticalStrut(4));
        productFormContent.add(productImagePathField);
        productFormContent.add(Box.createVerticalStrut(8));
        productFormContent.add(createFieldLabel("Açıklama"));
        productFormContent.add(Box.createVerticalStrut(4));
        productFormContent.add(descScroll);
        productFormContent.add(Box.createVerticalStrut(8));
        productFormContent.add(productActiveCheck);
        productFormContent.add(Box.createVerticalStrut(10));
        productFormContent.add(initialVariantBox);
        productFormContent.add(Box.createVerticalStrut(14));
        productFormContent.add(productFormBtns);

        JScrollPane tab1Scroll = LunenComponents.createCleanScrollPane(productFormContent);
        tab1Scroll.getViewport().setBackground(LunenTheme.BG_CARD);
        detailTabs.addTab("1. Ürün Bilgileri", tab1Scroll);

        // --- SEKME 2: DİNAMİK SEÇENEKLER & VARYANTLAR ---
        JPanel variantTabContent = new JPanel();
        variantTabContent.setOpaque(false);
        variantTabContent.setLayout(new BoxLayout(variantTabContent, BoxLayout.Y_AXIS));
        variantTabContent.setBorder(BorderFactory.createEmptyBorder(12, 10, 14, 10));

        variantTabProductLabel = new JLabel("Önce sol listeden bir ürün seçin.");
        variantTabProductLabel.setFont(LunenTheme.FONT_H3);
        variantTabProductLabel.setForeground(LunenTheme.TEXT_PRIMARY);
        variantTabProductLabel.setAlignmentX(Component.LEFT_ALIGNMENT);

        // Adım 2A: Seçenek Grupları ve Değerleri
        JPanel optionsSection = new JPanel();
        optionsSection.setOpaque(true);
        optionsSection.setBackground(LunenTheme.BG_SUBTLE);
        optionsSection.setLayout(new BoxLayout(optionsSection, BoxLayout.Y_AXIS));
        optionsSection.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(LunenTheme.BORDER, 1, true),
                BorderFactory.createEmptyBorder(10, 12, 10, 12)
        ));
        optionsSection.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel stepALabel = new JLabel("Adım A — Seçenek Grupları & Değerleri (Örn: Renk → Siyah, Beyaz)");
        stepALabel.setFont(LunenTheme.FONT_BODY_BOLD);
        stepALabel.setForeground(LunenTheme.TEXT_PRIMARY);
        stepALabel.setAlignmentX(Component.LEFT_ALIGNMENT);

        JPanel addOptionRow = new JPanel(new BorderLayout(6, 0));
        addOptionRow.setOpaque(false);
        addOptionRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
        addOptionRow.setAlignmentX(Component.LEFT_ALIGNMENT);

        newOptionNameField = LunenComponents.createTextField("Yeni grup (Renk, Switch, Boyut...)");
        addOptionButton = LunenComponents.createSecondaryButton("Grup Ekle");
        addOptionButton.addActionListener(e -> handleAddOptionGroup());

        addOptionRow.add(newOptionNameField, BorderLayout.CENTER);
        addOptionRow.add(addOptionButton, BorderLayout.EAST);

        JPanel optionValueRow = new JPanel(new BorderLayout(6, 0));
        optionValueRow.setOpaque(false);
        optionValueRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
        optionValueRow.setAlignmentX(Component.LEFT_ALIGNMENT);

        existingOptionCombo = new JComboBox<>();
        existingOptionCombo.setFont(LunenTheme.FONT_BODY);
        existingOptionCombo.setPreferredSize(new Dimension(130, 36));

        newOptionValueField = LunenComponents.createTextField("Yeni değer (Siyah, Red Switch...)");

        JPanel optionValBtns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 4, 0));
        optionValBtns.setOpaque(false);

        addOptionValueButton = LunenComponents.createSecondaryButton("Değer Ekle");
        addOptionValueButton.addActionListener(e -> handleAddOptionValue());

        deleteOptionButton = LunenComponents.createDangerButton("Grubu Sil");
        deleteOptionButton.addActionListener(e -> handleDeleteOptionGroup());

        optionValBtns.add(addOptionValueButton);
        optionValBtns.add(deleteOptionButton);

        optionValueRow.add(existingOptionCombo, BorderLayout.WEST);
        optionValueRow.add(newOptionValueField, BorderLayout.CENTER);
        optionValueRow.add(optionValBtns, BorderLayout.EAST);

        optionsSummaryArea = new JTextArea(3, 20);
        optionsSummaryArea.setEditable(false);
        optionsSummaryArea.setFont(LunenTheme.FONT_SMALL);
        optionsSummaryArea.setForeground(LunenTheme.TEXT_SECONDARY);
        optionsSummaryArea.setBackground(LunenTheme.BG_CARD);
        optionsSummaryArea.setLineWrap(true);
        optionsSummaryArea.setWrapStyleWord(true);
        optionsSummaryArea.setBorder(BorderFactory.createEmptyBorder(6, 8, 6, 8));

        JScrollPane optSummaryScroll = new JScrollPane(optionsSummaryArea);
        optSummaryScroll.setBorder(BorderFactory.createLineBorder(LunenTheme.BORDER, 1, true));
        optSummaryScroll.setMaximumSize(new Dimension(Integer.MAX_VALUE, 70));
        optSummaryScroll.setAlignmentX(Component.LEFT_ALIGNMENT);

        optionsSection.add(stepALabel);
        optionsSection.add(Box.createVerticalStrut(8));
        optionsSection.add(addOptionRow);
        optionsSection.add(Box.createVerticalStrut(6));
        optionsSection.add(optionValueRow);
        optionsSection.add(Box.createVerticalStrut(6));
        optionsSection.add(optSummaryScroll);

        // Adım 2B: Varyant Tablosu ve Varyant/Stok Formu
        JLabel stepBLabel = new JLabel("Adım B — Ürün Varyantları & Stok Yönetimi");
        stepBLabel.setFont(LunenTheme.FONT_BODY_BOLD);
        stepBLabel.setForeground(LunenTheme.TEXT_PRIMARY);
        stepBLabel.setAlignmentX(Component.LEFT_ALIGNMENT);

        variantTableModel = new DefaultTableModel(
                new Object[]{"ID", "Varyant", "Seçenekler", "Fiyat", "Stok", "Durum"}, 0
        ) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };

        variantTable = new JTable(variantTableModel);
        LunenComponents.styleTable(variantTable);
        variantTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        variantTable.getColumnModel().getColumn(0).setMaxWidth(48);
        variantTable.getColumnModel().getColumn(1).setPreferredWidth(110);
        variantTable.getColumnModel().getColumn(2).setPreferredWidth(140);
        variantTable.getColumnModel().getColumn(3).setPreferredWidth(85);
        variantTable.getColumnModel().getColumn(4).setPreferredWidth(80);
        variantTable.getColumnModel().getColumn(5).setPreferredWidth(60);
        variantTable.getColumnModel().getColumn(4).setCellRenderer(new StockCellRenderer());
        variantTable.getColumnModel().getColumn(5).setCellRenderer(new ActiveStatusRenderer());

        variantTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                onVariantTableSelected();
            }
        });

        JScrollPane variantScroll = LunenComponents.createCleanScrollPane(variantTable);
        variantScroll.getViewport().setBackground(LunenTheme.BG_CARD);
        variantScroll.setPreferredSize(new Dimension(380, 155));
        variantScroll.setMaximumSize(new Dimension(Integer.MAX_VALUE, 165));
        variantScroll.setBorder(BorderFactory.createLineBorder(LunenTheme.BORDER, 1, true));
        variantScroll.setAlignmentX(Component.LEFT_ALIGNMENT);

        // Hızlı stok güncelleme çubuğu
        JPanel quickStockBar = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        quickStockBar.setOpaque(false);
        quickStockBar.setAlignmentX(Component.LEFT_ALIGNMENT);
        quickStockBar.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));

        stockMinusBtn = LunenComponents.createSecondaryButton("Stok -1");
        stockMinusBtn.addActionListener(e -> handleQuickStockChange(-1));

        stockPlusBtn = LunenComponents.createSecondaryButton("Stok +1");
        stockPlusBtn.addActionListener(e -> handleQuickStockChange(1));

        stockCustomDeltaBtn = LunenComponents.createSecondaryButton("Toplu Stok (+/-)");
        stockCustomDeltaBtn.addActionListener(e -> handleCustomStockDelta());

        quickStockBar.add(stockMinusBtn);
        quickStockBar.add(stockPlusBtn);
        quickStockBar.add(stockCustomDeltaBtn);

        // Varyant Ekle / Güncelle Formu
        variantFormTitleLabel = new JLabel("Yeni Varyant Ekle");
        variantFormTitleLabel.setFont(LunenTheme.FONT_BODY_BOLD);
        variantFormTitleLabel.setForeground(LunenTheme.TEXT_PRIMARY);
        variantFormTitleLabel.setAlignmentX(Component.LEFT_ALIGNMENT);

        dynamicOptionsPanel = new JPanel();
        dynamicOptionsPanel.setOpaque(false);
        dynamicOptionsPanel.setLayout(new BoxLayout(dynamicOptionsPanel, BoxLayout.Y_AXIS));
        dynamicOptionsPanel.setAlignmentX(Component.LEFT_ALIGNMENT);

        variantDisplayNameField = LunenComponents.createTextField("Boş bırakılırsa seçeneklerden otomatik oluşur");
        variantDisplayNameField.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
        variantDisplayNameField.setAlignmentX(Component.LEFT_ALIGNMENT);

        JPanel priceStockRow = new JPanel(new GridLayout(2, 2, 8, 4));
        priceStockRow.setOpaque(false);
        priceStockRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 64));
        priceStockRow.setAlignmentX(Component.LEFT_ALIGNMENT);

        variantPriceField = LunenComponents.createTextField("Örn: 2999.90");
        variantStockField = LunenComponents.createTextField("Örn: 20");

        priceStockRow.add(createFieldLabel("Fiyat (TL) *"));
        priceStockRow.add(createFieldLabel("Stok Adedi *"));
        priceStockRow.add(variantPriceField);
        priceStockRow.add(variantStockField);

        variantImagePathField = LunenComponents.createTextField("Varyanta özel görsel yolu (opsiyonel)");
        variantImagePathField.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
        variantImagePathField.setAlignmentX(Component.LEFT_ALIGNMENT);

        variantActiveCheck = new JCheckBox("Varyant satışta (Aktif)");
        variantActiveCheck.setSelected(true);
        variantActiveCheck.setOpaque(false);
        variantActiveCheck.setFont(LunenTheme.FONT_BODY_BOLD);
        variantActiveCheck.setAlignmentX(Component.LEFT_ALIGNMENT);

        JPanel variantFormBtns = new JPanel(new GridLayout(1, 2, 8, 0));
        variantFormBtns.setOpaque(false);
        variantFormBtns.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));
        variantFormBtns.setAlignmentX(Component.LEFT_ALIGNMENT);

        saveVariantButton = LunenComponents.createPrimaryButton("Varyant Ekle");
        saveVariantButton.addActionListener(e -> handleSaveVariant());

        clearVariantButton = LunenComponents.createSecondaryButton("Temizle");
        clearVariantButton.addActionListener(e -> resetVariantForm());

        variantFormBtns.add(saveVariantButton);
        variantFormBtns.add(clearVariantButton);

        variantTabContent.add(variantTabProductLabel);
        variantTabContent.add(Box.createVerticalStrut(10));
        variantTabContent.add(optionsSection);
        variantTabContent.add(Box.createVerticalStrut(12));
        variantTabContent.add(stepBLabel);
        variantTabContent.add(Box.createVerticalStrut(6));
        variantTabContent.add(variantScroll);
        variantTabContent.add(Box.createVerticalStrut(8));
        variantTabContent.add(quickStockBar);
        variantTabContent.add(Box.createVerticalStrut(12));
        variantTabContent.add(variantFormTitleLabel);
        variantTabContent.add(Box.createVerticalStrut(6));
        variantTabContent.add(dynamicOptionsPanel);
        variantTabContent.add(Box.createVerticalStrut(6));
        variantTabContent.add(createFieldLabel("Varyant Görünen Adı"));
        variantTabContent.add(Box.createVerticalStrut(4));
        variantTabContent.add(variantDisplayNameField);
        variantTabContent.add(Box.createVerticalStrut(8));
        variantTabContent.add(priceStockRow);
        variantTabContent.add(Box.createVerticalStrut(8));
        variantTabContent.add(createFieldLabel("Varyant Görsel Yolu"));
        variantTabContent.add(Box.createVerticalStrut(4));
        variantTabContent.add(variantImagePathField);
        variantTabContent.add(Box.createVerticalStrut(6));
        variantTabContent.add(variantActiveCheck);
        variantTabContent.add(Box.createVerticalStrut(10));
        variantTabContent.add(variantFormBtns);

        JScrollPane tab2Scroll = LunenComponents.createCleanScrollPane(variantTabContent);
        tab2Scroll.getViewport().setBackground(LunenTheme.BG_CARD);
        detailTabs.addTab("2. Seçenekler & Varyantlar", tab2Scroll);

        rightCard.add(detailTabs, BorderLayout.CENTER);

        // Responsive SplitPane
        JSplitPane splitPane = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, leftCard, rightCard);
        splitPane.setResizeWeight(0.52);
        splitPane.setDividerSize(10);
        splitPane.setBorder(BorderFactory.createEmptyBorder());
        splitPane.setOpaque(false);
        splitPane.setContinuousLayout(true);

        add(splitPane, BorderLayout.CENTER);

        setVariantSectionEnabled(false);
        applyRoleRestrictions();
        refreshData();
    }

    public void refreshData() {
        Integer keepSelectedProductId = selectedProduct != null ? selectedProduct.getId() : null;
        try {
            loadCategories();
            allProducts = productDAO.getAllProducts(false);
            applyProductFilter();

            if (keepSelectedProductId != null) {
                reselectProductById(keepSelectedProductId);
            } else {
                resetProductForm();
            }
        } catch (RuntimeException ex) {
            showError("Ürün verileri yüklenemedi: " + ex.getMessage());
        }
    }

    private void loadCategories() {
        updatingFilterControls = true;
        try {
            CategoryFilterItem prevFilter = (CategoryFilterItem) categoryFilterCombo.getSelectedItem();
            Integer prevFilterId = prevFilter != null ? prevFilter.categoryId : null;

            allCategories = categoryDAO.getAllCategories();

            DefaultComboBoxModel<CategoryFilterItem> filterModel = new DefaultComboBoxModel<>();
            filterModel.addElement(new CategoryFilterItem(null, "Tüm Kategoriler"));
            CategoryFilterItem toSelect = filterModel.getElementAt(0);

            DefaultComboBoxModel<Category> formModel = new DefaultComboBoxModel<>();
            for (Category cat : allCategories) {
                CategoryFilterItem item = new CategoryFilterItem(cat.getId(), cat.getName());
                filterModel.addElement(item);
                if (prevFilterId != null && prevFilterId.equals(cat.getId())) {
                    toSelect = item;
                }
                formModel.addElement(cat);
            }

            categoryFilterCombo.setModel(filterModel);
            categoryFilterCombo.setSelectedItem(toSelect);
            productCategoryCombo.setModel(formModel);
        } finally {
            updatingFilterControls = false;
        }
    }

    private void applyProductFilter() {
        String query = searchField.getText().trim().toLowerCase(Locale.of("tr", "TR"));
        CategoryFilterItem filterItem = (CategoryFilterItem) categoryFilterCombo.getSelectedItem();
        Integer filterCatId = filterItem != null ? filterItem.categoryId : null;

        displayedProducts = new ArrayList<>();
        productTableModel.setRowCount(0);

        for (Product p : allProducts) {
            String name = p.getName() != null ? p.getName() : "";
            String brand = p.getBrand() != null ? p.getBrand() : "";
            String catName = p.getCategoryName() != null ? p.getCategoryName() : "";

            boolean matchesQuery = query.isEmpty()
                    || name.toLowerCase(Locale.of("tr", "TR")).contains(query)
                    || brand.toLowerCase(Locale.of("tr", "TR")).contains(query)
                    || catName.toLowerCase(Locale.of("tr", "TR")).contains(query);

            boolean matchesCategory = filterCatId == null || p.getCategoryId() == filterCatId;

            if (matchesQuery && matchesCategory) {
                displayedProducts.add(p);
                productTableModel.addRow(new Object[]{
                        p.getId(),
                        brand,
                        name,
                        catName,
                        p.getMinPrice() > 0 ? LunenTheme.formatPrice(p.getMinPrice()) : "-",
                        p.isActive() ? "Aktif" : "Pasif"
                });
            }
        }

        countLabel.setText("Toplam " + displayedProducts.size() + " / " + allProducts.size() + " ürün gösteriliyor");
    }

    private void onProductTableSelected() {
        int viewRow = productTable.getSelectedRow();
        if (viewRow < 0) {
            return;
        }
        int modelRow = productTable.convertRowIndexToModel(viewRow);
        if (modelRow < 0 || modelRow >= displayedProducts.size()) {
            return;
        }

        selectedProduct = displayedProducts.get(modelRow);
        populateProductForm(selectedProduct);
        loadOptionsAndVariantsForSelectedProduct();
    }

    private void populateProductForm(Product p) {
        productFormTitleLabel.setText("Ürün Düzenle (#" + p.getId() + ")");
        selectCategoryInCombo(p.getCategoryId());
        brandField.setText(p.getBrand() != null ? p.getBrand() : "LUNEN");
        productNameField.setText(p.getName() != null ? p.getName() : "");
        pcPartTypeCombo.setSelectedItem(p.getPcPartType() != null ? p.getPcPartType() : "");
        productImagePathField.setText(p.getImagePath() != null ? p.getImagePath() : "");
        productDescArea.setText(p.getDescription() != null ? p.getDescription() : "");
        productActiveCheck.setSelected(p.isActive());

        initialVariantBox.setVisible(false);
        saveProductButton.setText("Değişiklikleri Kaydet");
        boolean canManage = hasManagePermission();
        toggleActiveButton.setEnabled(canManage);
        toggleActiveButton.setText(p.isActive() ? "Pasife Al" : "Aktif Et");
        deleteProductButton.setEnabled(canManage);
        updateProductImagePreview();
    }

    private void handleSaveProduct() {
        if (!hasManagePermission()) {
            showError("Ürün düzenleme yetkiniz bulunmuyor.");
            return;
        }

        Category selectedCat = (Category) productCategoryCombo.getSelectedItem();
        if (selectedCat == null) {
            showWarning("Önce bir kategori seçmelisiniz.");
            return;
        }

        String name = productNameField.getText().trim();
        if (name.isEmpty()) {
            showWarning("Ürün adı boş bırakılamaz.");
            productNameField.requestFocusInWindow();
            return;
        }

        String brand = brandField.getText().trim();
        String partType = (String) pcPartTypeCombo.getSelectedItem();
        String imgPath = productImagePathField.getText().trim();
        String desc = productDescArea.getText().trim();
        boolean active = productActiveCheck.isSelected();

        try {
            if (selectedProduct == null) {
                Double initPrice = parseOptionalDouble(initialPriceField.getText(), "Başlangıç fiyatı");
                Integer initStock = parseOptionalInt(initialStockField.getText(), "Başlangıç stoğu");

                Product newProd = new Product();
                newProd.setCategoryId(selectedCat.getId());
                newProd.setBrand(brand.isEmpty() ? "LUNEN" : brand);
                newProd.setName(name);
                newProd.setPcPartType(partType != null && !partType.isEmpty() ? partType : null);
                newProd.setImagePath(imgPath);
                newProd.setDescription(desc);
                newProd.setActive(active);

                int newProductId = productDAO.addProduct(newProd);

                // Başlangıç fiyatı girildiyse otomatik 'Standart' varyant oluştur
                if (initPrice != null) {
                    ProductVariant standard = new ProductVariant();
                    standard.setProductId(newProductId);
                    standard.setDisplayName("Standart");
                    standard.setPrice(initPrice);
                    standard.setStock(initStock != null ? initStock : 0);
                    standard.setImagePath(imgPath);
                    standard.setActive(true);
                    productDAO.addVariant(standard, List.of());
                }

                showInfo("'" + name + "' ürünü başarıyla eklendi.");
                allProducts = productDAO.getAllProducts(false);
                applyProductFilter();
                reselectProductById(newProductId);
            } else {
                selectedProduct.setCategoryId(selectedCat.getId());
                selectedProduct.setBrand(brand.isEmpty() ? "LUNEN" : brand);
                selectedProduct.setName(name);
                selectedProduct.setPcPartType(partType != null && !partType.isEmpty() ? partType : null);
                selectedProduct.setImagePath(imgPath);
                selectedProduct.setDescription(desc);
                selectedProduct.setActive(active);

                productDAO.updateProduct(selectedProduct);
                showInfo("'" + name + "' ürünü güncellendi.");
                int keepId = selectedProduct.getId();
                allProducts = productDAO.getAllProducts(false);
                applyProductFilter();
                reselectProductById(keepId);
            }
        } catch (IllegalArgumentException | SecurityException ex) {
            showWarning(ex.getMessage());
        } catch (RuntimeException ex) {
            showError("Ürün kaydedilirken hata oluştu: " + ex.getMessage());
        }
    }

    private void handleToggleProductActive() {
        if (!hasManagePermission() || selectedProduct == null) {
            return;
        }
        boolean nextState = !selectedProduct.isActive();
        try {
            productDAO.setProductActive(selectedProduct.getId(), nextState);
            showInfo("Ürün durumu '" + (nextState ? "Aktif" : "Pasif") + "' olarak güncellendi.");
            refreshData();
        } catch (RuntimeException ex) {
            showError("Durum güncellenemedi: " + ex.getMessage());
        }
    }

    private void handleDeleteOrDeactivateProduct() {
        if (!hasManagePermission() || selectedProduct == null) {
            return;
        }

        int confirm = JOptionPane.showConfirmDialog(
                this,
                "'" + selectedProduct.getName() + "' ürününü silmek istediğinize emin misiniz?\n"
                        + "(Geçmiş siparişlerde yer alıyorsa silinmez, otomatik pasife alınır.)",
                "Ürün Silme Onayı",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.WARNING_MESSAGE
        );
        if (confirm != JOptionPane.YES_OPTION) {
            return;
        }

        try {
            boolean deleted = productDAO.deleteOrDeactivateProduct(selectedProduct.getId());
            if (deleted) {
                selectedProduct = null;
                showInfo("Ürün ve bağlı varyantları veritabanından silindi.");
            } else {
                showInfo("Bu ürün geçmiş siparişlerde bulunduğu için silinmedi; satışa kapatılarak pasife alındı.");
            }
            refreshData();
        } catch (RuntimeException ex) {
            showError("İşlem başarısız: " + ex.getMessage());
        }
    }

    // =========================================================================
    // SEÇENEK & VARYANT YÖNETİMİ
    // =========================================================================

    private void loadOptionsAndVariantsForSelectedProduct() {
        if (selectedProduct == null) {
            setVariantSectionEnabled(false);
            variantTabProductLabel.setText("Önce sol listeden bir ürün seçin.");
            variantTableModel.setRowCount(0);
            optionsSummaryArea.setText("");
            dynamicOptionsPanel.removeAll();
            dynamicOptionCombos.clear();
            return;
        }

        variantTabProductLabel.setText("Seçili Ürün: " + selectedProduct.getName() + " (#" + selectedProduct.getId() + ")");
        setVariantSectionEnabled(true);

        try {
            currentOptions = productDAO.getOptionsWithValues(selectedProduct.getId());
            currentVariants = productDAO.getVariantsByProductId(selectedProduct.getId(), false);

            // Seçenek grubu combo ve özet alanı
            DefaultComboBoxModel<ProductOption> optModel = new DefaultComboBoxModel<>();
            StringBuilder summary = new StringBuilder();
            for (ProductOption opt : currentOptions) {
                optModel.addElement(opt);
                String vals = opt.getValues().isEmpty()
                        ? "(Henüz değer yok)"
                        : opt.getValues().stream().map(ProductOptionValue::getValueName).collect(Collectors.joining(", "));
                summary.append("• ").append(opt.getOptionName()).append(": ").append(vals).append("\n");
            }
            existingOptionCombo.setModel(optModel);
            optionsSummaryArea.setText(currentOptions.isEmpty()
                    ? "Bu ürün için tanımlı seçenek grubu yok. Doğrudan 'Standart' varyant ekleyebilirsiniz."
                    : summary.toString().trim());

            // Varyant tablosu
            variantTableModel.setRowCount(0);
            for (ProductVariant v : currentVariants) {
                String optText = v.getOptions().isEmpty()
                        ? "Standart"
                        : v.getOptions().entrySet().stream()
                        .map(e -> e.getKey() + ": " + e.getValue())
                        .collect(Collectors.joining(" | "));
                variantTableModel.addRow(new Object[]{
                        v.getId(),
                        v.getDisplayName(),
                        optText,
                        LunenTheme.formatPrice(v.getPrice()),
                        v.getStock(),
                        v.isActive() ? "Aktif" : "Pasif"
                });
            }

            rebuildDynamicOptionSelectors();
            resetVariantForm();

        } catch (RuntimeException ex) {
            showError("Seçenek ve varyantlar yüklenemedi: " + ex.getMessage());
        }
    }

    private void rebuildDynamicOptionSelectors() {
        dynamicOptionsPanel.removeAll();
        dynamicOptionCombos.clear();

        if (currentOptions.isEmpty()) {
            JLabel noOptLbl = new JLabel("Seçenek grubu yok — varyant otomatik 'Standart' olarak eklenecektir.");
            noOptLbl.setFont(LunenTheme.FONT_SMALL);
            noOptLbl.setForeground(LunenTheme.TEXT_MUTED);
            noOptLbl.setAlignmentX(Component.LEFT_ALIGNMENT);
            dynamicOptionsPanel.add(noOptLbl);
        } else {
            for (ProductOption opt : currentOptions) {
                JPanel row = new JPanel(new BorderLayout(8, 0));
                row.setOpaque(false);
                row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
                row.setAlignmentX(Component.LEFT_ALIGNMENT);

                JLabel lbl = new JLabel(opt.getOptionName() + ":");
                lbl.setFont(LunenTheme.FONT_SMALL_BOLD);
                lbl.setForeground(LunenTheme.TEXT_SECONDARY);
                lbl.setPreferredSize(new Dimension(110, 32));

                JComboBox<ProductOptionValue> valCombo = new JComboBox<>();
                valCombo.setFont(LunenTheme.FONT_BODY);
                for (ProductOptionValue val : opt.getValues()) {
                    valCombo.addItem(val);
                }

                row.add(lbl, BorderLayout.WEST);
                row.add(valCombo, BorderLayout.CENTER);
                dynamicOptionsPanel.add(row);
                dynamicOptionsPanel.add(Box.createVerticalStrut(4));
                dynamicOptionCombos.put(opt, valCombo);
            }
        }

        dynamicOptionsPanel.revalidate();
        dynamicOptionsPanel.repaint();
    }

    private void handleAddOptionGroup() {
        if (!hasManagePermission() || selectedProduct == null) {
            return;
        }
        String optName = newOptionNameField.getText().trim();
        if (optName.isEmpty()) {
            showWarning("Seçenek grubu adı boş olamaz.");
            return;
        }
        try {
            productDAO.addProductOption(selectedProduct.getId(), optName);
            newOptionNameField.setText("");
            loadOptionsAndVariantsForSelectedProduct();
        } catch (IllegalArgumentException | SecurityException ex) {
            showWarning(ex.getMessage());
        } catch (RuntimeException ex) {
            showError("Seçenek grubu eklenemedi: " + ex.getMessage());
        }
    }

    private void handleAddOptionValue() {
        if (!hasManagePermission() || selectedProduct == null) {
            return;
        }
        ProductOption selectedOpt = (ProductOption) existingOptionCombo.getSelectedItem();
        if (selectedOpt == null) {
            showWarning("Önce bir seçenek grubu ekleyin veya seçin.");
            return;
        }
        String valName = newOptionValueField.getText().trim();
        if (valName.isEmpty()) {
            showWarning("Seçenek değeri boş olamaz.");
            return;
        }
        try {
            productDAO.addOptionValue(selectedOpt.getId(), valName);
            newOptionValueField.setText("");
            loadOptionsAndVariantsForSelectedProduct();
        } catch (IllegalArgumentException | SecurityException ex) {
            showWarning(ex.getMessage());
        } catch (RuntimeException ex) {
            showError("Seçenek değeri eklenemedi: " + ex.getMessage());
        }
    }

    private void handleDeleteOptionGroup() {
        if (!hasManagePermission() || selectedProduct == null) {
            return;
        }
        ProductOption selectedOpt = (ProductOption) existingOptionCombo.getSelectedItem();
        if (selectedOpt == null) {
            showWarning("Silinecek bir seçenek grubu seçin.");
            return;
        }
        int confirm = JOptionPane.showConfirmDialog(
                this,
                "'" + selectedOpt.getOptionName() + "' seçenek grubunu ve alt değerlerini silmek istiyor musunuz?",
                "Seçenek Grubu Sil",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.WARNING_MESSAGE
        );
        if (confirm != JOptionPane.YES_OPTION) {
            return;
        }
        try {
            productDAO.deleteProductOption(selectedOpt.getId());
            loadOptionsAndVariantsForSelectedProduct();
        } catch (RuntimeException ex) {
            showError("Seçenek grubu silinemedi: " + ex.getMessage());
        }
    }

    private void onVariantTableSelected() {
        int row = variantTable.getSelectedRow();
        if (row < 0 || row >= currentVariants.size()) {
            return;
        }
        selectedVariant = currentVariants.get(row);
        variantFormTitleLabel.setText("Varyant Düzenle (#" + selectedVariant.getId() + ")");
        variantDisplayNameField.setText(selectedVariant.getDisplayName() != null ? selectedVariant.getDisplayName() : "");
        variantPriceField.setText(String.valueOf(selectedVariant.getPrice()));
        variantStockField.setText(String.valueOf(selectedVariant.getStock()));
        variantImagePathField.setText(selectedVariant.getImagePath() != null ? selectedVariant.getImagePath() : "");
        variantActiveCheck.setSelected(selectedVariant.isActive());
        saveVariantButton.setText("Varyantı Güncelle");

        setDynamicOptionCombosEnabled(false);
        updateQuickStockButtons();
    }

    private void handleSaveVariant() {
        if (!hasManagePermission() || selectedProduct == null) {
            return;
        }

        double price;
        int stock;
        try {
            price = parseRequiredDouble(variantPriceField.getText(), "Fiyat");
            stock = parseRequiredInt(variantStockField.getText(), "Stok");
        } catch (IllegalArgumentException ex) {
            showWarning(ex.getMessage());
            return;
        }

        String displayName = variantDisplayNameField.getText().trim();
        String imgPath = variantImagePathField.getText().trim();
        boolean active = variantActiveCheck.isSelected();

        try {
            if (selectedVariant == null) {
                List<Integer> selectedValueIds = new ArrayList<>();
                List<String> autoLabelParts = new ArrayList<>();

                for (Map.Entry<ProductOption, JComboBox<ProductOptionValue>> entry : dynamicOptionCombos.entrySet()) {
                    ProductOptionValue chosen = (ProductOptionValue) entry.getValue().getSelectedItem();
                    if (chosen == null) {
                        showWarning("'" + entry.getKey().getOptionName() + "' grubu için en az bir değer tanımlayın.");
                        return;
                    }
                    selectedValueIds.add(chosen.getId());
                    autoLabelParts.add(chosen.getValueName());
                }

                if (displayName.isEmpty()) {
                    displayName = autoLabelParts.isEmpty() ? "Standart" : String.join(" / ", autoLabelParts);
                }

                ProductVariant newVariant = new ProductVariant();
                newVariant.setProductId(selectedProduct.getId());
                newVariant.setDisplayName(displayName);
                newVariant.setPrice(price);
                newVariant.setStock(stock);
                newVariant.setImagePath(imgPath);
                newVariant.setActive(active);

                productDAO.addVariant(newVariant, selectedValueIds);
                showInfo("'" + displayName + "' varyantı eklendi.");
            } else {
                selectedVariant.setDisplayName(displayName.isEmpty() ? "Standart" : displayName);
                selectedVariant.setPrice(price);
                selectedVariant.setStock(stock);
                selectedVariant.setImagePath(imgPath);
                selectedVariant.setActive(active);

                productDAO.updateVariant(selectedVariant);
                showInfo("Varyant güncellendi.");
            }

            int keepProductId = selectedProduct.getId();
            allProducts = productDAO.getAllProducts(false);
            applyProductFilter();
            reselectProductById(keepProductId);
        } catch (IllegalArgumentException | SecurityException ex) {
            showWarning(ex.getMessage());
        } catch (RuntimeException ex) {
            showError("Varyant kaydedilirken hata oluştu: " + ex.getMessage());
        }
    }

    private void handleQuickStockChange(int delta) {
        if (!hasManagePermission() || selectedVariant == null) {
            return;
        }
        try {
            productDAO.changeVariantStock(selectedVariant.getId(), delta);
            loadOptionsAndVariantsForSelectedProduct();
        } catch (IllegalStateException | IllegalArgumentException ex) {
            showWarning(ex.getMessage());
        } catch (RuntimeException ex) {
            showError("Stok güncellenemedi: " + ex.getMessage());
        }
    }

    private void handleCustomStockDelta() {
        if (!hasManagePermission() || selectedVariant == null) {
            return;
        }
        String input = JOptionPane.showInputDialog(
                this,
                "Stok değişim miktarını girin (eklemek için +10, azaltmak için -5):",
                "Stok Güncelle (" + selectedVariant.getDisplayName() + ")",
                JOptionPane.PLAIN_MESSAGE
        );
        if (input == null || input.trim().isEmpty()) {
            return;
        }
        try {
            int delta = Integer.parseInt(input.trim());
            handleQuickStockChange(delta);
        } catch (NumberFormatException ex) {
            showWarning("Lütfen geçerli bir tam sayı girin (ör. 10 veya -3).");
        }
    }

    // =========================================================================
    // YARDIMCI METOTLAR
    // =========================================================================

    private void openNewProductForm() {

        resetProductForm();

        detailTabs.setSelectedIndex(0);

        productNameField.requestFocusInWindow();

    }


    private void resetProductForm() {
        selectedProduct = null;
        productTable.clearSelection();
        productFormTitleLabel.setText("Yeni Ürün Ekle");
        brandField.setText("LUNEN");
        productNameField.setText("");
        pcPartTypeCombo.setSelectedIndex(0);
        productImagePathField.setText("");
        productDescArea.setText("");
        productActiveCheck.setSelected(true);
        initialPriceField.setText("");
        initialStockField.setText("10");
        initialVariantBox.setVisible(true);
        saveProductButton.setText("Ürünü Kaydet");
        toggleActiveButton.setEnabled(false);
        toggleActiveButton.setText("Aktif / Pasif");
        deleteProductButton.setEnabled(false);
        updateProductImagePreview();
        loadOptionsAndVariantsForSelectedProduct();
    }

    private void resetVariantForm() {
        selectedVariant = null;
        variantTable.clearSelection();
        variantFormTitleLabel.setText("Yeni Varyant Ekle");
        variantDisplayNameField.setText("");
        variantPriceField.setText("");
        variantStockField.setText("");
        variantImagePathField.setText("");
        variantActiveCheck.setSelected(true);
        saveVariantButton.setText("Varyant Ekle");
        setDynamicOptionCombosEnabled(hasManagePermission() && selectedProduct != null);
        updateQuickStockButtons();
    }

    private void reselectProductById(int productId) {
        for (int i = 0; i < displayedProducts.size(); i++) {
            if (displayedProducts.get(i).getId() == productId) {
                int viewRow = productTable.convertRowIndexToView(i);
                if (viewRow >= 0) {
                    productTable.setRowSelectionInterval(viewRow, viewRow);
                    return;
                }
            }
        }
        resetProductForm();
    }

    private void selectCategoryInCombo(int categoryId) {
        for (int i = 0; i < productCategoryCombo.getItemCount(); i++) {
            Category cat = productCategoryCombo.getItemAt(i);
            if (cat != null && cat.getId() == categoryId) {
                productCategoryCombo.setSelectedIndex(i);
                return;
            }
        }
    }

    private void setVariantSectionEnabled(boolean enabled) {
        boolean canEdit = enabled && hasManagePermission();
        newOptionNameField.setEnabled(canEdit);
        addOptionButton.setEnabled(canEdit);
        existingOptionCombo.setEnabled(enabled);
        newOptionValueField.setEnabled(canEdit);
        addOptionValueButton.setEnabled(canEdit);
        deleteOptionButton.setEnabled(canEdit);
        variantDisplayNameField.setEnabled(canEdit);
        variantPriceField.setEnabled(canEdit);
        variantStockField.setEnabled(canEdit);
        variantImagePathField.setEnabled(canEdit);
        variantActiveCheck.setEnabled(canEdit);
        saveVariantButton.setEnabled(canEdit);
        clearVariantButton.setEnabled(enabled);
        setDynamicOptionCombosEnabled(canEdit);
        updateQuickStockButtons();
    }

    private void setDynamicOptionCombosEnabled(boolean enabled) {
        for (JComboBox<ProductOptionValue> combo : dynamicOptionCombos.values()) {
            combo.setEnabled(enabled);
        }
    }

    private void updateQuickStockButtons() {
        boolean canStockEdit = hasManagePermission() && selectedVariant != null;
        stockMinusBtn.setEnabled(canStockEdit);
        stockPlusBtn.setEnabled(canStockEdit);
        stockCustomDeltaBtn.setEnabled(canStockEdit);
    }

    private void applyRoleRestrictions() {
        boolean canManage = hasManagePermission();
        productCategoryCombo.setEnabled(canManage);
        brandField.setEditable(canManage);
        productNameField.setEditable(canManage);
        pcPartTypeCombo.setEnabled(canManage);
        productImagePathField.setEditable(canManage);
        productDescArea.setEditable(canManage);
        productActiveCheck.setEnabled(canManage);
        initialPriceField.setEditable(canManage);
        initialStockField.setEditable(canManage);
        saveProductButton.setEnabled(canManage);
    }

    private boolean hasManagePermission() {
        return SessionManager.getInstance().hasPermission(Permission.MANAGE_PRODUCTS);
    }

    private void updateProductImagePreview() {
        String path = productImagePathField.getText().trim();
        String fallback = productNameField.getText().trim().isEmpty() ? "Ürün Görseli" : productNameField.getText().trim();
        LunenComponents.setScaledImage(productImagePreview, path, fallback, 280, 125);
    }

    private Double parseOptionalDouble(String raw, String fieldName) {
        if (raw == null || raw.trim().isEmpty()) {
            return null;
        }
        return parseRequiredDouble(raw, fieldName);
    }

    private double parseRequiredDouble(String raw, String fieldName) {
        if (raw == null || raw.trim().isEmpty()) {
            throw new IllegalArgumentException(fieldName + " alanı boş bırakılamaz.");
        }
        try {
            double val = Double.parseDouble(raw.trim().replace(",", "."));
            if (val < 0) {
                throw new IllegalArgumentException(fieldName + " 0'dan küçük olamaz.");
            }
            return val;
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException(fieldName + " geçerli bir sayı olmalıdır.");
        }
    }

    private Integer parseOptionalInt(String raw, String fieldName) {
        if (raw == null || raw.trim().isEmpty()) {
            return null;
        }
        return parseRequiredInt(raw, fieldName);
    }

    private int parseRequiredInt(String raw, String fieldName) {
        if (raw == null || raw.trim().isEmpty()) {
            throw new IllegalArgumentException(fieldName + " alanı boş bırakılamaz.");
        }
        try {
            int val = Integer.parseInt(raw.trim());
            if (val < 0) {
                throw new IllegalArgumentException(fieldName + " 0'dan küçük olamaz.");
            }
            return val;
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException(fieldName + " geçerli bir tam sayı olmalıdır.");
        }
    }

    private JLabel createFieldLabel(String text) {
        JLabel lbl = new JLabel(text);
        lbl.setFont(LunenTheme.FONT_SMALL_BOLD);
        lbl.setForeground(LunenTheme.TEXT_SECONDARY);
        lbl.setAlignmentX(Component.LEFT_ALIGNMENT);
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

    private static final class CategoryFilterItem {
        final Integer categoryId;
        final String label;

        CategoryFilterItem(Integer categoryId, String label) {
            this.categoryId = categoryId;
            this.label = label;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    private static final class ActiveStatusRenderer extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected,
                                                       boolean hasFocus, int row, int column) {
            JLabel lbl = (JLabel) super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
            lbl.setHorizontalAlignment(SwingConstants.CENTER);
            lbl.setFont(LunenTheme.FONT_SMALL_BOLD);
            String text = value != null ? value.toString() : "";
            if (!isSelected) {
                if ("Aktif".equals(text)) {
                    lbl.setForeground(LunenTheme.SUCCESS);
                    lbl.setBackground(LunenTheme.SUCCESS_SOFT);
                } else {
                    lbl.setForeground(LunenTheme.DANGER);
                    lbl.setBackground(LunenTheme.DANGER_SOFT);
                }
            }
            return lbl;
        }
    }

    private static final class StockCellRenderer extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected,
                                                       boolean hasFocus, int row, int column) {
            JLabel lbl = (JLabel) super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
            lbl.setHorizontalAlignment(SwingConstants.CENTER);
            int stock = value instanceof Integer ? (Integer) value : 0;
            if (stock <= 0) {
                lbl.setText("Tükendi (0)");
                lbl.setFont(LunenTheme.FONT_SMALL_BOLD);
                if (!isSelected) {
                    lbl.setForeground(LunenTheme.DANGER);
                    lbl.setBackground(LunenTheme.DANGER_SOFT);
                }
            } else if (stock < 10) {
                lbl.setText("Kritik (" + stock + ")");
                lbl.setFont(LunenTheme.FONT_SMALL_BOLD);
                if (!isSelected) {
                    lbl.setForeground(LunenTheme.DANGER);
                    lbl.setBackground(LunenTheme.WARNING_SOFT);
                }
            } else {
                lbl.setText(String.valueOf(stock));
                lbl.setFont(LunenTheme.FONT_BODY);
                if (!isSelected) {
                    lbl.setForeground(LunenTheme.TEXT_PRIMARY);
                    lbl.setBackground(Color.WHITE);
                }
            }
            return lbl;
        }
    }
}