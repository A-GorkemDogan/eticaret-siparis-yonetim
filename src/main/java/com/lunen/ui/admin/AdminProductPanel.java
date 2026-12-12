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
import javax.swing.DefaultListCellRenderer;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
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
 * Yönetici Ürün, Dinamik Seçenek, Varyant ve Stok Yönetim Paneli (Tek Pencere Kart Düzeni).
 */
public class AdminProductPanel extends JPanel {

    private static final String[] PC_PART_TYPES = {
            "", "CPU", "GPU", "MOTHERBOARD", "RAM", "SSD", "CASE_PSU"
    };
    private static final String SUBTAB_PRODUCT = "PRODUCT";
    private static final String SUBTAB_VARIANTS = "VARIANTS";

    private final ProductDAO productDAO;
    private final CategoryDAO categoryDAO;
    private Runnable onProductDataChanged;

    private List<Category> allCategories = new ArrayList<>();
    private List<Product> allProducts = new ArrayList<>();
    private List<Product> displayedProducts = new ArrayList<>();
    private Product selectedProduct;

    private List<ProductOption> currentOptions = new ArrayList<>();
    private List<ProductVariant> currentVariants = new ArrayList<>();
    private ProductVariant selectedVariant;

    private boolean updatingFilterControls = false;

    // Sol kart başlığı ve filtreler
    private final JLabel countTitleLabel;
    private final JTextField searchField;
    private final JComboBox<CategoryFilterItem> categoryFilterCombo;

    // Sol ürün tablosu
    private final DefaultTableModel productTableModel;
    private final JTable productTable;
    private final JButton toggleActiveButton;
    private final JButton deleteProductButton;

    // Sağ segmentli alt sekmeler + ortak satır içi geri bildirim etiketi
    private final AdminUiSupport.SegmentedSubTabs detailTabs;
    private final JLabel formStatusLabel;

    // Alt Sekme 1: Ürün Formu
    private final JLabel productFormTitleLabel;
    private final LunenImageDropZone productImageDropZone;
    private final JComboBox<Category> productCategoryCombo;
    private final JTextField brandField;
    private final JTextField productNameField;
    private final JComboBox<String> pcPartTypeCombo;
    private final JTextArea productDescArea;
    private final JCheckBox productActiveCheck;
    private final JPanel initialVariantBox;
    private final JTextField initialPriceField;
    private final JTextField initialStockField;
    private final JButton saveProductButton;

    // Alt Sekme 2: Seçenekler & Varyantlar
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
    private final LunenImageDropZone variantImageDropZone;
    private final JCheckBox variantActiveCheck;
    private final JButton saveVariantButton;
    private final JButton clearVariantButton;
    private final JButton stockMinusBtn;
    private final JButton stockPlusBtn;
    private final JTextField stockDeltaField;
    private final JButton stockApplyDeltaBtn;

    public AdminProductPanel() {
        this(new ProductDAO(), new CategoryDAO(), null);
    }

    public AdminProductPanel(ProductDAO productDAO, CategoryDAO categoryDAO, Runnable onProductDataChanged) {
        super(new BorderLayout());
        this.productDAO = productDAO != null ? productDAO : new ProductDAO();
        this.categoryDAO = categoryDAO != null ? categoryDAO : new CategoryDAO();
        this.onProductDataChanged = onProductDataChanged;
        setOpaque(false);

        // =====================================================================
        // SOL KART: ÜRÜN KATALOĞU TABLOSU, ARAMA/FİLTRE VE SATIR AKSİYONLARI
        // =====================================================================
        JPanel leftCard = LunenComponents.createCardPanel(new BorderLayout(0, 12), 22);

        JPanel leftTopBlock = new JPanel(new BorderLayout(0, 10));
        leftTopBlock.setOpaque(false);

        JPanel leftHeader = new JPanel(new BorderLayout(10, 0));
        leftHeader.setOpaque(false);

        countTitleLabel = new JLabel("Ürün & Stok Kataloğu");
        countTitleLabel.setFont(LunenTheme.FONT_H2);
        countTitleLabel.setForeground(LunenTheme.TEXT_PRIMARY);

        JPanel leftHeaderActions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        leftHeaderActions.setOpaque(false);

        JButton refreshBtn = LunenComponents.createSecondaryButton("Yenile");
        refreshBtn.addActionListener(e -> refreshData());

        JButton newProductBtn = LunenComponents.createPrimaryButton("+ Yeni Ürün");
        newProductBtn.addActionListener(e -> openNewProductForm());

        leftHeaderActions.add(refreshBtn);
        leftHeaderActions.add(newProductBtn);

        leftHeader.add(countTitleLabel, BorderLayout.WEST);
        leftHeader.add(leftHeaderActions, BorderLayout.EAST);

        JPanel filterRow = new JPanel(new BorderLayout(8, 0));
        filterRow.setOpaque(false);

        searchField = LunenComponents.createTextField("Ürün adı, marka veya kategori ara...");
        searchField.setPreferredSize(new Dimension(200, 36));
        searchField.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { applyProductFilter(); }
            @Override public void removeUpdate(DocumentEvent e) { applyProductFilter(); }
            @Override public void changedUpdate(DocumentEvent e) { applyProductFilter(); }
        });

        categoryFilterCombo = new JComboBox<>();
        categoryFilterCombo.setFont(LunenTheme.FONT_BODY);
        categoryFilterCombo.setPreferredSize(new Dimension(175, 36));
        categoryFilterCombo.addActionListener(e -> {
            if (!updatingFilterControls) {
                applyProductFilter();
            }
        });

        filterRow.add(searchField, BorderLayout.CENTER);
        filterRow.add(categoryFilterCombo, BorderLayout.EAST);

        leftTopBlock.add(leftHeader, BorderLayout.NORTH);
        leftTopBlock.add(filterRow, BorderLayout.SOUTH);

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
        productTable.getColumnModel().getColumn(0).setMaxWidth(52);
        productTable.getColumnModel().getColumn(0).setCellRenderer(AdminUiSupport.centeredCellRenderer());
        productTable.getColumnModel().getColumn(1).setPreferredWidth(92);
        productTable.getColumnModel().getColumn(2).setPreferredWidth(210);
        productTable.getColumnModel().getColumn(3).setPreferredWidth(118);
        productTable.getColumnModel().getColumn(4).setPreferredWidth(100);
        productTable.getColumnModel().getColumn(5).setPreferredWidth(76);
        productTable.getColumnModel().getColumn(5).setCellRenderer(new ActiveStatusRenderer());

        productTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                onProductTableSelected();
            }
        });

        JScrollPane productScroll = new JScrollPane(productTable);
        productScroll.setColumnHeaderView(productTable.getTableHeader());
        productScroll.setBorder(BorderFactory.createLineBorder(LunenTheme.BORDER));
        productScroll.getViewport().setBackground(LunenTheme.BG_CARD);
        productScroll.setPreferredSize(new Dimension(480, 380));

        JPanel leftFooter = new JPanel(new BorderLayout(10, 0));
        leftFooter.setOpaque(false);

        JLabel selectionHint = new JLabel("Düzenlemek veya varyant yönetmek için satır seçin.");
        selectionHint.setFont(LunenTheme.FONT_SMALL);
        selectionHint.setForeground(LunenTheme.TEXT_MUTED);

        JPanel leftActions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        leftActions.setOpaque(false);

        toggleActiveButton = LunenComponents.createSecondaryButton("Aktif / Pasif");
        toggleActiveButton.setEnabled(false);
        toggleActiveButton.addActionListener(e -> handleToggleProductActive());

        deleteProductButton = LunenComponents.createDangerButton("Sil / Pasife Al");
        deleteProductButton.setEnabled(false);
        deleteProductButton.addActionListener(e -> handleDeleteOrDeactivateProduct());

        leftActions.add(toggleActiveButton);
        leftActions.add(deleteProductButton);

        leftFooter.add(selectionHint, BorderLayout.WEST);
        leftFooter.add(leftActions, BorderLayout.EAST);

        leftCard.add(leftTopBlock, BorderLayout.NORTH);
        leftCard.add(productScroll, BorderLayout.CENTER);
        leftCard.add(leftFooter, BorderLayout.SOUTH);

        // =====================================================================
        // SAĞ KART: 1. ÜRÜN BİLGİLERİ | 2. SEÇENEKLER & VARYANTLAR (TEK PENCERE)
        // =====================================================================
        JPanel rightCard = LunenComponents.createCardPanel(new BorderLayout(0, 8), 22);
        detailTabs = new AdminUiSupport.SegmentedSubTabs();

        // --- ALT SEKME 1: ÜRÜN FORMU ---
        JPanel productFormContent = new JPanel();
        productFormContent.setOpaque(false);
        productFormContent.setLayout(new BoxLayout(productFormContent, BoxLayout.Y_AXIS));
        productFormContent.setBorder(BorderFactory.createEmptyBorder(4, 2, 8, 4));

        productFormTitleLabel = new JLabel("Yeni Ürün Ekle");
        productFormTitleLabel.setFont(LunenTheme.FONT_H3);
        productFormTitleLabel.setForeground(LunenTheme.TEXT_PRIMARY);
        productFormTitleLabel.setAlignmentX(Component.LEFT_ALIGNMENT);

        productImageDropZone = new LunenImageDropZone("product", "Ürün görselini sürükleyin veya seçin", 108);

        productCategoryCombo = new JComboBox<>();
        productCategoryCombo.setFont(LunenTheme.FONT_BODY);
        productCategoryCombo.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
        productCategoryCombo.setAlignmentX(Component.LEFT_ALIGNMENT);

        brandField = LunenComponents.createTextField("Örn: Wraith, Logitech, LUNEN");
        brandField.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
        brandField.setAlignmentX(Component.LEFT_ALIGNMENT);

        productNameField = LunenComponents.createTextField("Örn: Wraith W75 Mekanik Klavye");
        productNameField.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
        productNameField.setAlignmentX(Component.LEFT_ALIGNMENT);

        pcPartTypeCombo = new JComboBox<>(PC_PART_TYPES);
        pcPartTypeCombo.setFont(LunenTheme.FONT_BODY);
        pcPartTypeCombo.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
        pcPartTypeCombo.setAlignmentX(Component.LEFT_ALIGNMENT);
        pcPartTypeCombo.setRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                                                          boolean isSelected, boolean cellHasFocus) {
                super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);
                String code = value != null ? value.toString() : "";
                setText(switch (code) {
                    case "CPU" -> "CPU — İşlemci";
                    case "GPU" -> "GPU — Ekran Kartı";
                    case "MOTHERBOARD" -> "MOTHERBOARD — Anakart";
                    case "RAM" -> "RAM — Bellek";
                    case "SSD" -> "SSD — Depolama";
                    case "CASE_PSU" -> "CASE_PSU — Kasa & Güç Kaynağı";
                    default -> "Standart Mağaza Ürünü (PC Parçası Değil)";
                });
                return this;
            }
        });

        productDescArea = new JTextArea(3, 20);
        productDescArea.setFont(LunenTheme.FONT_BODY);
        productDescArea.setLineWrap(true);
        productDescArea.setWrapStyleWord(true);
        productDescArea.setBorder(BorderFactory.createEmptyBorder(8, 10, 8, 10));

        JScrollPane descScroll = new JScrollPane(productDescArea);
        descScroll.setBorder(BorderFactory.createLineBorder(LunenTheme.BORDER_STRONG, 1, true));
        descScroll.setMaximumSize(new Dimension(Integer.MAX_VALUE, 86));
        descScroll.setPreferredSize(new Dimension(280, 78));
        descScroll.setAlignmentX(Component.LEFT_ALIGNMENT);

        productActiveCheck = new JCheckBox("Ürün vitrinde satışta (Aktif)");
        productActiveCheck.setSelected(true);
        productActiveCheck.setOpaque(false);
        productActiveCheck.setFont(LunenTheme.FONT_BODY_BOLD);
        productActiveCheck.setForeground(LunenTheme.TEXT_PRIMARY);
        productActiveCheck.setAlignmentX(Component.LEFT_ALIGNMENT);

        initialVariantBox = new JPanel(new GridLayout(2, 2, 8, 4));
        initialVariantBox.setOpaque(true);
        initialVariantBox.setBackground(LunenTheme.BG_SUBTLE);
        initialVariantBox.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(LunenTheme.BORDER, 1, true),
                BorderFactory.createEmptyBorder(8, 10, 8, 10)
        ));
        initialVariantBox.setMaximumSize(new Dimension(Integer.MAX_VALUE, 80));
        initialVariantBox.setAlignmentX(Component.LEFT_ALIGNMENT);

        initialPriceField = LunenComponents.createTextField("Örn: 2499.90");
        initialStockField = LunenComponents.createTextField("Örn: 15");

        initialVariantBox.add(createFieldLabel("Başlangıç Fiyatı (TL) — Standart"));
        initialVariantBox.add(createFieldLabel("Başlangıç Stoğu"));
        initialVariantBox.add(initialPriceField);
        initialVariantBox.add(initialStockField);

        JPanel productFormBtns = new JPanel(new GridLayout(1, 2, 10, 0));
        productFormBtns.setOpaque(false);
        productFormBtns.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
        productFormBtns.setAlignmentX(Component.LEFT_ALIGNMENT);

        JButton clearProductButton = LunenComponents.createSecondaryButton("Formu Temizle");
        clearProductButton.addActionListener(e -> resetProductForm());

        saveProductButton = LunenComponents.createPrimaryButton("Ürünü Kaydet");
        saveProductButton.addActionListener(e -> handleSaveProduct());

        productFormBtns.add(clearProductButton);
        productFormBtns.add(saveProductButton);

        productFormContent.add(productFormTitleLabel);
        productFormContent.add(Box.createVerticalStrut(10));
        productFormContent.add(createFieldLabel("Ürün Görseli (opsiyonel)"));
        productFormContent.add(Box.createVerticalStrut(4));
        productFormContent.add(productImageDropZone);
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
        productFormContent.add(createFieldLabel("PC Parça Tipi (Kendi PC'ni Topla için)"));
        productFormContent.add(Box.createVerticalStrut(4));
        productFormContent.add(pcPartTypeCombo);
        productFormContent.add(Box.createVerticalStrut(8));
        productFormContent.add(createFieldLabel("Açıklama"));
        productFormContent.add(Box.createVerticalStrut(4));
        productFormContent.add(descScroll);
        productFormContent.add(Box.createVerticalStrut(8));
        productFormContent.add(productActiveCheck);
        productFormContent.add(Box.createVerticalStrut(10));
        productFormContent.add(initialVariantBox);
        productFormContent.add(Box.createVerticalStrut(12));
        productFormContent.add(productFormBtns);

        JScrollPane tab1Scroll = LunenComponents.createCleanScrollPane(productFormContent);
        tab1Scroll.getViewport().setBackground(LunenTheme.BG_CARD);
        detailTabs.addSubTab(SUBTAB_PRODUCT, "1. Ürün Bilgileri", tab1Scroll);

        // --- ALT SEKME 2: DİNAMİK SEÇENEKLER & VARYANTLAR ---
        JPanel variantTabContent = new JPanel();
        variantTabContent.setOpaque(false);
        variantTabContent.setLayout(new BoxLayout(variantTabContent, BoxLayout.Y_AXIS));
        variantTabContent.setBorder(BorderFactory.createEmptyBorder(4, 2, 8, 4));

        variantTabProductLabel = new JLabel("Önce sol listeden bir ürün seçin.");
        variantTabProductLabel.setFont(LunenTheme.FONT_H3);
        variantTabProductLabel.setForeground(LunenTheme.TEXT_PRIMARY);
        variantTabProductLabel.setAlignmentX(Component.LEFT_ALIGNMENT);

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
        newOptionNameField.addActionListener(e -> handleAddOptionGroup());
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
        existingOptionCombo.setPreferredSize(new Dimension(125, 36));

        newOptionValueField = LunenComponents.createTextField("Yeni değer (Siyah, Red Switch...)");
        newOptionValueField.addActionListener(e -> handleAddOptionValue());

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
        optSummaryScroll.setMaximumSize(new Dimension(Integer.MAX_VALUE, 68));
        optSummaryScroll.setAlignmentX(Component.LEFT_ALIGNMENT);

        optionsSection.add(stepALabel);
        optionsSection.add(Box.createVerticalStrut(8));
        optionsSection.add(addOptionRow);
        optionsSection.add(Box.createVerticalStrut(6));
        optionsSection.add(optionValueRow);
        optionsSection.add(Box.createVerticalStrut(6));
        optionsSection.add(optSummaryScroll);

        JLabel stepBLabel = new JLabel("Adım B — Ürün Varyantları & Satır İçi Stok Yönetimi");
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
        variantTable.getColumnModel().getColumn(0).setCellRenderer(AdminUiSupport.centeredCellRenderer());
        variantTable.getColumnModel().getColumn(1).setPreferredWidth(105);
        variantTable.getColumnModel().getColumn(2).setPreferredWidth(135);
        variantTable.getColumnModel().getColumn(3).setPreferredWidth(85);
        variantTable.getColumnModel().getColumn(4).setPreferredWidth(84);
        variantTable.getColumnModel().getColumn(5).setPreferredWidth(68);
        variantTable.getColumnModel().getColumn(4).setCellRenderer(new StockCellRenderer());
        variantTable.getColumnModel().getColumn(5).setCellRenderer(new ActiveStatusRenderer());

        variantTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                onVariantTableSelected();
            }
        });

        JScrollPane variantScroll = new JScrollPane(variantTable);
        variantScroll.setColumnHeaderView(variantTable.getTableHeader());
        variantScroll.getViewport().setBackground(LunenTheme.BG_CARD);
        variantScroll.setPreferredSize(new Dimension(380, 150));
        variantScroll.setMaximumSize(new Dimension(Integer.MAX_VALUE, 162));
        variantScroll.setBorder(BorderFactory.createLineBorder(LunenTheme.BORDER, 1, true));
        variantScroll.setAlignmentX(Component.LEFT_ALIGNMENT);

        // Tek pencere satır içi hızlı stok güncelleme çubuğu (JDialog / showInputDialog açmaz!)
        JPanel quickStockBar = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 4));
        quickStockBar.setOpaque(true);
        quickStockBar.setBackground(LunenTheme.BG_SUBTLE);
        quickStockBar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(LunenTheme.BORDER, 1, true),
                BorderFactory.createEmptyBorder(4, 6, 4, 6)
        ));
        quickStockBar.setAlignmentX(Component.LEFT_ALIGNMENT);
        quickStockBar.setMaximumSize(new Dimension(Integer.MAX_VALUE, 46));

        stockMinusBtn = LunenComponents.createSecondaryButton("Stok -1");
        stockMinusBtn.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(LunenTheme.BORDER_STRONG, 1, true),
                BorderFactory.createEmptyBorder(6, 10, 6, 10)
        ));
        stockMinusBtn.addActionListener(e -> handleQuickStockChange(-1));

        stockPlusBtn = LunenComponents.createSecondaryButton("Stok +1");
        stockPlusBtn.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(LunenTheme.BORDER_STRONG, 1, true),
                BorderFactory.createEmptyBorder(6, 10, 6, 10)
        ));
        stockPlusBtn.addActionListener(e -> handleQuickStockChange(1));

        stockDeltaField = LunenComponents.createTextField("Örn: +10 / -5");
        stockDeltaField.setPreferredSize(new Dimension(112, 32));
        stockDeltaField.addActionListener(e -> handleInlineStockDelta());

        stockApplyDeltaBtn = LunenComponents.createPrimaryButton("Stok Uygula");
        stockApplyDeltaBtn.setBorder(BorderFactory.createEmptyBorder(7, 12, 7, 12));
        stockApplyDeltaBtn.addActionListener(e -> handleInlineStockDelta());

        quickStockBar.add(stockMinusBtn);
        quickStockBar.add(stockPlusBtn);
        quickStockBar.add(stockDeltaField);
        quickStockBar.add(stockApplyDeltaBtn);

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

        variantImageDropZone = new LunenImageDropZone("variant", "Varyant görseli (opsiyonel)", 76);

        variantActiveCheck = new JCheckBox("Varyant satışta (Aktif)");
        variantActiveCheck.setSelected(true);
        variantActiveCheck.setOpaque(false);
        variantActiveCheck.setFont(LunenTheme.FONT_BODY_BOLD);
        variantActiveCheck.setForeground(LunenTheme.TEXT_PRIMARY);
        variantActiveCheck.setAlignmentX(Component.LEFT_ALIGNMENT);

        JPanel variantFormBtns = new JPanel(new GridLayout(1, 2, 8, 0));
        variantFormBtns.setOpaque(false);
        variantFormBtns.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));
        variantFormBtns.setAlignmentX(Component.LEFT_ALIGNMENT);

        clearVariantButton = LunenComponents.createSecondaryButton("Temizle");
        clearVariantButton.addActionListener(e -> resetVariantForm());

        saveVariantButton = LunenComponents.createPrimaryButton("Varyant Ekle");
        saveVariantButton.addActionListener(e -> handleSaveVariant());

        variantFormBtns.add(clearVariantButton);
        variantFormBtns.add(saveVariantButton);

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
        variantTabContent.add(createFieldLabel("Varyant Görseli (opsiyonel)"));
        variantTabContent.add(Box.createVerticalStrut(4));
        variantTabContent.add(variantImageDropZone);
        variantTabContent.add(Box.createVerticalStrut(6));
        variantTabContent.add(variantActiveCheck);
        variantTabContent.add(Box.createVerticalStrut(10));
        variantTabContent.add(variantFormBtns);

        JScrollPane tab2Scroll = LunenComponents.createCleanScrollPane(variantTabContent);
        tab2Scroll.getViewport().setBackground(LunenTheme.BG_CARD);
        detailTabs.addSubTab(SUBTAB_VARIANTS, "2. Seçenekler & Varyantlar", tab2Scroll);

        formStatusLabel = new JLabel(" ");
        formStatusLabel.setFont(LunenTheme.FONT_SMALL_BOLD);
        formStatusLabel.setForeground(LunenTheme.SUCCESS);

        rightCard.add(detailTabs, BorderLayout.CENTER);
        rightCard.add(formStatusLabel, BorderLayout.SOUTH);

        AdminUiSupport.AdminWorkspaceSplit split = new AdminUiSupport.AdminWorkspaceSplit(
                leftCard, rightCard, 0.53, 0.47, 920, 20, 560
        );
        add(split, BorderLayout.CENTER);

        setVariantSectionEnabled(false);
        applyRoleRestrictions();
    }

    public void refreshData() {
        applyRoleRestrictions();
        showFormStatus(" ", false);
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
            showFormStatus("Ürün verileri yüklenemedi: " + ex.getMessage(), true);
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

        if (displayedProducts.size() == allProducts.size()) {
            countTitleLabel.setText("Ürün & Stok Kataloğu (" + allProducts.size() + ")");
        } else {
            countTitleLabel.setText("Ürün & Stok Kataloğu (" + displayedProducts.size() + " / " + allProducts.size() + ")");
        }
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
        productImageDropZone.setImagePath(p.getImagePath());
        productDescArea.setText(p.getDescription() != null ? p.getDescription() : "");
        productActiveCheck.setSelected(p.isActive());

        initialVariantBox.setVisible(false);
        saveProductButton.setText("Değişiklikleri Kaydet");
        boolean canManage = hasManagePermission();
        toggleActiveButton.setEnabled(canManage);
        toggleActiveButton.setText(p.isActive() ? "Pasife Al" : "Aktifleştir");
        deleteProductButton.setEnabled(canManage);
    }

    private void handleSaveProduct() {
        if (!hasManagePermission()) {
            showFormStatus("Ürün düzenleme yetkiniz bulunmuyor.", true);
            return;
        }

        Category selectedCat = (Category) productCategoryCombo.getSelectedItem();
        if (selectedCat == null) {
            showFormStatus("Önce bir kategori seçmelisiniz.", true);
            return;
        }

        String name = productNameField.getText().trim();
        if (name.isEmpty()) {
            showFormStatus("Ürün adı boş bırakılamaz.", true);
            productNameField.requestFocusInWindow();
            return;
        }

        String brand = brandField.getText().trim();
        String partType = (String) pcPartTypeCombo.getSelectedItem();
        String imgPath = productImageDropZone.getImagePath();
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

                allProducts = productDAO.getAllProducts(false);
                applyProductFilter();
                reselectProductById(newProductId);
                showFormStatus("'" + name + "' ürünü eklendi ve mağaza vitrinine yansıtıldı.", false);
            } else {
                selectedProduct.setCategoryId(selectedCat.getId());
                selectedProduct.setBrand(brand.isEmpty() ? "LUNEN" : brand);
                selectedProduct.setName(name);
                selectedProduct.setPcPartType(partType != null && !partType.isEmpty() ? partType : null);
                selectedProduct.setImagePath(imgPath);
                selectedProduct.setDescription(desc);
                selectedProduct.setActive(active);

                productDAO.updateProduct(selectedProduct);
                int keepId = selectedProduct.getId();
                allProducts = productDAO.getAllProducts(false);
                applyProductFilter();
                reselectProductById(keepId);
                showFormStatus("'" + name + "' ürünü güncellendi ve mağaza vitrinine yansıtıldı.", false);
            }
            notifyProductDataChanged();
        } catch (IllegalArgumentException | SecurityException ex) {
            showFormStatus(ex.getMessage(), true);
        } catch (RuntimeException ex) {
            showFormStatus("Ürün kaydedilemedi: " + ex.getMessage(), true);
        }
    }

    private void handleToggleProductActive() {
        if (!hasManagePermission() || selectedProduct == null) {
            return;
        }
        boolean nextState = !selectedProduct.isActive();
        try {
            productDAO.setProductActive(selectedProduct.getId(), nextState);
            refreshData();
            showFormStatus("Ürün durumu '" + (nextState ? "Aktif" : "Pasif") + "' olarak güncellendi.", false);
            notifyProductDataChanged();
        } catch (RuntimeException ex) {
            showFormStatus("Durum güncellenemedi: " + ex.getMessage(), true);
        }
    }

    private void handleDeleteOrDeactivateProduct() {
        if (!hasManagePermission() || selectedProduct == null) {
            return;
        }

        int confirm = JOptionPane.showConfirmDialog(
                this,
                "\"" + selectedProduct.getName() + "\" ürününü silmek istediğinize emin misiniz?\n"
                        + "(Geçmiş siparişlerde yer alıyorsa silinmez, otomatik pasife alınır.)",
                "Ürün Sil / Pasife Al",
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
            }
            refreshData();
            showFormStatus(deleted
                    ? "Ürün ve bağlı varyantları silindi."
                    : "Ürün geçmiş siparişlerde bulunduğu için silinmedi; pasife alındı.", false);
            notifyProductDataChanged();
        } catch (RuntimeException ex) {
            showFormStatus("İşlem başarısız: " + ex.getMessage(), true);
        }
    }

    // =========================================================================
    // SEÇENEK & VARYANT YÖNETİMİ
    // =========================================================================

    private void loadOptionsAndVariantsForSelectedProduct() {
        if (selectedProduct == null) {
            setVariantSectionEnabled(false);
            variantTabProductLabel.setText("Önce sol listeden bir ürün seçin.");
            detailTabs.setSubTabTitle(SUBTAB_VARIANTS, "2. Seçenekler & Varyantlar");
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

            detailTabs.setSubTabTitle(SUBTAB_VARIANTS,
                    "2. Seçenekler & Varyantlar (" + currentVariants.size() + ")");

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
                    ? "Tanımlı seçenek grubu yok. Doğrudan 'Standart' varyant ekleyebilirsiniz."
                    : summary.toString().trim());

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
            showFormStatus("Seçenek ve varyantlar yüklenemedi: " + ex.getMessage(), true);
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
            showFormStatus("Seçenek grubu adı boş olamaz.", true);
            return;
        }
        try {
            productDAO.addProductOption(selectedProduct.getId(), optName);
            newOptionNameField.setText("");
            loadOptionsAndVariantsForSelectedProduct();
            showFormStatus("'" + optName + "' seçenek grubu eklendi.", false);
            notifyProductDataChanged();
        } catch (IllegalArgumentException | SecurityException ex) {
            showFormStatus(ex.getMessage(), true);
        } catch (RuntimeException ex) {
            showFormStatus("Seçenek grubu eklenemedi: " + ex.getMessage(), true);
        }
    }

    private void handleAddOptionValue() {
        if (!hasManagePermission() || selectedProduct == null) {
            return;
        }
        ProductOption selectedOpt = (ProductOption) existingOptionCombo.getSelectedItem();
        if (selectedOpt == null) {
            showFormStatus("Önce bir seçenek grubu ekleyin veya seçin.", true);
            return;
        }
        String valName = newOptionValueField.getText().trim();
        if (valName.isEmpty()) {
            showFormStatus("Seçenek değeri boş olamaz.", true);
            return;
        }
        try {
            productDAO.addOptionValue(selectedOpt.getId(), valName);
            newOptionValueField.setText("");
            loadOptionsAndVariantsForSelectedProduct();
            showFormStatus("'" + valName + "' değeri '" + selectedOpt.getOptionName() + "' grubuna eklendi.", false);
            notifyProductDataChanged();
        } catch (IllegalArgumentException | SecurityException ex) {
            showFormStatus(ex.getMessage(), true);
        } catch (RuntimeException ex) {
            showFormStatus("Seçenek değeri eklenemedi: " + ex.getMessage(), true);
        }
    }

    private void handleDeleteOptionGroup() {
        if (!hasManagePermission() || selectedProduct == null) {
            return;
        }
        ProductOption selectedOpt = (ProductOption) existingOptionCombo.getSelectedItem();
        if (selectedOpt == null) {
            showFormStatus("Silinecek bir seçenek grubu seçin.", true);
            return;
        }
        int confirm = JOptionPane.showConfirmDialog(
                this,
                "\"" + selectedOpt.getOptionName() + "\" seçenek grubunu ve alt değerlerini silmek istiyor musunuz?",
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
            showFormStatus("Seçenek grubu silindi.", false);
            notifyProductDataChanged();
        } catch (RuntimeException ex) {
            showFormStatus("Seçenek grubu silinemedi: " + ex.getMessage(), true);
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
        variantImageDropZone.setImagePath(selectedVariant.getImagePath());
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
            showFormStatus(ex.getMessage(), true);
            return;
        }

        String displayName = variantDisplayNameField.getText().trim();
        String imgPath = variantImageDropZone.getImagePath();
        boolean active = variantActiveCheck.isSelected();

        try {
            String feedback;
            if (selectedVariant == null) {
                List<Integer> selectedValueIds = new ArrayList<>();
                List<String> autoLabelParts = new ArrayList<>();

                for (Map.Entry<ProductOption, JComboBox<ProductOptionValue>> entry : dynamicOptionCombos.entrySet()) {
                    ProductOptionValue chosen = (ProductOptionValue) entry.getValue().getSelectedItem();
                    if (chosen == null) {
                        showFormStatus("'" + entry.getKey().getOptionName() + "' grubu için en az bir değer tanımlayın.", true);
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
                feedback = "'" + displayName + "' varyantı eklendi.";
            } else {
                selectedVariant.setDisplayName(displayName.isEmpty() ? "Standart" : displayName);
                selectedVariant.setPrice(price);
                selectedVariant.setStock(stock);
                selectedVariant.setImagePath(imgPath);
                selectedVariant.setActive(active);

                productDAO.updateVariant(selectedVariant);
                feedback = "Varyant ve stok bilgisi güncellendi.";
            }

            int keepProductId = selectedProduct.getId();
            allProducts = productDAO.getAllProducts(false);
            applyProductFilter();
            reselectProductById(keepProductId);
            showFormStatus(feedback, false);
            notifyProductDataChanged();
        } catch (IllegalArgumentException | SecurityException ex) {
            showFormStatus(ex.getMessage(), true);
        } catch (RuntimeException ex) {
            showFormStatus("Varyant kaydedilemedi: " + ex.getMessage(), true);
        }
    }

    private void handleQuickStockChange(int delta) {
        if (!hasManagePermission() || selectedVariant == null) {
            return;
        }
        int keepVariantId = selectedVariant.getId();
        try {
            productDAO.changeVariantStock(keepVariantId, delta);
            loadOptionsAndVariantsForSelectedProduct();
            reselectVariantById(keepVariantId);
            showFormStatus("Stok güncellendi (" + (delta >= 0 ? "+" : "") + delta + ").", false);
            notifyProductDataChanged();
        } catch (IllegalStateException | IllegalArgumentException ex) {
            showFormStatus(ex.getMessage(), true);
        } catch (RuntimeException ex) {
            showFormStatus("Stok güncellenemedi: " + ex.getMessage(), true);
        }
    }

    private void handleInlineStockDelta() {
        if (!hasManagePermission() || selectedVariant == null) {
            return;
        }
        String raw = stockDeltaField.getText().trim();
        if (raw.isEmpty()) {
            showFormStatus("Stok değişim miktarı girin (ör. +10 veya -5).", true);
            stockDeltaField.requestFocusInWindow();
            return;
        }
        try {
            int delta = Integer.parseInt(raw);
            if (delta == 0) {
                showFormStatus("0 dışında bir stok değişim miktarı girin.", true);
                return;
            }
            stockDeltaField.setText("");
            handleQuickStockChange(delta);
        } catch (NumberFormatException ex) {
            showFormStatus("Geçerli bir tam sayı girin (ör. +10 veya -3).", true);
            stockDeltaField.requestFocusInWindow();
        }
    }

    private void openNewProductForm() {
        resetProductForm();
        detailTabs.selectSubTab(SUBTAB_PRODUCT);
        productNameField.requestFocusInWindow();
    }

    private void resetProductForm() {
        selectedProduct = null;
        productTable.clearSelection();
        productFormTitleLabel.setText("Yeni Ürün Ekle");
        brandField.setText("LUNEN");
        productNameField.setText("");
        pcPartTypeCombo.setSelectedIndex(0);
        productImageDropZone.clear();
        productDescArea.setText("");
        productActiveCheck.setSelected(true);
        initialPriceField.setText("");
        initialStockField.setText("10");
        initialVariantBox.setVisible(true);
        saveProductButton.setText("Ürünü Kaydet");
        toggleActiveButton.setEnabled(false);
        toggleActiveButton.setText("Aktif / Pasif");
        deleteProductButton.setEnabled(false);
        loadOptionsAndVariantsForSelectedProduct();
    }

    private void resetVariantForm() {
        selectedVariant = null;
        variantTable.clearSelection();
        variantFormTitleLabel.setText("Yeni Varyant Ekle");
        variantDisplayNameField.setText("");
        variantPriceField.setText("");
        variantStockField.setText("");
        variantImageDropZone.clear();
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

    private void reselectVariantById(int variantId) {
        for (int i = 0; i < currentVariants.size(); i++) {
            if (currentVariants.get(i).getId() == variantId) {
                variantTable.setRowSelectionInterval(i, i);
                return;
            }
        }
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
        variantImageDropZone.setEnabled(canEdit);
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
        stockDeltaField.setEnabled(canStockEdit);
        stockApplyDeltaBtn.setEnabled(canStockEdit);
    }

    private void applyRoleRestrictions() {
        boolean canManage = hasManagePermission();
        productCategoryCombo.setEnabled(canManage);
        brandField.setEditable(canManage);
        productNameField.setEditable(canManage);
        pcPartTypeCombo.setEnabled(canManage);
        productImageDropZone.setEnabled(canManage);
        productDescArea.setEditable(canManage);
        productActiveCheck.setEnabled(canManage);
        initialPriceField.setEditable(canManage);
        initialStockField.setEditable(canManage);
        saveProductButton.setEnabled(canManage);
    }

    private boolean hasManagePermission() {
        return SessionManager.getInstance().hasPermission(Permission.MANAGE_PRODUCTS);
    }

    private void notifyProductDataChanged() {
        if (onProductDataChanged != null) {
            onProductDataChanged.run();
        }
    }

    public void setOnProductDataChanged(Runnable onProductDataChanged) {
        this.onProductDataChanged = onProductDataChanged;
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

    private void showFormStatus(String message, boolean error) {
        formStatusLabel.setForeground(error ? LunenTheme.DANGER : LunenTheme.SUCCESS);
        formStatusLabel.setText(message != null && !message.isBlank() ? message : " ");
    }

    private JLabel createFieldLabel(String text) {
        JLabel lbl = new JLabel(text);
        lbl.setFont(LunenTheme.FONT_SMALL_BOLD);
        lbl.setForeground(LunenTheme.TEXT_PRIMARY);
        lbl.setAlignmentX(Component.LEFT_ALIGNMENT);
        return lbl;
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

    private static final class ActiveStatusRenderer extends AdminUiSupport.PillBadgeCellRenderer {
        @Override
        protected BadgeStyle resolveStyle(Object value) {
            String text = value != null ? value.toString() : "";
            if ("Aktif".equals(text)) {
                return new BadgeStyle("Aktif", LunenTheme.SUCCESS_SOFT, LunenTheme.SUCCESS);
            }
            return new BadgeStyle("Pasif", LunenTheme.BG_SUBTLE, LunenTheme.TEXT_MUTED);
        }
    }

    private static final class StockCellRenderer extends AdminUiSupport.PillBadgeCellRenderer {
        @Override
        protected BadgeStyle resolveStyle(Object value) {
            int stock = value instanceof Integer ? (Integer) value : 0;
            if (stock <= 0) {
                return new BadgeStyle("Tükendi (0)", LunenTheme.DANGER_SOFT, LunenTheme.DANGER);
            }
            if (stock < 10) {
                return new BadgeStyle("Kritik (" + stock + ")", LunenTheme.WARNING_SOFT, LunenTheme.DANGER);
            }
            return new BadgeStyle(String.valueOf(stock), LunenTheme.SUCCESS_SOFT, LunenTheme.SUCCESS);
        }
    }
}