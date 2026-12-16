package com.lunen.ui.admin;

import com.lunen.dao.CategoryDAO;
import com.lunen.dao.ProductDAO;
import com.lunen.model.Category;
import com.lunen.model.Product;
import com.lunen.model.ProductDescriptionBlock;
import com.lunen.model.ProductImage;
import com.lunen.model.ProductOption;
import com.lunen.model.ProductOptionValue;
import com.lunen.model.ProductSpec;
import com.lunen.model.ProductVariant;
import com.lunen.security.Permission;
import com.lunen.security.SessionManager;
import com.lunen.ui.theme.LunenComponents;
import com.lunen.ui.theme.LunenImageScaler;
import com.lunen.ui.theme.LunenTheme;
import com.lunen.ui.theme.ResponsiveWrapPanel;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ButtonGroup;
import javax.swing.DefaultComboBoxModel;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JScrollBar;
import javax.swing.JScrollPane;
import javax.swing.JSeparator;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.Scrollable;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.Rectangle;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.RenderingHints;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Yönetici Ürün, Stok & Fiyat Yönetim Paneli.
 * 1) Ürün & Stok Kataloğu
 * 2) Bağımsız Stok & Fiyat Yönetimi (Tekli ve Çoklu Seçimle Toplu Güncelleme)
 * 3) Aşamalı Ürün Ekleme / Düzenleme Sihirbazı
 *    (Temel Bilgiler -> Ürün Galerisi -> Seçenek Grupları -> Varyant & Fiyat -> İçerik Blokları -> Teknik Özellikler)
 */
public class AdminProductPanel extends JPanel {

    private static final String[] PC_PART_TYPES = {
            "", "CPU", "GPU", "MOTHERBOARD", "RAM", "SSD", "CASE_PSU"
    };

    private static final String[] QUICK_GROUP_TEMPLATES = {
        "Renk", "Model", "Switch", "Boyut", "Kasa Rengi", "Desen Rengi"
};

    private static final int MAX_AUTO_COMBINATIONS = 120;

    private static final String VIEW_CATALOG = "CATALOG";
    private static final String VIEW_STOCK = "STOCK";
    private static final String VIEW_WIZARD = "WIZARD";

    private static final String STEP_BASIC = "STEP_BASIC";
    private static final String STEP_SINGLE_DETAILS = "STEP_SINGLE_DETAILS";
    private static final String STEP_GALLERY = "STEP_GALLERY";
    private static final String STEP_GROUPS = "STEP_GROUPS";
    private static final String STEP_VARIANTS = "STEP_VARIANTS";
    private static final String STEP_BLOCKS = "STEP_BLOCKS";
    private static final String STEP_SPECS = "STEP_SPECS";

    private static final String EDITOR_SINGLE = "EDITOR_SINGLE";
    private static final String EDITOR_BULK = "EDITOR_BULK";

    private final ProductDAO productDAO;
    private final CategoryDAO categoryDAO;
    private Runnable onProductDataChanged;

    // Ana görünüm yöneticisi
    private final CardLayout rootCards = new CardLayout();
    private final JPanel rootHost = new JPanel(rootCards);

    // Katalog verileri
    private List<Category> allCategories = new ArrayList<>();
    private List<Product> allProducts = new ArrayList<>();
    private List<Product> displayedProducts = new ArrayList<>();
    private final Map<Integer, StockSummary> stockSummaryByProductId = new HashMap<>();
    private Product selectedCatalogProduct;
    private boolean updatingFilterControls = false;

    // GÖRÜNÜM 1: Katalog
    private final JLabel countTitleLabel;
    private final JLabel catalogStatusLabel;
    private final JTextField searchField;
    private final JComboBox<CategoryFilterItem> categoryFilterCombo;
    private final DefaultTableModel productTableModel;
    private final JTable productTable;
    private final JButton newProductButton;
    private final JButton stockManageButton;
    private final JButton editProductButton;
    private final JButton toggleActiveButton;

    // GÖRÜNÜM 2: Bağımsız Stok & Fiyat Yönetimi (Çoklu Seçim Destekli)
    private Product stockTargetProduct;
    private List<ProductVariant> stockScreenVariants = new ArrayList<>();
    private final List<ProductVariant> selectedStockVariants = new ArrayList<>();
    private final JLabel stockScreenBadge;
    private final JLabel stockScreenTitle;
    private final JLabel stockScreenSummary;
    private final DefaultTableModel stockTableModel;
    private JTable stockTable;
    private final JLabel stockSelectedVariantLabel;
    private final JTextField stockCustomDeltaField;
    private final JButton stockApplyDeltaBtn;
    private final JTextField stockExactField;
    private final JTextField stockPriceField;
    private final JCheckBox stockVariantActiveCheck;
    private final JComboBox<String> stockBulkStatusCombo;
    private final JButton stockSaveExactBtn;
    private final JLabel stockStatusLabel;
    private final List<JButton> quickDeltaButtons = new ArrayList<>();

    // GÖRÜNÜM 3: Aşamalı Sihirbaz
    private boolean editMode = false;
    private Product editingProduct;
    private List<String> activeStepKeys = new ArrayList<>();
    private int currentStepIndex = 0;

    private final JLabel modeBadgeLabel;
    private final JLabel wizardHeaderLabel;
    private final JPanel stepperBar;
    private final CardLayout wizardCards = new CardLayout();
    private final JPanel wizardHost = new JPanel(wizardCards);
    private final JLabel formStatusLabel;
    private final JButton prevStepButton;
    private final JButton nextStepButton;
    private final JButton publishButton;

    // ADIM 1: Temel Bilgiler
    private final JComboBox<Category> productCategoryCombo;
    private final JTextField brandField;
    private final JTextField productNameField;
    private final JComboBox<String> pcPartTypeCombo;
    private final JCheckBox productActiveCheck;
    private final JRadioButton singleModeRadio;
    private final JRadioButton variantModeRadio;
    private final JRadioButton plainDescRadio;
    private final JRadioButton blockDescRadio;
    private JPanel plainDescBox;
    private final JTextArea productDescArea;

    // TEK TİP ÜRÜN ADIMI
    private int singleVariantId = 0;
    private final JTextField singlePriceField;
    private final JTextField singleStockField;
    private boolean syncingGallery = false;
    private int previewGalleryIndex = 0;
    private JLabel galleryCountBadge;
    private ResponsiveWrapPanel galleryCardsPanel;
    private LivePreviewCanvas galleryPreviewCanvas;
    private JLabel galleryPreviewMetaLabel;
    private LunenMultiImageDropZone singleImageDropZone;

    // VARYANTLI ADIM 2: Ürün Galerisi
    private final LunenMultiImageDropZone variantGalleryDropZone;

    // VARYANTLI ADIM 3: Seçenek Grupları
    private final List<DraftOptionGroup> draftOptionGroups = new ArrayList<>();
    private int selectedGroupIndex = -1;
    private final JTextField newGroupNameField;
    private final JButton addGroupBtn;
    private final ResponsiveWrapPanel groupChipsPanel;
    private final JLabel selectedGroupHeaderLabel;
    private final JTextField newGroupValueField;
    private final JButton addGroupValueBtn;
    private JLabel variantSummaryPill;
    private final ResponsiveWrapPanel groupValuesChipsPanel;
    private JPanel groupListPanel;
    private JPanel liveStorefrontOptionPreviewPanel;
    private JLabel groupCombinationStatsLabel;

    // VARYANTLI ADIM 4: Varyantlar, Fiyat, Stok & Çoklu Görsel (Çoklu Satır Seçimi Destekli)
    private final List<DraftVariant> draftVariants = new ArrayList<>();
    private int editingVariantIndex = -1;
    private final List<String> editingSelectedImagePaths = new ArrayList<>();

    private final JTextField bulkDefaultPriceField;
    private final JTextField bulkDefaultStockField;
    private final JButton generateCombosBtn;

    private final DefaultTableModel variantTableModel;
    private JTable variantTable;

    private final CardLayout variantEditorCards = new CardLayout();
    private final JPanel variantEditorHost = new JPanel(variantEditorCards);

    // Tekli düzenleyici
    private ResponsiveWrapPanel manualOptionSelectorsPanel;
    private Map<String, JComboBox<String>> manualOptionCombos = new LinkedHashMap<>();
    private JTextField varDisplayNameField;
    private JTextField varPriceField;
    private JTextField varStockField;
    private JCheckBox varActiveCheck;
    private final JButton varSaveRowBtn;
    private final JButton varNewRowBtn;
    private final JButton varRemoveRowBtn;
    private final JButton varStockMinusBtn;
    private final JButton varStockPlusBtn;

    // Çoklu (Toplu) düzenleyici
    private JLabel bulkModeTitleLabel;
    private JTextField bulkEditPriceField;
    private JTextField bulkEditStockField;
    private JComboBox<String> bulkEditStatusCombo;
    private JCheckBox bulkApplyImagesCheck;
    private JButton bulkApplyChangesBtn;
    private JButton bulkDeleteRowsBtn;

    // Paylaşılan Çoklu Görsel Seçici
    private final JLabel varImageSelectionSummaryLabel;
    private final JButton varSelectAllImagesBtn;
    private final JButton varClearImagesBtn;
    private final ResponsiveWrapPanel varImagePickerPanel;

    // İÇERİK BLOKLARI ADIMI
    private final List<ProductDescriptionBlock> draftBlocks = new ArrayList<>();
    private int editingBlockIndex = -1;
    private final DefaultTableModel blockTableModel;
    private final JTable blockTable;
    private final JComboBox<LayoutOption> blockLayoutCombo;
    private final LunenImageDropZone blockImageDropZone;
    private final JTextField blockTitleField;
    private final JTextArea blockBodyArea;
    private final JButton blockSaveBtn;
    private final JButton blockMoveUpBtn;
    private final JButton blockMoveDownBtn;
    private final JButton blockDeleteBtn;

    // TEKNİK ÖZELLİKLER ADIMI
    private final List<ProductSpec> draftSpecs = new ArrayList<>();
    private int editingSpecIndex = -1;
    private final DefaultTableModel specTableModel;
    private final JTable specTable;
    private final JTextField specKeyField;
    private final JTextArea specValueArea;
    private final JButton specSaveBtn;
    private final JButton specMoveUpBtn;
    private final JButton specMoveDownBtn;
    private final JButton specDeleteBtn;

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
        // GÖRÜNÜM 1: ÜRÜN & STOK KATALOĞU
        // =====================================================================
        JPanel catalogCard = LunenComponents.createCardPanel(new BorderLayout(0, 14), 22);

        JPanel catalogTop = new JPanel(new BorderLayout(0, 12));
        catalogTop.setOpaque(false);

        JPanel catalogHeader = new JPanel(new BorderLayout(10, 0));
        catalogHeader.setOpaque(false);

        countTitleLabel = new JLabel("Ürün & Stok Kataloğu");
        countTitleLabel.setFont(LunenTheme.FONT_H2);
        countTitleLabel.setForeground(LunenTheme.TEXT_PRIMARY);

        JPanel catalogHeaderBtns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        catalogHeaderBtns.setOpaque(false);

        JButton refreshBtn = LunenComponents.createSecondaryButton("Yenile");
        refreshBtn.addActionListener(e -> refreshData());

        newProductButton = LunenComponents.createPrimaryButton("+ Yeni Ürün Ekle");
        newProductButton.addActionListener(e -> openCreateWizard());

        catalogHeaderBtns.add(refreshBtn);
        catalogHeaderBtns.add(newProductButton);

        catalogHeader.add(countTitleLabel, BorderLayout.WEST);
        catalogHeader.add(catalogHeaderBtns, BorderLayout.EAST);

        JPanel filterRow = new JPanel(new BorderLayout(10, 0));
        filterRow.setOpaque(false);

        searchField = LunenComponents.createTextField("Ürün adı, marka veya kategori ara...");
        searchField.setPreferredSize(new Dimension(240, 38));
        searchField.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { applyProductFilter(); }
            @Override public void removeUpdate(DocumentEvent e) { applyProductFilter(); }
            @Override public void changedUpdate(DocumentEvent e) { applyProductFilter(); }
        });

        categoryFilterCombo = new JComboBox<>();
        categoryFilterCombo.setFont(LunenTheme.FONT_BODY);
        categoryFilterCombo.setPreferredSize(new Dimension(210, 38));
        categoryFilterCombo.addActionListener(e -> {
            if (!updatingFilterControls) {
                applyProductFilter();
            }
        });

        filterRow.add(searchField, BorderLayout.CENTER);
        filterRow.add(categoryFilterCombo, BorderLayout.EAST);

        catalogTop.add(catalogHeader, BorderLayout.NORTH);
        catalogTop.add(filterRow, BorderLayout.SOUTH);

        productTableModel = new DefaultTableModel(
                new Object[]{"ID", "Marka", "Ürün Adı", "Kategori", "Min Fiyat", "Stok Durumu", "Yayın"}, 0
        ) {
            @Override public boolean isCellEditable(int row, int column) { return false; }

            @Override
            public Class<?> getColumnClass(int columnIndex) {
                if (columnIndex == 0) return Integer.class;
                if (columnIndex == 5) return StockSummary.class;
                return String.class;
            }
        };

        productTable = new JTable(productTableModel);
        LunenComponents.styleTable(productTable);
        productTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        productTable.setAutoCreateRowSorter(true);
        productTable.getColumnModel().getColumn(0).setMaxWidth(58);
        productTable.getColumnModel().getColumn(0).setCellRenderer(AdminUiSupport.centeredCellRenderer());
        productTable.getColumnModel().getColumn(1).setPreferredWidth(110);
        productTable.getColumnModel().getColumn(2).setPreferredWidth(290);
        productTable.getColumnModel().getColumn(3).setPreferredWidth(135);
        productTable.getColumnModel().getColumn(4).setPreferredWidth(115);
        productTable.getColumnModel().getColumn(5).setPreferredWidth(145);
        productTable.getColumnModel().getColumn(5).setCellRenderer(new CatalogStockRenderer());
        productTable.getColumnModel().getColumn(6).setPreferredWidth(85);
        productTable.getColumnModel().getColumn(6).setCellRenderer(new ActiveStatusRenderer());

        JScrollPane productScroll = new JScrollPane(productTable);
        productScroll.setColumnHeaderView(productTable.getTableHeader());
        productScroll.setBorder(BorderFactory.createLineBorder(LunenTheme.BORDER));
        productScroll.getViewport().setBackground(LunenTheme.BG_CARD);
        productScroll.setPreferredSize(new Dimension(820, 440));

        JPanel catalogFooter = new JPanel(new BorderLayout(10, 0));
        catalogFooter.setOpaque(false);

        catalogStatusLabel = new JLabel("Stok güncellemek veya düzenlemek için listeden bir ürün seçin.");
        catalogStatusLabel.setFont(LunenTheme.FONT_SMALL);
        catalogStatusLabel.setForeground(LunenTheme.TEXT_MUTED);

        JPanel catalogRowActions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        catalogRowActions.setOpaque(false);

        stockManageButton = LunenComponents.createPrimaryButton("Stok & Fiyat Yönetimi");
        stockManageButton.setEnabled(false);
        stockManageButton.addActionListener(e -> openStockManagerForSelected());

        editProductButton = LunenComponents.createSecondaryButton("Ürünü Düzenle");
        editProductButton.setEnabled(false);
        editProductButton.addActionListener(e -> openEditWizardForSelected());

        toggleActiveButton = LunenComponents.createSecondaryButton("Pasife Al / Aktif Et");
        toggleActiveButton.setEnabled(false);
        toggleActiveButton.addActionListener(e -> handleToggleProductActive());

        catalogRowActions.add(stockManageButton);
        catalogRowActions.add(editProductButton);
        catalogRowActions.add(toggleActiveButton);

        catalogFooter.add(catalogStatusLabel, BorderLayout.WEST);
        catalogFooter.add(catalogRowActions, BorderLayout.EAST);

        productTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                updateCatalogSelectionState();
            }
        });
        productTable.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2 && selectedCatalogProduct != null && hasManagePermission()) {
                    openStockManagerForSelected();
                }
            }
        });

        catalogCard.add(catalogTop, BorderLayout.NORTH);
        catalogCard.add(productScroll, BorderLayout.CENTER);
        catalogCard.add(catalogFooter, BorderLayout.SOUTH);

        // =====================================================================
        // GÖRÜNÜM 2: BAĞIMSIZ STOK & FİYAT YÖNETİMİ (ÇOKLU SEÇİM DESTEKLİ)
        // =====================================================================
        JPanel stockCard = LunenComponents.createCardPanel(new BorderLayout(0, 14), 22);

        JPanel stockTopContainer = new JPanel(new BorderLayout(0, 10));
        stockTopContainer.setOpaque(false);

        JPanel stockTopRow = new JPanel(new BorderLayout(12, 0));
        stockTopRow.setOpaque(false);

        JPanel stockTitleBlock = new JPanel();
        stockTitleBlock.setOpaque(false);
        stockTitleBlock.setLayout(new BoxLayout(stockTitleBlock, BoxLayout.Y_AXIS));

        JPanel stockHeadingLine = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        stockHeadingLine.setOpaque(false);
        stockHeadingLine.setAlignmentX(Component.LEFT_ALIGNMENT);

        stockScreenBadge = new JLabel("STOK YÖNETİMİ");
        stockScreenBadge.setFont(LunenTheme.FONT_SMALL_BOLD);
        stockScreenBadge.setOpaque(true);
        stockScreenBadge.setBackground(LunenTheme.WARNING_SOFT);
        stockScreenBadge.setForeground(LunenTheme.WARNING);
        stockScreenBadge.setBorder(BorderFactory.createEmptyBorder(4, 10, 4, 10));

        stockScreenTitle = new JLabel("Ürün Stok & Fiyat Yönetimi");
        stockScreenTitle.setFont(LunenTheme.FONT_H2);
        stockScreenTitle.setForeground(LunenTheme.TEXT_PRIMARY);

        stockHeadingLine.add(stockScreenBadge);
        stockHeadingLine.add(stockScreenTitle);

        stockScreenSummary = new JLabel(" ");
        stockScreenSummary.setFont(LunenTheme.FONT_SMALL);
        stockScreenSummary.setForeground(LunenTheme.TEXT_SECONDARY);
        stockScreenSummary.setBorder(BorderFactory.createEmptyBorder(4, 2, 0, 0));
        stockScreenSummary.setAlignmentX(Component.LEFT_ALIGNMENT);

        stockTitleBlock.add(stockHeadingLine);
        stockTitleBlock.add(stockScreenSummary);

        JPanel stockTopActions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        stockTopActions.setOpaque(false);

        JButton stockToEditBtn = LunenComponents.createSecondaryButton("Ürün Bilgilerini Düzenle");
        stockToEditBtn.addActionListener(e -> {
            if (stockTargetProduct != null) {
                selectedCatalogProduct = stockTargetProduct;
                openEditWizardForSelected();
            }
        });

        JButton stockBackBtn = LunenComponents.createSecondaryButton("< Katalog");
        stockBackBtn.addActionListener(e -> returnToCatalogFromStock());

        stockTopActions.add(stockToEditBtn);
        stockTopActions.add(stockBackBtn);

        stockTopRow.add(stockTitleBlock, BorderLayout.CENTER);
        stockTopRow.add(stockTopActions, BorderLayout.EAST);

        JPanel stockSelectionBar = new JPanel(new BorderLayout(10, 0));
        stockSelectionBar.setOpaque(false);

        JLabel stockMultiHint = new JLabel("İpucu: Birden fazla kombinasyonu aynı anda güncellemek için Ctrl veya Shift ile çoklu seçim yapabilirsiniz.");
        stockMultiHint.setFont(LunenTheme.FONT_SMALL);
        stockMultiHint.setForeground(LunenTheme.TEXT_MUTED);

        JPanel stockSelBtns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        stockSelBtns.setOpaque(false);

        JButton stockSelectAllBtn = LunenComponents.createSecondaryButton("Tümünü Seç");
        stockSelectAllBtn.addActionListener(e -> {
            if (stockTable.getRowCount() > 0) {
                stockTable.setRowSelectionInterval(0, stockTable.getRowCount() - 1);
            }
        });

        JButton stockClearSelBtn = LunenComponents.createSecondaryButton("Seçimi Temizle");
        stockClearSelBtn.addActionListener(e -> stockTable.clearSelection());

        stockSelBtns.add(stockSelectAllBtn);
        stockSelBtns.add(stockClearSelBtn);

        stockSelectionBar.add(stockMultiHint, BorderLayout.WEST);
        stockSelectionBar.add(stockSelBtns, BorderLayout.EAST);

        stockTopContainer.add(stockTopRow, BorderLayout.NORTH);
        stockTopContainer.add(stockSelectionBar, BorderLayout.SOUTH);

        stockTableModel = new DefaultTableModel(
                new Object[]{"Varyant ID", "Varyant Adı", "Seçenekler", "Satış Fiyatı", "Mevcut Stok", "Durum"}, 0
        ) {
            @Override public boolean isCellEditable(int row, int column) { return false; }
        };

        stockTable = new JTable(stockTableModel);
        LunenComponents.styleTable(stockTable);
        stockTable.setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);
        stockTable.getColumnModel().getColumn(0).setMaxWidth(85);
        stockTable.getColumnModel().getColumn(0).setCellRenderer(AdminUiSupport.centeredCellRenderer());
        stockTable.getColumnModel().getColumn(1).setPreferredWidth(180);
        stockTable.getColumnModel().getColumn(2).setPreferredWidth(230);
        stockTable.getColumnModel().getColumn(3).setPreferredWidth(120);
        stockTable.getColumnModel().getColumn(4).setPreferredWidth(120);
        stockTable.getColumnModel().getColumn(4).setCellRenderer(new StockCellRenderer());
        stockTable.getColumnModel().getColumn(5).setPreferredWidth(85);
        stockTable.getColumnModel().getColumn(5).setCellRenderer(new ActiveStatusRenderer());

        JScrollPane stockTableScroll = new JScrollPane(stockTable);
        stockTableScroll.setColumnHeaderView(stockTable.getTableHeader());
        stockTableScroll.setBorder(BorderFactory.createLineBorder(LunenTheme.BORDER));
        stockTableScroll.getViewport().setBackground(LunenTheme.BG_CARD);
        stockTableScroll.setPreferredSize(new Dimension(780, 260));

        JPanel stockControlBox = createSubBox();

        stockSelectedVariantLabel = new JLabel("İşlem yapmak için yukarıdaki listeden bir veya birden fazla varyant seçin.");
        stockSelectedVariantLabel.setFont(LunenTheme.FONT_BODY_BOLD);
        stockSelectedVariantLabel.setForeground(LunenTheme.TEXT_PRIMARY);
        stockSelectedVariantLabel.setAlignmentX(Component.LEFT_ALIGNMENT);

        JPanel quickDeltaRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 2));
        quickDeltaRow.setOpaque(false);
        quickDeltaRow.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel quickLbl = new JLabel("Hızlı Stok Hareketi:");
        quickLbl.setFont(LunenTheme.FONT_SMALL_BOLD);
        quickLbl.setForeground(LunenTheme.TEXT_SECONDARY);
        quickDeltaRow.add(quickLbl);

        int[] deltas = {-10, -5, -1, 1, 5, 10};
        for (int delta : deltas) {
            String text = (delta > 0 ? "+" : "") + delta;
            JButton btn = LunenComponents.createSecondaryButton(text);
            btn.setEnabled(false);
            btn.addActionListener(e -> handleStockScreenQuickDelta(delta));
            quickDeltaButtons.add(btn);
            quickDeltaRow.add(btn);
        }

        stockCustomDeltaField = LunenComponents.createTextField("Özel (+25 / -3)");
        stockCustomDeltaField.setPreferredSize(new Dimension(120, 34));
        stockCustomDeltaField.setEnabled(false);
        stockCustomDeltaField.addActionListener(e -> handleStockScreenCustomDelta());

        stockApplyDeltaBtn = LunenComponents.createSecondaryButton("Hareketi Uygula");
        stockApplyDeltaBtn.setEnabled(false);
        stockApplyDeltaBtn.addActionListener(e -> handleStockScreenCustomDelta());

        quickDeltaRow.add(stockCustomDeltaField);
        quickDeltaRow.add(stockApplyDeltaBtn);

        JSeparator stockSep = new JSeparator();
        stockSep.setForeground(LunenTheme.BORDER);
        stockSep.setMaximumSize(new Dimension(Integer.MAX_VALUE, 2));
        stockSep.setAlignmentX(Component.LEFT_ALIGNMENT);

        JPanel exactEditRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 2));
        exactEditRow.setOpaque(false);
        exactEditRow.setAlignmentX(Component.LEFT_ALIGNMENT);

        stockExactField = LunenComponents.createTextField("Yeni stok (boş = koru)");
        stockExactField.setPreferredSize(new Dimension(150, 36));
        stockExactField.setEnabled(false);

        stockPriceField = LunenComponents.createTextField("Satış fiyatı (boş = koru)");
        stockPriceField.setPreferredSize(new Dimension(160, 36));
        stockPriceField.setEnabled(false);

        stockVariantActiveCheck = new JCheckBox("Varyant Satışta (Aktif)", true);
        stockVariantActiveCheck.setOpaque(false);
        stockVariantActiveCheck.setFont(LunenTheme.FONT_BODY_BOLD);
        stockVariantActiveCheck.setEnabled(false);

        stockBulkStatusCombo = new JComboBox<>(new String[]{
                "Durumu Değiştirme", "Seçilileri Aktif Yap", "Seçilileri Pasif Yap"
        });
        stockBulkStatusCombo.setFont(LunenTheme.FONT_BODY);
        stockBulkStatusCombo.setPreferredSize(new Dimension(170, 36));
        stockBulkStatusCombo.setVisible(false);

        stockSaveExactBtn = LunenComponents.createPrimaryButton("Stok ve Fiyatı Kaydet");
        stockSaveExactBtn.setEnabled(false);
        stockSaveExactBtn.addActionListener(e -> handleStockScreenSaveExact());

        exactEditRow.add(wrapField("Yeni Stok Adedi", stockExactField));
        exactEditRow.add(wrapField("Satış Fiyatı (TL)", stockPriceField));
        exactEditRow.add(stockVariantActiveCheck);
        exactEditRow.add(stockBulkStatusCombo);
        exactEditRow.add(stockSaveExactBtn);

        stockStatusLabel = new JLabel(" ");
        stockStatusLabel.setFont(LunenTheme.FONT_SMALL_BOLD);
        stockStatusLabel.setAlignmentX(Component.LEFT_ALIGNMENT);

        stockControlBox.add(stockSelectedVariantLabel);
        stockControlBox.add(Box.createVerticalStrut(10));
        stockControlBox.add(quickDeltaRow);
        stockControlBox.add(Box.createVerticalStrut(10));
        stockControlBox.add(stockSep);
        stockControlBox.add(Box.createVerticalStrut(10));
        stockControlBox.add(exactEditRow);
        stockControlBox.add(Box.createVerticalStrut(8));
        stockControlBox.add(stockStatusLabel);

        stockTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                onStockVariantSelectionChanged();
            }
        });

        stockCard.add(stockTopContainer, BorderLayout.NORTH);
        stockCard.add(stockTableScroll, BorderLayout.CENTER);
        stockCard.add(stockControlBox, BorderLayout.SOUTH);

        // =====================================================================
        // GÖRÜNÜM 3: AŞAMALI ÜRÜN EKLEME / DÜZENLEME SİHİRBAZI
        // =====================================================================
        JPanel wizardCard = LunenComponents.createCardPanel(new BorderLayout(0, 14), 22);

        JPanel wizardTop = new JPanel(new BorderLayout(0, 12));
        wizardTop.setOpaque(false);

        JPanel wizardHeaderRow = new JPanel(new BorderLayout(12, 0));
        wizardHeaderRow.setOpaque(false);

        JButton backToCatalogBtn = LunenComponents.createSecondaryButton("< Katalog");
        backToCatalogBtn.addActionListener(e -> confirmAndReturnToCatalog());

        JPanel titleCluster = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 2));
        titleCluster.setOpaque(false);

        modeBadgeLabel = new JLabel("YENİ ÜRÜN");
        modeBadgeLabel.setFont(LunenTheme.FONT_SMALL_BOLD);
        modeBadgeLabel.setOpaque(true);
        modeBadgeLabel.setBorder(BorderFactory.createEmptyBorder(4, 10, 4, 10));

        wizardHeaderLabel = new JLabel("Yeni Ürün Oluştur");
        wizardHeaderLabel.setFont(LunenTheme.FONT_H2);
        wizardHeaderLabel.setForeground(LunenTheme.TEXT_PRIMARY);

        titleCluster.add(modeBadgeLabel);
        titleCluster.add(wizardHeaderLabel);

        wizardHeaderRow.add(titleCluster, BorderLayout.CENTER);
        wizardHeaderRow.add(backToCatalogBtn, BorderLayout.EAST);

        stepperBar = new JPanel(new GridLayout(1, 0, 8, 0));
        stepperBar.setOpaque(false);

        wizardTop.add(wizardHeaderRow, BorderLayout.NORTH);
        wizardTop.add(stepperBar, BorderLayout.SOUTH);

        // ---------------------------------------------------------------------
        // ADIM 1: TEMEL BİLGİLER
        // ---------------------------------------------------------------------
        JPanel step1Stack = createCompactStack();

        JPanel basicGrid = new JPanel(new GridLayout(2, 2, 14, 10));
        basicGrid.setOpaque(false);
        basicGrid.setAlignmentX(Component.LEFT_ALIGNMENT);

        productCategoryCombo = new JComboBox<>();
        productCategoryCombo.setFont(LunenTheme.FONT_BODY);
        productCategoryCombo.setPreferredSize(new Dimension(180, 36));

        brandField = createInput("Örn: Logitech, ASUS, Corsair, LUNEN");
        productNameField = createInput("Örn: Kablosuz Mekanik Oyuncu Klavyesi");

        pcPartTypeCombo = new JComboBox<>(PC_PART_TYPES);
        pcPartTypeCombo.setFont(LunenTheme.FONT_BODY);
        pcPartTypeCombo.setPreferredSize(new Dimension(180, 36));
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
                    default -> "Standart Mağaza Ürünü";
                });
                return this;
            }
        });

        basicGrid.add(wrapField("Kategori *", productCategoryCombo));
        basicGrid.add(wrapField("Marka", brandField));
        basicGrid.add(wrapField("Ürün Adı *", productNameField));
        basicGrid.add(wrapField("Sistem Toplama Parça Tipi", pcPartTypeCombo));

        productActiveCheck = new JCheckBox("Ürünü mağazada satışa aç (Aktif)", true);
        productActiveCheck.setOpaque(false);
        productActiveCheck.setFont(LunenTheme.FONT_BODY_BOLD);
        productActiveCheck.setForeground(LunenTheme.TEXT_PRIMARY);
        productActiveCheck.setAlignmentX(Component.LEFT_ALIGNMENT);

        JPanel decisionGrid = new JPanel(new GridLayout(1, 2, 14, 0));
        decisionGrid.setOpaque(false);
        decisionGrid.setAlignmentX(Component.LEFT_ALIGNMENT);

        JPanel variantChoiceBox = createSubBox();
        JLabel varChoiceTitle = new JLabel("Varyant Yapısı");
        varChoiceTitle.setFont(LunenTheme.FONT_BODY_BOLD);
        varChoiceTitle.setForeground(LunenTheme.TEXT_PRIMARY);
        varChoiceTitle.setAlignmentX(Component.LEFT_ALIGNMENT);

        singleModeRadio = new JRadioButton("Tek Tip Ürün (Varyantsız)", true);
        singleModeRadio.setOpaque(false);
        singleModeRadio.setFont(LunenTheme.FONT_BODY);
        singleModeRadio.setAlignmentX(Component.LEFT_ALIGNMENT);

        variantModeRadio = new JRadioButton("Varyantlı Ürün (Galeri → Seçenekler → Kombinasyonlar)", false);
        variantModeRadio.setOpaque(false);
        variantModeRadio.setFont(LunenTheme.FONT_BODY);
        variantModeRadio.setAlignmentX(Component.LEFT_ALIGNMENT);

        ButtonGroup varGroup = new ButtonGroup();
        varGroup.add(singleModeRadio);
        varGroup.add(variantModeRadio);
        singleModeRadio.addActionListener(e -> onStructureOrDescModeChanged());
        variantModeRadio.addActionListener(e -> onStructureOrDescModeChanged());

        variantChoiceBox.add(varChoiceTitle);
        variantChoiceBox.add(Box.createVerticalStrut(6));
        variantChoiceBox.add(singleModeRadio);
        variantChoiceBox.add(Box.createVerticalStrut(4));
        variantChoiceBox.add(variantModeRadio);

        JPanel descChoiceBox = createSubBox();
        JLabel descChoiceTitle = new JLabel("Ürün Açıklama Biçimi");
        descChoiceTitle.setFont(LunenTheme.FONT_BODY_BOLD);
        descChoiceTitle.setForeground(LunenTheme.TEXT_PRIMARY);
        descChoiceTitle.setAlignmentX(Component.LEFT_ALIGNMENT);

        plainDescRadio = new JRadioButton("Standart Metin Açıklaması (Tek Metin Alanı)", true);
        plainDescRadio.setOpaque(false);
        plainDescRadio.setFont(LunenTheme.FONT_BODY);
        plainDescRadio.setAlignmentX(Component.LEFT_ALIGNMENT);

        blockDescRadio = new JRadioButton("Zengin Görselli İçerik Blokları (Banner & Kart)", false);
        blockDescRadio.setOpaque(false);
        blockDescRadio.setFont(LunenTheme.FONT_BODY);
        blockDescRadio.setAlignmentX(Component.LEFT_ALIGNMENT);

        ButtonGroup descGroup = new ButtonGroup();
        descGroup.add(plainDescRadio);
        descGroup.add(blockDescRadio);
        plainDescRadio.addActionListener(e -> onStructureOrDescModeChanged());
        blockDescRadio.addActionListener(e -> onStructureOrDescModeChanged());

        descChoiceBox.add(descChoiceTitle);
        descChoiceBox.add(Box.createVerticalStrut(6));
        descChoiceBox.add(plainDescRadio);
        descChoiceBox.add(Box.createVerticalStrut(4));
        descChoiceBox.add(blockDescRadio);

        decisionGrid.add(variantChoiceBox);
        decisionGrid.add(descChoiceBox);

        plainDescBox = createSubBox();
        productDescArea = new JTextArea(5, 20);
        productDescArea.setFont(LunenTheme.FONT_BODY);
        productDescArea.setLineWrap(true);
        productDescArea.setWrapStyleWord(true);
        productDescArea.setBorder(BorderFactory.createEmptyBorder(8, 10, 8, 10));

        JScrollPane descScroll = new JScrollPane(productDescArea);
        descScroll.setBorder(BorderFactory.createLineBorder(LunenTheme.BORDER_STRONG, 1, true));
        descScroll.setPreferredSize(new Dimension(400, 115));
        descScroll.setAlignmentX(Component.LEFT_ALIGNMENT);
        installSmartWheelForwarding(descScroll);

        plainDescBox.add(createFieldLabel("Ürün Açıklaması"));
        plainDescBox.add(Box.createVerticalStrut(6));
        plainDescBox.add(descScroll);

        step1Stack.add(basicGrid);
        step1Stack.add(Box.createVerticalStrut(10));
        step1Stack.add(productActiveCheck);
        step1Stack.add(Box.createVerticalStrut(12));
        step1Stack.add(decisionGrid);
        step1Stack.add(Box.createVerticalStrut(12));
        step1Stack.add(plainDescBox);

        // ---------------------------------------------------------------------
        // ADIM 2 (TEK TİP): FİYAT, STOK & GALERİ
        // ---------------------------------------------------------------------
        JPanel singleStack = createCompactStack();

        JPanel singleBox = createSubBox();
        JLabel singleTitle = new JLabel("Fiyat, Stok ve Ürün Galerisi");
        singleTitle.setFont(LunenTheme.FONT_H3);
        singleTitle.setForeground(LunenTheme.TEXT_PRIMARY);
        singleTitle.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel singleHint = new JLabel("Varyantsız ürün için satış fiyatını, başlangıç stoğunu ve mağaza galerisinde görünecek fotoğrafları belirleyin.");
        singleHint.setFont(LunenTheme.FONT_SMALL);
        singleHint.setForeground(LunenTheme.TEXT_SECONDARY);
        singleHint.setAlignmentX(Component.LEFT_ALIGNMENT);

        JPanel singlePriceStockGrid = new JPanel(new GridLayout(1, 2, 14, 0));
        singlePriceStockGrid.setOpaque(false);
        singlePriceStockGrid.setAlignmentX(Component.LEFT_ALIGNMENT);

        singlePriceField = createInput("Örn: 1499.00");
        singleStockField = createInput("Örn: 25");

        singlePriceStockGrid.add(wrapField("Satış Fiyatı (TL) *", singlePriceField));
        singlePriceStockGrid.add(wrapField("Başlangıç Stoğu *", singleStockField));

        singleImageDropZone = new LunenMultiImageDropZone("product", "Ürün görsellerini sürükleyin veya toplu seçin");

        singleBox.add(singleTitle);
        singleBox.add(Box.createVerticalStrut(4));
        singleBox.add(singleHint);
        singleBox.add(Box.createVerticalStrut(14));
        singleBox.add(singlePriceStockGrid);
        singleBox.add(Box.createVerticalStrut(16));
        singleBox.add(createFieldLabel("Ürün Görsel Galerisi (İlk fotoğraf kapak olarak kullanılır)"));
        singleBox.add(Box.createVerticalStrut(6));
        singleBox.add(singleImageDropZone);
        singleStack.add(singleBox);

        // ---------------------------------------------------------------------
        // VARYANTLI ADIM 2: ÜRÜN GALERİSİ (FERAH, TEK ODAKLI)
        // ---------------------------------------------------------------------
        JPanel galleryStepStack = createCompactStack();

        JPanel galleryStepBox = createSubBox();
        JLabel galleryStepTitle = new JLabel("Ürün Görsel Galerisi");
        galleryStepTitle.setFont(LunenTheme.FONT_H3);
        galleryStepTitle.setForeground(LunenTheme.TEXT_PRIMARY);
        galleryStepTitle.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel galleryStepHint = new JLabel(
                "Ürüne ait tüm renk, model ve açı fotoğraflarını burada toplayın. "
                        + "Bir sonraki adımlarda oluşturacağınız varyant kombinasyonlarını bu galerideki dilediğiniz fotoğraflarla eşleştireceksiniz."
        );
        galleryStepHint.setFont(LunenTheme.FONT_SMALL);
        galleryStepHint.setForeground(LunenTheme.TEXT_SECONDARY);
        galleryStepHint.setAlignmentX(Component.LEFT_ALIGNMENT);

        variantGalleryDropZone = new LunenMultiImageDropZone(
                "variant", "Ürünün tüm görsellerini sürükleyin veya toplu seçin"
        );
        variantGalleryDropZone.setOnChange(this::onVariantGalleryChanged);

        galleryStepBox.add(galleryStepTitle);
        galleryStepBox.add(Box.createVerticalStrut(4));
        galleryStepBox.add(galleryStepHint);
        galleryStepBox.add(Box.createVerticalStrut(14));
        galleryStepBox.add(variantGalleryDropZone);
        galleryStepStack.add(galleryStepBox);

        // ---------------------------------------------------------------------
        // VARYANTLI ADIM 3: SEÇENEK GRUPLARI VE DEĞERLERİ (FERAH, TEK ODAKLI)
        // ---------------------------------------------------------------------
        JPanel groupsStepStack = createCompactStack();

        JPanel groupsBox = createSubBox();
        JLabel groupsHeading = new JLabel("Seçenek Grupları ve Değerleri");
        groupsHeading.setFont(LunenTheme.FONT_H3);
        groupsHeading.setForeground(LunenTheme.TEXT_PRIMARY);
        groupsHeading.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel groupsSubHint = new JLabel(
                "Gruplar eklediğiniz sırayla mağazada kademeli filtrelenir (Örn: 1. Model  →  2. Kasa Rengi  →  3. Desen Rengi  →  4. Switch)."
        );
        groupsSubHint.setFont(LunenTheme.FONT_SMALL);
        groupsSubHint.setForeground(LunenTheme.TEXT_SECONDARY);
        groupsSubHint.setAlignmentX(Component.LEFT_ALIGNMENT);

        JPanel addGroupRow = new JPanel(new BorderLayout(8, 0));
        addGroupRow.setOpaque(false);
        addGroupRow.setAlignmentX(Component.LEFT_ALIGNMENT);

        newGroupNameField = createInput("Yeni seçenek grubu adı (Örn: Model, Renk, Desen Rengi, Switch)");
        newGroupNameField.addActionListener(e -> handleAddOptionGroup());

        addGroupBtn = LunenComponents.createPrimaryButton("+ Grup Ekle");
        addGroupBtn.addActionListener(e -> handleAddOptionGroup());

        addGroupRow.add(newGroupNameField, BorderLayout.CENTER);
        addGroupRow.add(addGroupBtn, BorderLayout.EAST);

        groupChipsPanel = new ResponsiveWrapPanel(FlowLayout.LEFT, 8, 8);
        groupChipsPanel.setOpaque(false);
        groupChipsPanel.setAlignmentX(Component.LEFT_ALIGNMENT);

        JSeparator grpSep = new JSeparator();
        grpSep.setForeground(LunenTheme.BORDER);
        grpSep.setMaximumSize(new Dimension(Integer.MAX_VALUE, 2));
        grpSep.setAlignmentX(Component.LEFT_ALIGNMENT);

        selectedGroupHeaderLabel = new JLabel("Değer eklemek için yukarıdan bir seçenek grubu ekleyin veya seçin.");
        selectedGroupHeaderLabel.setFont(LunenTheme.FONT_BODY_BOLD);
        selectedGroupHeaderLabel.setForeground(LunenTheme.ACCENT);
        selectedGroupHeaderLabel.setAlignmentX(Component.LEFT_ALIGNMENT);

        JPanel addValRow = new JPanel(new BorderLayout(8, 0));
        addValRow.setOpaque(false);
        addValRow.setAlignmentX(Component.LEFT_ALIGNMENT);

        newGroupValueField = createInput("Seçili gruba değer ekleyin (Örn: Standart, Nyomi, Siyah, Kırmızı, Desensiz...)");
        newGroupValueField.setEnabled(false);
        newGroupValueField.addActionListener(e -> handleAddOptionValue());

        addGroupValueBtn = LunenComponents.createSecondaryButton("+ Değer Ekle");
        addGroupValueBtn.setEnabled(false);
        addGroupValueBtn.addActionListener(e -> handleAddOptionValue());

        addValRow.add(newGroupValueField, BorderLayout.CENTER);
        addValRow.add(addGroupValueBtn, BorderLayout.EAST);

        groupValuesChipsPanel = new ResponsiveWrapPanel(FlowLayout.LEFT, 8, 8);
        groupValuesChipsPanel.setOpaque(false);
        groupValuesChipsPanel.setAlignmentX(Component.LEFT_ALIGNMENT);

        groupsBox.add(groupsHeading);
        groupsBox.add(Box.createVerticalStrut(4));
        groupsBox.add(groupsSubHint);
        groupsBox.add(Box.createVerticalStrut(14));
        groupsBox.add(createFieldLabel("Yeni Grup Oluştur"));
        groupsBox.add(Box.createVerticalStrut(6));
        groupsBox.add(addGroupRow);
        groupsBox.add(Box.createVerticalStrut(12));
        groupsBox.add(groupChipsPanel);
        groupsBox.add(Box.createVerticalStrut(14));
        groupsBox.add(grpSep);
        groupsBox.add(Box.createVerticalStrut(14));
        groupsBox.add(selectedGroupHeaderLabel);
        groupsBox.add(Box.createVerticalStrut(8));
        groupsBox.add(addValRow);
        groupsBox.add(Box.createVerticalStrut(10));
        groupsBox.add(groupValuesChipsPanel);
        groupsStepStack.add(groupsBox);

        // ---------------------------------------------------------------------
        // VARYANTLI ADIM 4: VARYANTLAR, FİYAT, STOK & GÖRSEL (ÇOKLU SEÇİM DESTEKLİ)
        // ---------------------------------------------------------------------
        JPanel variantStepStack = createCompactStack();

        JPanel combosBox = createSubBox();
        JLabel comboHeading = new JLabel("Varyant Kombinasyonları — Fiyat, Stok ve Bağlı Görseller");
        comboHeading.setFont(LunenTheme.FONT_H3);
        comboHeading.setForeground(LunenTheme.TEXT_PRIMARY);
        comboHeading.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel comboSubHint = new JLabel(
                "Yalnızca gerçekte bulunan kombinasyonları ekleyin. Birden fazla satırı Ctrl/Shift ile seçerek fiyat, stok, durum veya görsellerini toplu güncelleyebilirsiniz."
        );
        comboSubHint.setFont(LunenTheme.FONT_SMALL);
        comboSubHint.setForeground(LunenTheme.TEXT_SECONDARY);
        comboSubHint.setAlignmentX(Component.LEFT_ALIGNMENT);

        JPanel bulkGenerateBar = new JPanel(new BorderLayout(10, 0));
        bulkGenerateBar.setOpaque(false);
        bulkGenerateBar.setAlignmentX(Component.LEFT_ALIGNMENT);

        JPanel bulkLeftGen = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        bulkLeftGen.setOpaque(false);

        bulkDefaultPriceField = LunenComponents.createTextField("Varsayılan Fiyat");
        bulkDefaultPriceField.setPreferredSize(new Dimension(130, 34));
        bulkDefaultStockField = LunenComponents.createTextField("Varsayılan Stok");
        bulkDefaultStockField.setPreferredSize(new Dimension(115, 34));
        bulkDefaultStockField.setText("10");

        generateCombosBtn = LunenComponents.createSecondaryButton("Tüm Kombinasyonları Üret");
        generateCombosBtn.addActionListener(e -> handleGenerateCombinations());

        bulkLeftGen.add(bulkDefaultPriceField);
        bulkLeftGen.add(bulkDefaultStockField);
        bulkLeftGen.add(generateCombosBtn);

        JPanel bulkRightSel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        bulkRightSel.setOpaque(false);

        JButton selectAllVarBtn = LunenComponents.createSecondaryButton("Tümünü Seç");
        selectAllVarBtn.addActionListener(e -> {
            if (variantTable.getRowCount() > 0) {
                variantTable.setRowSelectionInterval(0, variantTable.getRowCount() - 1);
            }
        });

        JButton clearVarSelBtn = LunenComponents.createSecondaryButton("Seçimi Temizle");
        clearVarSelBtn.addActionListener(e -> clearDraftVariantEditor());

        bulkRightSel.add(selectAllVarBtn);
        bulkRightSel.add(clearVarSelBtn);

        bulkGenerateBar.add(bulkLeftGen, BorderLayout.WEST);
        bulkGenerateBar.add(bulkRightSel, BorderLayout.EAST);

        variantTableModel = new DefaultTableModel(
                new Object[]{"Kombinasyon", "Görünen Ad", "Fiyat", "Stok", "Bağlı Görseller", "Durum"}, 0
        ) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };

        variantTable = new JTable(variantTableModel);
        LunenComponents.styleTable(variantTable);
        variantTable.setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);
        variantTable.getColumnModel().getColumn(0).setPreferredWidth(235);
        variantTable.getColumnModel().getColumn(1).setPreferredWidth(155);
        variantTable.getColumnModel().getColumn(2).setPreferredWidth(95);
        variantTable.getColumnModel().getColumn(3).setPreferredWidth(85);
        variantTable.getColumnModel().getColumn(4).setPreferredWidth(145);
        variantTable.getColumnModel().getColumn(5).setPreferredWidth(72);
        variantTable.getColumnModel().getColumn(3).setCellRenderer(new StockCellRenderer());
        variantTable.getColumnModel().getColumn(4).setCellRenderer(AdminUiSupport.centeredCellRenderer());
        variantTable.getColumnModel().getColumn(5).setCellRenderer(new ActiveStatusRenderer());

        JScrollPane variantScroll = new JScrollPane(variantTable);
        variantScroll.setColumnHeaderView(variantTable.getTableHeader());
        variantScroll.setBorder(BorderFactory.createLineBorder(LunenTheme.BORDER));
        variantScroll.getViewport().setBackground(LunenTheme.BG_CARD);
        variantScroll.setPreferredSize(new Dimension(600, 195));
        variantScroll.setAlignmentX(Component.LEFT_ALIGNMENT);
        installSmartWheelForwarding(variantScroll);

        // Düzenleme kartı A: Tekli Kombinasyon Ekle / Düzenle
        JPanel singleEditorPanel = new JPanel();
        singleEditorPanel.setOpaque(false);
        singleEditorPanel.setLayout(new BoxLayout(singleEditorPanel, BoxLayout.Y_AXIS));

        manualOptionSelectorsPanel = new ResponsiveWrapPanel(FlowLayout.LEFT, 10, 6);
        manualOptionSelectorsPanel.setOpaque(false);
        manualOptionSelectorsPanel.setAlignmentX(Component.LEFT_ALIGNMENT);

        JPanel varDetailGrid = new JPanel(new GridLayout(1, 3, 10, 0));
        varDetailGrid.setOpaque(false);
        varDetailGrid.setAlignmentX(Component.LEFT_ALIGNMENT);

        varDisplayNameField = createInput("Otomatik oluşur");
        varPriceField = createInput("Örn: 17999.00");
        varStockField = createInput("Örn: 10");

        varDetailGrid.add(wrapField("Görünen Ad (Opsiyonel)", varDisplayNameField));
        varDetailGrid.add(wrapField("Fiyat (TL) *", varPriceField));
        varDetailGrid.add(wrapField("Stok Adedi *", varStockField));

        JPanel varActionRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        varActionRow.setOpaque(false);
        varActionRow.setAlignmentX(Component.LEFT_ALIGNMENT);

        varActiveCheck = new JCheckBox("Aktif", true);
        varActiveCheck.setOpaque(false);
        varActiveCheck.setFont(LunenTheme.FONT_SMALL_BOLD);

        varStockMinusBtn = LunenComponents.createSecondaryButton("Stok -1");
        varStockMinusBtn.setEnabled(false);
        varStockMinusBtn.addActionListener(e -> adjustSelectedDraftStock(-1));

        varStockPlusBtn = LunenComponents.createSecondaryButton("Stok +1");
        varStockPlusBtn.setEnabled(false);
        varStockPlusBtn.addActionListener(e -> adjustSelectedDraftStock(1));

        varSaveRowBtn = LunenComponents.createPrimaryButton("Kombinasyon Ekle");
        varSaveRowBtn.addActionListener(e -> handleSaveDraftVariantRow());

        varNewRowBtn = LunenComponents.createSecondaryButton("Temizle");
        varNewRowBtn.addActionListener(e -> clearDraftVariantEditor());

        varRemoveRowBtn = LunenComponents.createDangerButton("Satırı Sil");
        varRemoveRowBtn.setEnabled(false);
        varRemoveRowBtn.addActionListener(e -> handleRemoveSelectedDraftVariantRows());

        varActionRow.add(varActiveCheck);
        varActionRow.add(varStockMinusBtn);
        varActionRow.add(varStockPlusBtn);
        varActionRow.add(varSaveRowBtn);
        varActionRow.add(varNewRowBtn);
        varActionRow.add(varRemoveRowBtn);

        singleEditorPanel.add(manualOptionSelectorsPanel);
        singleEditorPanel.add(Box.createVerticalStrut(6));
        singleEditorPanel.add(varDetailGrid);
        singleEditorPanel.add(Box.createVerticalStrut(8));
        singleEditorPanel.add(varActionRow);

        // Düzenleme kartı B: Çoklu Seçim (Toplu Güncelleme Modu)
        JPanel bulkEditorPanel = new JPanel();
        bulkEditorPanel.setOpaque(true);
        bulkEditorPanel.setBackground(new Color(0xF5, 0xF3, 0xFF));
        bulkEditorPanel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(LunenTheme.ACCENT, 1, true),
                BorderFactory.createEmptyBorder(10, 12, 10, 12)
        ));
        bulkEditorPanel.setLayout(new BoxLayout(bulkEditorPanel, BoxLayout.Y_AXIS));

        bulkModeTitleLabel = new JLabel("Toplu Düzenleme Modu — Yalnızca doldurduğunuz alanlar seçili satırlara uygulanır.");
        bulkModeTitleLabel.setFont(LunenTheme.FONT_BODY_BOLD);
        bulkModeTitleLabel.setForeground(LunenTheme.ACCENT);
        bulkModeTitleLabel.setAlignmentX(Component.LEFT_ALIGNMENT);

        JPanel bulkQuickStockRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        bulkQuickStockRow.setOpaque(false);
        bulkQuickStockRow.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel bulkQuickLbl = new JLabel("Toplu Hızlı Stok Hareketi:");
        bulkQuickLbl.setFont(LunenTheme.FONT_SMALL_BOLD);
        bulkQuickLbl.setForeground(LunenTheme.TEXT_SECONDARY);
        bulkQuickStockRow.add(bulkQuickLbl);

        for (int delta : new int[]{-10, -5, -1, 1, 5, 10}) {
            JButton dBtn = LunenComponents.createSecondaryButton((delta > 0 ? "+" : "") + delta);
            dBtn.addActionListener(e -> handleBulkAdjustDraftStock(delta));
            bulkQuickStockRow.add(dBtn);
        }

        JPanel bulkFieldsGrid = new JPanel(new GridLayout(1, 3, 10, 0));
        bulkFieldsGrid.setOpaque(false);
        bulkFieldsGrid.setAlignmentX(Component.LEFT_ALIGNMENT);

        bulkEditPriceField = createInput("Yeni fiyat (boş = değiştirme)");
        bulkEditStockField = createInput("Yeni stok (boş = değiştirme)");
        bulkEditStatusCombo = new JComboBox<>(new String[]{
                "Durumu Değiştirme", "Seçilileri Aktif Yap", "Seçilileri Pasif Yap"
        });
        bulkEditStatusCombo.setFont(LunenTheme.FONT_BODY);
        bulkEditStatusCombo.setPreferredSize(new Dimension(150, 36));

        bulkFieldsGrid.add(wrapField("Toplu Fiyat (TL)", bulkEditPriceField));
        bulkFieldsGrid.add(wrapField("Toplu Stok Adedi", bulkEditStockField));
        bulkFieldsGrid.add(wrapField("Toplu Yayın Durumu", bulkEditStatusCombo));

        JPanel bulkActionRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        bulkActionRow.setOpaque(false);
        bulkActionRow.setAlignmentX(Component.LEFT_ALIGNMENT);

        bulkApplyImagesCheck = new JCheckBox("Aşağıdaki seçili görselleri de toplu ata", false);
        bulkApplyImagesCheck.setOpaque(false);
        bulkApplyImagesCheck.setFont(LunenTheme.FONT_SMALL_BOLD);
        bulkApplyImagesCheck.setForeground(LunenTheme.TEXT_PRIMARY);

        bulkApplyChangesBtn = LunenComponents.createPrimaryButton("Seçili Satırlara Uygula");
        bulkApplyChangesBtn.addActionListener(e -> handleBulkApplyDraftVariants());

        bulkDeleteRowsBtn = LunenComponents.createDangerButton("Seçili Satırları Sil");
        bulkDeleteRowsBtn.addActionListener(e -> handleRemoveSelectedDraftVariantRows());

        JButton bulkCancelSelBtn = LunenComponents.createSecondaryButton("Seçimi Kaldır");
        bulkCancelSelBtn.addActionListener(e -> clearDraftVariantEditor());

        bulkActionRow.add(bulkApplyImagesCheck);
        bulkActionRow.add(bulkApplyChangesBtn);
        bulkActionRow.add(bulkDeleteRowsBtn);
        bulkActionRow.add(bulkCancelSelBtn);

        bulkEditorPanel.add(bulkModeTitleLabel);
        bulkEditorPanel.add(Box.createVerticalStrut(8));
        bulkEditorPanel.add(bulkQuickStockRow);
        bulkEditorPanel.add(Box.createVerticalStrut(8));
        bulkEditorPanel.add(bulkFieldsGrid);
        bulkEditorPanel.add(Box.createVerticalStrut(10));
        bulkEditorPanel.add(bulkActionRow);

        variantEditorHost.setOpaque(false);
        variantEditorHost.setAlignmentX(Component.LEFT_ALIGNMENT);
        variantEditorHost.add(singleEditorPanel, EDITOR_SINGLE);
        variantEditorHost.add(bulkEditorPanel, EDITOR_BULK);

        // Çoklu Görsel Seçim Kutusu (Tekli ve Toplu düzenleme ile ortak çalışır)
        JPanel pickerBox = new JPanel();
        pickerBox.setOpaque(true);
        pickerBox.setBackground(Color.WHITE);
        pickerBox.setLayout(new BoxLayout(pickerBox, BoxLayout.Y_AXIS));
        pickerBox.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(LunenTheme.BORDER, 1, true),
                BorderFactory.createEmptyBorder(10, 12, 10, 12)
        ));
        pickerBox.setAlignmentX(Component.LEFT_ALIGNMENT);

        JPanel pickerHeaderRow = new JPanel(new BorderLayout(8, 0));
        pickerHeaderRow.setOpaque(false);
        pickerHeaderRow.setAlignmentX(Component.LEFT_ALIGNMENT);

        varImageSelectionSummaryLabel = new JLabel(
                "Bağlı Görseller — Tıklayarak bu kombinasyona birden fazla görsel seçin (İlk seçilen kapak olur)"
        );
        varImageSelectionSummaryLabel.setFont(LunenTheme.FONT_SMALL_BOLD);
        varImageSelectionSummaryLabel.setForeground(LunenTheme.TEXT_PRIMARY);

        JPanel pickerQuickBtns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        pickerQuickBtns.setOpaque(false);

        varSelectAllImagesBtn = LunenComponents.createSecondaryButton("Tümünü Seç");
        varSelectAllImagesBtn.addActionListener(e -> {
            editingSelectedImagePaths.clear();
            editingSelectedImagePaths.addAll(variantGalleryDropZone.getImagePaths());
            if (variantTable.getSelectedRowCount() > 1) {
                bulkApplyImagesCheck.setSelected(true);
            }
            rebuildVariantImagePicker();
        });

        varClearImagesBtn = LunenComponents.createSecondaryButton("Seçimi Temizle");
        varClearImagesBtn.addActionListener(e -> {
            editingSelectedImagePaths.clear();
            rebuildVariantImagePicker();
        });

        pickerQuickBtns.add(varSelectAllImagesBtn);
        pickerQuickBtns.add(varClearImagesBtn);

        pickerHeaderRow.add(varImageSelectionSummaryLabel, BorderLayout.CENTER);
        pickerHeaderRow.add(pickerQuickBtns, BorderLayout.EAST);

        varImagePickerPanel = new ResponsiveWrapPanel(FlowLayout.LEFT, 8, 8);
        varImagePickerPanel.setOpaque(false);
        varImagePickerPanel.setAlignmentX(Component.LEFT_ALIGNMENT);

        pickerBox.add(pickerHeaderRow);
        pickerBox.add(Box.createVerticalStrut(8));
        pickerBox.add(varImagePickerPanel);

        combosBox.add(comboHeading);
        combosBox.add(Box.createVerticalStrut(4));
        combosBox.add(comboSubHint);
        combosBox.add(Box.createVerticalStrut(10));
        combosBox.add(bulkGenerateBar);
        combosBox.add(Box.createVerticalStrut(8));
        combosBox.add(variantScroll);
        combosBox.add(Box.createVerticalStrut(12));
        combosBox.add(variantEditorHost);
        combosBox.add(Box.createVerticalStrut(12));
        combosBox.add(pickerBox);
        variantStepStack.add(combosBox);

        // ---------------------------------------------------------------------
        // İÇERİK BLOKLARI ADIMI
        // ---------------------------------------------------------------------
        JPanel step3Stack = createCompactStack();

        JLabel step3Hint = new JLabel("Ürün detay sayfasında banner, ikili kart veya metin bölümü olarak yayınlanacak içerik bloklarını sırayla ekleyin.");
        step3Hint.setFont(LunenTheme.FONT_SMALL);
        step3Hint.setForeground(LunenTheme.TEXT_SECONDARY);
        step3Hint.setAlignmentX(Component.LEFT_ALIGNMENT);

        blockTableModel = new DefaultTableModel(new Object[]{"#", "Bölüm Tipi", "Başlık", "Görsel"}, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        blockTable = new JTable(blockTableModel);
        LunenComponents.styleTable(blockTable);
        blockTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        blockTable.getColumnModel().getColumn(0).setMaxWidth(42);
        blockTable.getColumnModel().getColumn(0).setCellRenderer(AdminUiSupport.centeredCellRenderer());
        blockTable.getColumnModel().getColumn(1).setPreferredWidth(145);
        blockTable.getColumnModel().getColumn(2).setPreferredWidth(290);
        blockTable.getColumnModel().getColumn(3).setPreferredWidth(85);

        JScrollPane blockScroll = new JScrollPane(blockTable);
        blockScroll.setColumnHeaderView(blockTable.getTableHeader());
        blockScroll.setBorder(BorderFactory.createLineBorder(LunenTheme.BORDER));
        blockScroll.getViewport().setBackground(LunenTheme.BG_CARD);
        blockScroll.setPreferredSize(new Dimension(560, 145));
        blockScroll.setAlignmentX(Component.LEFT_ALIGNMENT);
        installSmartWheelForwarding(blockScroll);

        JPanel blockOrderBar = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        blockOrderBar.setOpaque(false);
        blockOrderBar.setAlignmentX(Component.LEFT_ALIGNMENT);

        blockMoveUpBtn = LunenComponents.createSecondaryButton("Yukarı Taşı");
        blockMoveUpBtn.setEnabled(false);
        blockMoveUpBtn.addActionListener(e -> moveSelectedBlock(-1));

        blockMoveDownBtn = LunenComponents.createSecondaryButton("Aşağı Taşı");
        blockMoveDownBtn.setEnabled(false);
        blockMoveDownBtn.addActionListener(e -> moveSelectedBlock(1));

        blockDeleteBtn = LunenComponents.createDangerButton("Bloğu Kaldır");
        blockDeleteBtn.setEnabled(false);
        blockDeleteBtn.addActionListener(e -> deleteSelectedBlock());

        JButton newBlockBtn = LunenComponents.createSecondaryButton("+ Yeni Blok");
        newBlockBtn.addActionListener(e -> clearBlockEditor());

        blockOrderBar.add(blockMoveUpBtn);
        blockOrderBar.add(blockMoveDownBtn);
        blockOrderBar.add(blockDeleteBtn);
        blockOrderBar.add(newBlockBtn);

        JPanel blockFormBox = createSubBox();

        JPanel blockTopGrid = new JPanel(new GridLayout(1, 2, 12, 0));
        blockTopGrid.setOpaque(false);
        blockTopGrid.setAlignmentX(Component.LEFT_ALIGNMENT);

        blockLayoutCombo = new JComboBox<>(new LayoutOption[]{
                new LayoutOption(ProductDescriptionBlock.LAYOUT_GRID_CARD, "İkili Tanıtım Kartı (Görsel + Başlık + Metin)"),
                new LayoutOption(ProductDescriptionBlock.LAYOUT_FULL_BANNER, "Tam Genişlik Banner Görseli"),
                new LayoutOption(ProductDescriptionBlock.LAYOUT_TEXT_ONLY, "Sadece Metin Bölümü")
        });
        blockLayoutCombo.setFont(LunenTheme.FONT_BODY);
        blockLayoutCombo.setPreferredSize(new Dimension(220, 36));

        blockTitleField = createInput("Örn: Yüksek Hassasiyetli Yüzey Kaplaması");

        blockTopGrid.add(wrapField("Bölüm Düzeni", blockLayoutCombo));
        blockTopGrid.add(wrapField("Bölüm Başlığı", blockTitleField));

        blockImageDropZone = new LunenImageDropZone("desc", "İçerik bloğu görselini sürükleyin veya seçin", 92);
        blockLayoutCombo.addActionListener(e -> updateBlockImageAvailability());

        blockBodyArea = new JTextArea(3, 20);
        blockBodyArea.setFont(LunenTheme.FONT_BODY);
        blockBodyArea.setLineWrap(true);
        blockBodyArea.setWrapStyleWord(true);
        blockBodyArea.setBorder(BorderFactory.createEmptyBorder(8, 10, 8, 10));

        JScrollPane blockBodyScroll = new JScrollPane(blockBodyArea);
        blockBodyScroll.setBorder(BorderFactory.createLineBorder(LunenTheme.BORDER_STRONG, 1, true));
        blockBodyScroll.setPreferredSize(new Dimension(400, 76));
        blockBodyScroll.setAlignmentX(Component.LEFT_ALIGNMENT);
        installSmartWheelForwarding(blockBodyScroll);

        blockSaveBtn = LunenComponents.createPrimaryButton("İçerik Bloğu Ekle");
        blockSaveBtn.setAlignmentX(Component.LEFT_ALIGNMENT);
        blockSaveBtn.addActionListener(e -> handleSaveBlock());

        blockTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                onBlockSelected();
            }
        });

        blockFormBox.add(blockTopGrid);
        blockFormBox.add(Box.createVerticalStrut(8));
        blockFormBox.add(createFieldLabel("Bölüm Görseli"));
        blockFormBox.add(Box.createVerticalStrut(4));
        blockFormBox.add(blockImageDropZone);
        blockFormBox.add(Box.createVerticalStrut(8));
        blockFormBox.add(createFieldLabel("Açıklama Metni"));
        blockFormBox.add(Box.createVerticalStrut(4));
        blockFormBox.add(blockBodyScroll);
        blockFormBox.add(Box.createVerticalStrut(10));
        blockFormBox.add(blockSaveBtn);

        step3Stack.add(step3Hint);
        step3Stack.add(Box.createVerticalStrut(8));
        step3Stack.add(blockScroll);
        step3Stack.add(Box.createVerticalStrut(8));
        step3Stack.add(blockOrderBar);
        step3Stack.add(Box.createVerticalStrut(10));
        step3Stack.add(blockFormBox);

        // ---------------------------------------------------------------------
        // SON ADIM: TEKNİK ÖZELLİKLER
        // ---------------------------------------------------------------------
        JPanel step4Stack = createCompactStack();

        JLabel step4Hint = new JLabel("Ürün sayfasındaki Teknik Özellikler tablosunda görüntülenecek başlık ve değer satırlarını ekleyin.");
        step4Hint.setFont(LunenTheme.FONT_SMALL);
        step4Hint.setForeground(LunenTheme.TEXT_SECONDARY);
        step4Hint.setAlignmentX(Component.LEFT_ALIGNMENT);

        specTableModel = new DefaultTableModel(new Object[]{"#", "Özellik Adı", "Değer"}, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        specTable = new JTable(specTableModel);
        LunenComponents.styleTable(specTable);
        specTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        specTable.getColumnModel().getColumn(0).setMaxWidth(42);
        specTable.getColumnModel().getColumn(0).setCellRenderer(AdminUiSupport.centeredCellRenderer());
        specTable.getColumnModel().getColumn(1).setPreferredWidth(170);
        specTable.getColumnModel().getColumn(2).setPreferredWidth(360);

        JScrollPane specScroll = new JScrollPane(specTable);
        specScroll.setColumnHeaderView(specTable.getTableHeader());
        specScroll.setBorder(BorderFactory.createLineBorder(LunenTheme.BORDER));
        specScroll.getViewport().setBackground(LunenTheme.BG_CARD);
        specScroll.setPreferredSize(new Dimension(560, 160));
        specScroll.setAlignmentX(Component.LEFT_ALIGNMENT);
        installSmartWheelForwarding(specScroll);

        JPanel specOrderBar = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        specOrderBar.setOpaque(false);
        specOrderBar.setAlignmentX(Component.LEFT_ALIGNMENT);

        specMoveUpBtn = LunenComponents.createSecondaryButton("Yukarı Taşı");
        specMoveUpBtn.setEnabled(false);
        specMoveUpBtn.addActionListener(e -> moveSelectedSpec(-1));

        specMoveDownBtn = LunenComponents.createSecondaryButton("Aşağı Taşı");
        specMoveDownBtn.setEnabled(false);
        specMoveDownBtn.addActionListener(e -> moveSelectedSpec(1));

        specDeleteBtn = LunenComponents.createDangerButton("Özelliği Kaldır");
        specDeleteBtn.setEnabled(false);
        specDeleteBtn.addActionListener(e -> deleteSelectedSpec());

        JButton newSpecBtn = LunenComponents.createSecondaryButton("+ Yeni Özellik");
        newSpecBtn.addActionListener(e -> clearSpecEditor());

        specOrderBar.add(specMoveUpBtn);
        specOrderBar.add(specMoveDownBtn);
        specOrderBar.add(specDeleteBtn);
        specOrderBar.add(newSpecBtn);

        JPanel specFormBox = createSubBox();

        specKeyField = createInput("Örn: Boyutlar, Ağırlık, Bağlantı Türü, Sensör");
        specValueArea = new JTextArea(4, 20);
        specValueArea.setFont(LunenTheme.FONT_BODY);
        specValueArea.setLineWrap(true);
        specValueArea.setWrapStyleWord(true);
        specValueArea.setBorder(BorderFactory.createEmptyBorder(8, 10, 8, 10));

        JScrollPane specValScroll = new JScrollPane(specValueArea);
        specValScroll.setBorder(BorderFactory.createLineBorder(LunenTheme.BORDER_STRONG, 1, true));
        specValScroll.setPreferredSize(new Dimension(400, 92));
        specValScroll.setAlignmentX(Component.LEFT_ALIGNMENT);
        installSmartWheelForwarding(specValScroll);

        specSaveBtn = LunenComponents.createPrimaryButton("Özellik Satırı Ekle");
        specSaveBtn.setAlignmentX(Component.LEFT_ALIGNMENT);
        specSaveBtn.addActionListener(e -> handleSaveSpec());

        specTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                onSpecSelected();
            }
        });

        specFormBox.add(createFieldLabel("Özellik Adı *"));
        specFormBox.add(Box.createVerticalStrut(4));
        specFormBox.add(specKeyField);
        specFormBox.add(Box.createVerticalStrut(8));
        specFormBox.add(createFieldLabel("Özellik Değeri * (Çok satırlı bilgi girebilirsiniz)"));
        specFormBox.add(Box.createVerticalStrut(4));
        specFormBox.add(specValScroll);
        specFormBox.add(Box.createVerticalStrut(10));
        specFormBox.add(specSaveBtn);

        step4Stack.add(step4Hint);
        step4Stack.add(Box.createVerticalStrut(8));
        step4Stack.add(specScroll);
        step4Stack.add(Box.createVerticalStrut(8));
        step4Stack.add(specOrderBar);
        step4Stack.add(Box.createVerticalStrut(10));
        step4Stack.add(specFormBox);

       // Sihirbaz kartlarını bağla
        wizardHost.setOpaque(false);
        variantEditorHost.removeAll();
        wizardHost.add(wrapCompactScroll(step1Stack), STEP_BASIC);
        wizardHost.add(wrapCompactScroll(singleStack), STEP_SINGLE_DETAILS);
        wizardHost.add(buildGalleryStepPanel(), STEP_GALLERY);
        wizardHost.add(buildGroupsStepPanel(), STEP_GROUPS);
        wizardHost.add(buildVariantsStepPanel(), STEP_VARIANTS);
        wizardHost.add(wrapCompactScroll(step3Stack), STEP_BLOCKS);
        wizardHost.add(wrapCompactScroll(step4Stack), STEP_SPECS);


        JPanel wizardFooter = new JPanel(new BorderLayout(0, 8));
        wizardFooter.setOpaque(false);

        JSeparator footerSep = new JSeparator();
        footerSep.setForeground(LunenTheme.BORDER);

        formStatusLabel = new JLabel(" ");
        formStatusLabel.setFont(LunenTheme.FONT_SMALL_BOLD);

        JPanel navRow = new JPanel(new BorderLayout(10, 0));
        navRow.setOpaque(false);

        prevStepButton = LunenComponents.createSecondaryButton("< Önceki Adım");
        prevStepButton.addActionListener(e -> handlePrevStep());

        JPanel rightNav = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        rightNav.setOpaque(false);

        nextStepButton = LunenComponents.createPrimaryButton("Sonraki Adım >");
        nextStepButton.addActionListener(e -> handleNextStep());

        publishButton = LunenComponents.createPrimaryButton("Ürünü Kaydet & Yayınla");
        publishButton.addActionListener(e -> handlePublishCompleteProduct());

        rightNav.add(nextStepButton);
        rightNav.add(publishButton);

        navRow.add(prevStepButton, BorderLayout.WEST);
        navRow.add(rightNav, BorderLayout.EAST);

        JPanel footerInner = new JPanel(new BorderLayout(0, 6));
        footerInner.setOpaque(false);
        footerInner.add(formStatusLabel, BorderLayout.NORTH);
        footerInner.add(navRow, BorderLayout.SOUTH);

        wizardFooter.add(footerSep, BorderLayout.NORTH);
        wizardFooter.add(footerInner, BorderLayout.CENTER);

        wizardCard.add(wizardTop, BorderLayout.NORTH);
        wizardCard.add(wizardHost, BorderLayout.CENTER);
        wizardCard.add(wizardFooter, BorderLayout.SOUTH);

        rootHost.setOpaque(false);
        rootHost.add(catalogCard, VIEW_CATALOG);
        rootHost.add(stockCard, VIEW_STOCK);
        rootHost.add(wizardCard, VIEW_WIZARD);

        add(rootHost, BorderLayout.CENTER);
        rootCards.show(rootHost, VIEW_CATALOG);

        rebuildVariantImagePicker();
        rebuildActiveSteps();
        applyRoleRestrictions();
    }

    private JPanel buildGalleryStepPanel() {
        JPanel panel = createWeightedSplit();

        JPanel leftCard = createBorderSubBox();
        JPanel leftHeader = new JPanel();
        leftHeader.setOpaque(false);
        leftHeader.setLayout(new BoxLayout(leftHeader, BoxLayout.Y_AXIS));

        JPanel titleRow = new JPanel(new BorderLayout(8, 0));
        titleRow.setOpaque(false);
        titleRow.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel title = new JLabel("Ürün Görsel Galerisi");
        title.setFont(LunenTheme.FONT_H3);
        title.setForeground(LunenTheme.TEXT_PRIMARY);

        galleryCountBadge = createInfoPill("0 Görsel", Color.WHITE, LunenTheme.TEXT_SECONDARY);
        titleRow.add(title, BorderLayout.WEST);
        titleRow.add(galleryCountBadge, BorderLayout.EAST);

        JLabel hint = new JLabel("Tüm renk ve açı fotoğraflarını yükleyin; karta tıklayıp sağda büyütün veya kapak sırasını değiştirin.");
        hint.setFont(LunenTheme.FONT_SMALL);
        hint.setForeground(LunenTheme.TEXT_SECONDARY);
        hint.setAlignmentX(Component.LEFT_ALIGNMENT);

        variantGalleryDropZone.setOnChange(this::onVariantGalleryChanged);

        leftHeader.add(titleRow);
        leftHeader.add(Box.createVerticalStrut(4));
        leftHeader.add(hint);
        leftHeader.add(Box.createVerticalStrut(10));
        leftHeader.add(variantGalleryDropZone);
        leftHeader.add(Box.createVerticalStrut(10));
        leftHeader.add(createFieldLabel("Yüklenen Görseller — Kapak ve Sıralama"));

        galleryCardsPanel = new ResponsiveWrapPanel(FlowLayout.LEFT, 10, 10);
        galleryCardsPanel.setOpaque(false);

        JScrollPane cardsScroll = new JScrollPane(galleryCardsPanel);
        cardsScroll.setBorder(BorderFactory.createLineBorder(LunenTheme.BORDER, 1, true));
        cardsScroll.getViewport().setBackground(Color.WHITE);
        cardsScroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        installSmartWheelForwarding(cardsScroll);

        leftCard.add(leftHeader, BorderLayout.NORTH);
        leftCard.add(cardsScroll, BorderLayout.CENTER);

        // Sağ sütun: Canlı Önizleme + Rehber
        JPanel rightCard = createBorderSubBox();
        JLabel prevTitle = new JLabel("Canlı Galeri Önizlemesi");
        prevTitle.setFont(LunenTheme.FONT_H3);
        prevTitle.setForeground(LunenTheme.TEXT_PRIMARY);

        galleryPreviewCanvas = new LivePreviewCanvas("Önizlemek için soldan fotoğraf yükleyin veya bir karta tıklayın");

        JPanel rightBottom = new JPanel();
        rightBottom.setOpaque(false);
        rightBottom.setLayout(new BoxLayout(rightBottom, BoxLayout.Y_AXIS));

        galleryPreviewMetaLabel = new JLabel("Henüz görsel eklenmedi.");
        galleryPreviewMetaLabel.setFont(LunenTheme.FONT_SMALL_BOLD);
        galleryPreviewMetaLabel.setForeground(LunenTheme.ACCENT);
        galleryPreviewMetaLabel.setAlignmentX(Component.LEFT_ALIGNMENT);

        JPanel guide = createInfoTile(
                "Galeri Kullanım İpuçları",
                "• #1 numaralı görsel ana sayfa ve katalogda kapak fotoğrafı olur.\n"
                        + "• Aynı rengin farklı açılarını topluca yükleyebilirsiniz.\n"
                        + "• 4. adımda her varyanta buradan 1 veya daha fazla fotoğraf bağlayabilirsiniz."
        );

        rightBottom.add(galleryPreviewMetaLabel);
        rightBottom.add(Box.createVerticalStrut(8));
        rightBottom.add(guide);

        rightCard.add(prevTitle, BorderLayout.NORTH);
        rightCard.add(galleryPreviewCanvas, BorderLayout.CENTER);
        rightCard.add(rightBottom, BorderLayout.SOUTH);

        addWeightedChildren(panel, leftCard, rightCard, 0.60, 0.40, 14);
        return panel;
    }

    private void onVariantGalleryChanged() {
        if (syncingGallery) return;
        Set<String> validPaths = new HashSet<>(variantGalleryDropZone.getImagePaths());
        for (DraftVariant dv : draftVariants) {
            dv.imagePaths.removeIf(p -> !validPaths.contains(p));
        }
        editingSelectedImagePaths.removeIf(p -> !validPaths.contains(p));
        rebuildGalleryOverviewCards();
        rebuildVariantImagePicker();
        rebuildVariantTable();
    }

    private void applyReorderedGalleryPaths(List<String> nextPaths, int nextPreviewIdx) {
        syncingGallery = true;
        try {
            variantGalleryDropZone.setImagePaths(nextPaths);
        } finally {
            syncingGallery = false;
        }
        previewGalleryIndex = nextPaths.isEmpty() ? 0 : Math.max(0, Math.min(nextPreviewIdx, nextPaths.size() - 1));
        onVariantGalleryChanged();
    }

    private void rebuildGalleryOverviewCards() {
        if (galleryCardsPanel == null) return;
        galleryCardsPanel.removeAll();
        List<String> paths = variantGalleryDropZone.getImagePaths();
        boolean canEdit = hasManagePermission();
        galleryCountBadge.setText(paths.size() + " Görsel");

        if (paths.isEmpty()) {
            previewGalleryIndex = 0;
            JLabel empty = new JLabel("Henüz görsel yüklenmedi. Yukarıdaki alandan toplu seçebilir veya sürükleyebilirsiniz.");
            empty.setFont(LunenTheme.FONT_SMALL);
            empty.setForeground(LunenTheme.TEXT_MUTED);
            empty.setBorder(BorderFactory.createEmptyBorder(14, 12, 14, 12));
            galleryCardsPanel.add(empty);
            galleryPreviewCanvas.setImage(null, "Önizlemek için soldan fotoğraf yükleyin");
            galleryPreviewMetaLabel.setText("Henüz görsel eklenmedi.");
        } else {
            if (previewGalleryIndex < 0 || previewGalleryIndex >= paths.size()) previewGalleryIndex = 0;

            for (int i = 0; i < paths.size(); i++) {
                final int idx = i;
                String path = paths.get(i);
                boolean selected = (i == previewGalleryIndex);

                LunenComponents.RoundedPanel card = new LunenComponents.RoundedPanel(
                        new BorderLayout(0, 4), 10,
                        selected ? new Color(0xF5, 0xF3, 0xFF) : Color.WHITE,
                        selected ? LunenTheme.ACCENT : LunenTheme.BORDER_STRONG
                );
                card.setBorder(BorderFactory.createEmptyBorder(6, 6, 6, 6));
                card.setPreferredSize(new Dimension(132, 144));
                card.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

                JLabel badge = new JLabel(i == 0 ? "#1 KAPAK" : ("Görsel #" + (i + 1)), SwingConstants.CENTER);
                badge.setFont(LunenTheme.FONT_SMALL_BOLD);
                badge.setForeground(i == 0 ? LunenTheme.ACCENT : LunenTheme.TEXT_PRIMARY);

                PickerThumbCanvas thumb = new PickerThumbCanvas(LunenComponents.loadImage(path), String.valueOf(i + 1));

                JPanel controls = new JPanel(new FlowLayout(FlowLayout.CENTER, 3, 0));
                controls.setOpaque(false);

                JButton leftBtn = createTinyActionButton("<");
                leftBtn.setEnabled(canEdit && i > 0);
                leftBtn.addActionListener(e -> {
                    List<String> copy = new ArrayList<>(variantGalleryDropZone.getImagePaths());
                    Collections.swap(copy, idx, idx - 1);
                    applyReorderedGalleryPaths(copy, idx - 1);
                });

                JButton coverBtn = createTinyActionButton("Kapak");
                coverBtn.setEnabled(canEdit && i > 0);
                coverBtn.addActionListener(e -> {
                    List<String> copy = new ArrayList<>(variantGalleryDropZone.getImagePaths());
                    copy.add(0, copy.remove(idx));
                    applyReorderedGalleryPaths(copy, 0);
                });

                JButton rightBtn = createTinyActionButton(">");
                rightBtn.setEnabled(canEdit && i < paths.size() - 1);
                rightBtn.addActionListener(e -> {
                    List<String> copy = new ArrayList<>(variantGalleryDropZone.getImagePaths());
                    Collections.swap(copy, idx, idx + 1);
                    applyReorderedGalleryPaths(copy, idx + 1);
                });

                JButton delBtn = createTinyActionButton("X");
                delBtn.setForeground(LunenTheme.DANGER);
                delBtn.setEnabled(canEdit);
                delBtn.addActionListener(e -> {
                    List<String> copy = new ArrayList<>(variantGalleryDropZone.getImagePaths());
                    copy.remove(idx);
                    applyReorderedGalleryPaths(copy, Math.max(0, idx - 1));
                });

                controls.add(leftBtn);
                controls.add(coverBtn);
                controls.add(rightBtn);
                controls.add(delBtn);

                MouseAdapter pick = new MouseAdapter() {
                    @Override public void mouseClicked(MouseEvent e) {
                        previewGalleryIndex = idx;
                        rebuildGalleryOverviewCards();
                    }
                };
                card.addMouseListener(pick);
                badge.addMouseListener(pick);
                thumb.addMouseListener(pick);

                card.add(badge, BorderLayout.NORTH);
                card.add(thumb, BorderLayout.CENTER);
                card.add(controls, BorderLayout.SOUTH);
                galleryCardsPanel.add(card);
            }

            galleryPreviewCanvas.setImage(LunenComponents.loadImage(paths.get(previewGalleryIndex)), "Görsel #" + (previewGalleryIndex + 1));
            galleryPreviewMetaLabel.setText(
                    (previewGalleryIndex == 0 ? "Kapak Görseli (#1" : ("Önizlenen: Görsel #" + (previewGalleryIndex + 1)))
                            + " / " + paths.size() + ")"
            );
        }
        galleryCardsPanel.revalidate();
        galleryCardsPanel.repaint();
    }

    private JPanel buildGroupsStepPanel() {
        JPanel panel = createWeightedSplit();

        // Sol sütun
        JPanel leftCard = createBorderSubBox();
        JPanel leftTop = new JPanel();
        leftTop.setOpaque(false);
        leftTop.setLayout(new BoxLayout(leftTop, BoxLayout.Y_AXIS));

        JLabel title = new JLabel("1) Seçenek Grupları ve Kademeli Sıra");
        title.setFont(LunenTheme.FONT_H3);
        title.setForeground(LunenTheme.TEXT_PRIMARY);
        title.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel hint = new JLabel("Yukarıdan aşağıya sıra, mağazadaki kademeli filtreleme sırasını belirler.");
        hint.setFont(LunenTheme.FONT_SMALL);
        hint.setForeground(LunenTheme.TEXT_SECONDARY);
        hint.setAlignmentX(Component.LEFT_ALIGNMENT);

        JPanel addGroupRow = new JPanel(new BorderLayout(8, 0));
        addGroupRow.setOpaque(false);
        addGroupRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        addGroupRow.add(newGroupNameField, BorderLayout.CENTER);
        addGroupRow.add(addGroupBtn, BorderLayout.EAST);

        ResponsiveWrapPanel templates = new ResponsiveWrapPanel(FlowLayout.LEFT, 6, 6);
        templates.setOpaque(false);
        templates.setAlignmentX(Component.LEFT_ALIGNMENT);
        for (String tmpl : QUICK_GROUP_TEMPLATES) {
            JButton btn = createCompactTagButton("+ " + tmpl);
            btn.addActionListener(e -> addOptionGroupByName(tmpl));
            templates.add(btn);
        }

        leftTop.add(title);
        leftTop.add(Box.createVerticalStrut(4));
        leftTop.add(hint);
        leftTop.add(Box.createVerticalStrut(10));
        leftTop.add(addGroupRow);
        leftTop.add(Box.createVerticalStrut(8));
        leftTop.add(createFieldLabel("Hızlı Grup Şablonları:"));
        leftTop.add(Box.createVerticalStrut(4));
        leftTop.add(templates);
        leftTop.add(Box.createVerticalStrut(10));
        leftTop.add(createFieldLabel("Tanımlı Gruplar:"));

        groupListPanel = new JPanel();
        groupListPanel.setOpaque(false);
        groupListPanel.setLayout(new BoxLayout(groupListPanel, BoxLayout.Y_AXIS));
        groupListPanel.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));

        JScrollPane groupScroll = new JScrollPane(groupListPanel);
        groupScroll.setBorder(BorderFactory.createLineBorder(LunenTheme.BORDER, 1, true));
        groupScroll.getViewport().setBackground(Color.WHITE);
        installSmartWheelForwarding(groupScroll);

        leftCard.add(leftTop, BorderLayout.NORTH);
        leftCard.add(groupScroll, BorderLayout.CENTER);

        // Sağ sütun: Üstte değer girişi, altta canlı mağaza önizlemesi
        JPanel rightCol = new JPanel(new GridLayout(2, 1, 0, 12));
        rightCol.setOpaque(false);

        JPanel valuesCard = createBorderSubBox();
        JPanel valuesTop = new JPanel();
        valuesTop.setOpaque(false);
        valuesTop.setLayout(new BoxLayout(valuesTop, BoxLayout.Y_AXIS));

        JLabel commaTip = new JLabel("İpucu: Virgülle ayırarak toplu değer ekleyebilirsiniz (Örn: Siyah, Beyaz, Kırmızı).");
        commaTip.setFont(LunenTheme.FONT_SMALL);
        commaTip.setForeground(LunenTheme.TEXT_SECONDARY);
        commaTip.setAlignmentX(Component.LEFT_ALIGNMENT);

        JPanel addValRow = new JPanel(new BorderLayout(8, 0));
        addValRow.setOpaque(false);
        addValRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        addValRow.add(newGroupValueField, BorderLayout.CENTER);
        addValRow.add(addGroupValueBtn, BorderLayout.EAST);

        valuesTop.add(selectedGroupHeaderLabel);
        valuesTop.add(Box.createVerticalStrut(4));
        valuesTop.add(commaTip);
        valuesTop.add(Box.createVerticalStrut(8));
        valuesTop.add(addValRow);

        JScrollPane valScroll = new JScrollPane(groupValuesChipsPanel);
        valScroll.setBorder(BorderFactory.createLineBorder(LunenTheme.BORDER, 1, true));
        valScroll.getViewport().setBackground(Color.WHITE);
        valScroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        installSmartWheelForwarding(valScroll);

        valuesCard.add(valuesTop, BorderLayout.NORTH);
        valuesCard.add(valScroll, BorderLayout.CENTER);

        JPanel previewCard = createBorderSubBox();
        JPanel prevHeader = new JPanel(new BorderLayout(8, 0));
        prevHeader.setOpaque(false);

        JLabel prevTitle = new JLabel("Canlı Mağaza Seçenek Önizlemesi");
        prevTitle.setFont(LunenTheme.FONT_H3);
        prevTitle.setForeground(LunenTheme.TEXT_PRIMARY);
        groupCombinationStatsLabel = createInfoPill("0 Grup · Maks. 0 Kombinasyon", Color.WHITE, LunenTheme.ACCENT);

        prevHeader.add(prevTitle, BorderLayout.WEST);
        prevHeader.add(groupCombinationStatsLabel, BorderLayout.EAST);

        liveStorefrontOptionPreviewPanel = new JPanel();
        liveStorefrontOptionPreviewPanel.setOpaque(false);
        liveStorefrontOptionPreviewPanel.setLayout(new BoxLayout(liveStorefrontOptionPreviewPanel, BoxLayout.Y_AXIS));
        liveStorefrontOptionPreviewPanel.setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));

        JScrollPane prevScroll = new JScrollPane(liveStorefrontOptionPreviewPanel);
        prevScroll.setBorder(BorderFactory.createLineBorder(LunenTheme.BORDER, 1, true));
        prevScroll.getViewport().setBackground(Color.WHITE);
        installSmartWheelForwarding(prevScroll);

        previewCard.add(prevHeader, BorderLayout.NORTH);
        previewCard.add(prevScroll, BorderLayout.CENTER);

        rightCol.add(valuesCard);
        rightCol.add(previewCard);

        addWeightedChildren(panel, leftCard, rightCol, 0.45, 0.55, 14);
        return panel;
    }

    private void addOptionGroupByName(String rawName) {
        if (!hasManagePermission()) return;
        String name = rawName != null ? rawName.trim() : "";
        if (name.isEmpty()) return;
        for (DraftOptionGroup g : draftOptionGroups) {
            if (g.name.equalsIgnoreCase(name)) {
                showFormStatus("'" + name + "' seçenek grubu zaten mevcut.", true);
                return;
            }
        }
        draftOptionGroups.add(new DraftOptionGroup(0, name));
        selectedGroupIndex = draftOptionGroups.size() - 1;
        newGroupNameField.setText("");
        rebuildGroupListPanel();
        rebuildSelectedGroupValuesUI();
        rebuildLiveStorefrontOptionPreview();
        rebuildManualOptionSelectors();
        newGroupValueField.requestFocusInWindow();
    }

    private void moveOptionGroup(int idx, int delta) {
        int target = idx + delta;
        if (idx < 0 || target < 0 || target >= draftOptionGroups.size()) return;
        Collections.swap(draftOptionGroups, idx, target);
        selectedGroupIndex = target;
        for (DraftVariant dv : draftVariants) {
            Map<String, String> reordered = new LinkedHashMap<>();
            for (DraftOptionGroup g : draftOptionGroups) {
                if (dv.options.containsKey(g.name)) reordered.put(g.name, dv.options.get(g.name));
            }
            dv.options = reordered;
        }
        rebuildGroupListPanel();
        rebuildSelectedGroupValuesUI();
        rebuildLiveStorefrontOptionPreview();
        rebuildManualOptionSelectors();
        rebuildVariantTable();
    }

    private void handleAddOptionValue() {
        if (selectedGroupIndex < 0 || selectedGroupIndex >= draftOptionGroups.size()) return;
        DraftOptionGroup grp = draftOptionGroups.get(selectedGroupIndex);
        String raw = newGroupValueField.getText().trim();
        if (raw.isEmpty()) return;

        int added = 0;
        for (String part : raw.split("[,;]")) {
            String val = part.trim();
            if (val.isEmpty()) continue;
            boolean exists = grp.values.stream().anyMatch(v -> v.equalsIgnoreCase(val));
            if (!exists) {
                grp.values.add(val);
                added++;
            }
        }
        newGroupValueField.setText("");
        if (added == 0) {
            showFormStatus("Girilen değerler bu grupta zaten mevcut.", true);
            return;
        }
        rebuildGroupChips();
        rebuildGroupListPanel();
        rebuildSelectedGroupValuesUI();
        rebuildLiveStorefrontOptionPreview();
        rebuildManualOptionSelectors();
    }

    private void rebuildGroupListPanel() {
        if (groupListPanel == null) return;
        groupListPanel.removeAll();
        boolean canManage = hasManagePermission();

        if (draftOptionGroups.isEmpty()) {
            JLabel empty = new JLabel("Henüz grup yok. Yukarıdan yazarak veya şablonlara tıklayarak ekleyin.");
            empty.setFont(LunenTheme.FONT_SMALL);
            empty.setForeground(LunenTheme.TEXT_MUTED);
            groupListPanel.add(empty);
        } else {
            for (int i = 0; i < draftOptionGroups.size(); i++) {
                final int idx = i;
                DraftOptionGroup grp = draftOptionGroups.get(i);
                boolean selected = (i == selectedGroupIndex);
                if (i > 0) groupListPanel.add(Box.createVerticalStrut(6));

                LunenComponents.RoundedPanel rowCard = new LunenComponents.RoundedPanel(
                        new BorderLayout(8, 0), 10,
                        selected ? new Color(0xF5, 0xF3, 0xFF) : LunenTheme.BG_SUBTLE,
                        selected ? LunenTheme.ACCENT : LunenTheme.BORDER
                );
                rowCard.setBorder(BorderFactory.createEmptyBorder(8, 10, 8, 8));
                rowCard.setMaximumSize(new Dimension(Integer.MAX_VALUE, 54));
                rowCard.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

                JPanel info = new JPanel(new BorderLayout(0, 2));
                info.setOpaque(false);
                JLabel nameLbl = new JLabel((i + 1) + ". " + grp.name);
                nameLbl.setFont(LunenTheme.FONT_BODY_BOLD);
                nameLbl.setForeground(selected ? LunenTheme.ACCENT : LunenTheme.TEXT_PRIMARY);

                String sub = grp.values.isEmpty() ? "Değer bekleniyor" : (grp.values.size() + " değer: " + String.join(", ", grp.values));
                JLabel subLbl = new JLabel(sub.length() > 44 ? sub.substring(0, 42) + "..." : sub);
                subLbl.setFont(LunenTheme.FONT_SMALL);
                subLbl.setForeground(LunenTheme.TEXT_SECONDARY);
                info.add(nameLbl, BorderLayout.NORTH);
                info.add(subLbl, BorderLayout.SOUTH);

                JPanel btns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 4, 0));
                btns.setOpaque(false);

                JButton up = createTinyActionButton("Yukarı");
                up.setEnabled(canManage && i > 0);
                up.addActionListener(e -> moveOptionGroup(idx, -1));

                JButton down = createTinyActionButton("Aşağı");
                down.setEnabled(canManage && i < draftOptionGroups.size() - 1);
                down.addActionListener(e -> moveOptionGroup(idx, 1));

                JButton del = createTinyActionButton("Kaldır");
                del.setForeground(LunenTheme.DANGER);
                del.setEnabled(canManage);
                del.addActionListener(e -> {
                    removeOptionGroup(idx);
                    rebuildGroupListPanel();
                    rebuildLiveStorefrontOptionPreview();
                });

                btns.add(up);
                btns.add(down);
                btns.add(del);

                MouseAdapter selClick = new MouseAdapter() {
                    @Override public void mouseClicked(MouseEvent e) {
                        selectedGroupIndex = idx;
                        rebuildGroupListPanel();
                        rebuildSelectedGroupValuesUI();
                        newGroupValueField.requestFocusInWindow();
                    }
                };
                rowCard.addMouseListener(selClick);
                info.addMouseListener(selClick);
                nameLbl.addMouseListener(selClick);
                subLbl.addMouseListener(selClick);

                rowCard.add(info, BorderLayout.CENTER);
                rowCard.add(btns, BorderLayout.EAST);
                groupListPanel.add(rowCard);
            }
        }
        groupListPanel.revalidate();
        groupListPanel.repaint();
    }

    private void rebuildLiveStorefrontOptionPreview() {
        if (liveStorefrontOptionPreviewPanel == null) return;
        liveStorefrontOptionPreviewPanel.removeAll();

        long maxCombos = draftOptionGroups.isEmpty() ? 0 : 1;
        for (DraftOptionGroup g : draftOptionGroups) {
            if (g.values.isEmpty()) { maxCombos = 0; break; }
            maxCombos = Math.min(9999L, maxCombos * g.values.size());
        }
        groupCombinationStatsLabel.setText(draftOptionGroups.size() + " Grup · Maks. " + maxCombos + " Kombinasyon");

        if (draftOptionGroups.isEmpty()) {
            JLabel empty = new JLabel("Eklediğiniz gruplar mağaza ürün detayında görüneceği biçimde burada önizlenir.");
            empty.setFont(LunenTheme.FONT_SMALL);
            empty.setForeground(LunenTheme.TEXT_MUTED);
            liveStorefrontOptionPreviewPanel.add(empty);
        } else {
            for (int i = 0; i < draftOptionGroups.size(); i++) {
                DraftOptionGroup g = draftOptionGroups.get(i);
                if (i > 0) liveStorefrontOptionPreviewPanel.add(Box.createVerticalStrut(8));

                JLabel hdr = new JLabel(g.name + ": " + (g.values.isEmpty() ? "-" : g.values.get(0)));
                hdr.setFont(LunenTheme.FONT_SMALL_BOLD);
                hdr.setForeground(LunenTheme.TEXT_PRIMARY);
                hdr.setAlignmentX(Component.LEFT_ALIGNMENT);
                liveStorefrontOptionPreviewPanel.add(hdr);
                liveStorefrontOptionPreviewPanel.add(Box.createVerticalStrut(4));

                ResponsiveWrapPanel row = new ResponsiveWrapPanel(FlowLayout.LEFT, 6, 6);
                row.setOpaque(false);
                row.setAlignmentX(Component.LEFT_ALIGNMENT);
                for (int j = 0; j < g.values.size(); j++) {
                    boolean first = (j == 0);
                    JLabel pill = new JLabel(g.values.get(j));
                    pill.setOpaque(true);
                    pill.setFont(LunenTheme.FONT_SMALL_BOLD);
                    pill.setBackground(first ? LunenTheme.PRIMARY : Color.WHITE);
                    pill.setForeground(first ? Color.WHITE : LunenTheme.TEXT_PRIMARY);
                    pill.setBorder(BorderFactory.createCompoundBorder(
                            BorderFactory.createLineBorder(first ? LunenTheme.PRIMARY : LunenTheme.BORDER_STRONG, 1, true),
                            BorderFactory.createEmptyBorder(3, 10, 3, 10)
                    ));
                    row.add(pill);
                }
                liveStorefrontOptionPreviewPanel.add(row);
            }
        }
        liveStorefrontOptionPreviewPanel.revalidate();
        liveStorefrontOptionPreviewPanel.repaint();
    }

    private JPanel buildVariantsStepPanel() {
        JPanel panel = new JPanel(new BorderLayout(0, 12));
        panel.setOpaque(false);

        // Üst kart: CENTER'da esneyen kombinasyon tablosu
        JPanel tableCard = createBorderSubBox();
        JPanel headerStack = new JPanel();
        headerStack.setOpaque(false);
        headerStack.setLayout(new BoxLayout(headerStack, BoxLayout.Y_AXIS));

        JPanel titleRow = new JPanel(new BorderLayout(10, 0));
        titleRow.setOpaque(false);
        titleRow.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel heading = new JLabel("Varyant Kombinasyonları — Fiyat, Stok ve Bağlı Görseller");
        heading.setFont(LunenTheme.FONT_H3);
        heading.setForeground(LunenTheme.TEXT_PRIMARY);
        variantSummaryPill = createInfoPill("0 Kombinasyon · Toplam 0 Stok", Color.WHITE, LunenTheme.TEXT_SECONDARY);
        titleRow.add(heading, BorderLayout.WEST);
        titleRow.add(variantSummaryPill, BorderLayout.EAST);

        JLabel hint = new JLabel("Ctrl/Shift ile birden fazla satır seçerek fiyat, stok, durum ve görselleri toplu güncelleyebilirsiniz.");
        hint.setFont(LunenTheme.FONT_SMALL);
        hint.setForeground(LunenTheme.TEXT_SECONDARY);
        hint.setAlignmentX(Component.LEFT_ALIGNMENT);

        JPanel toolBar = new JPanel(new BorderLayout(10, 0));
        toolBar.setOpaque(false);
        toolBar.setAlignmentX(Component.LEFT_ALIGNMENT);

        JPanel leftGen = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        leftGen.setOpaque(false);
        leftGen.add(bulkDefaultPriceField);
        leftGen.add(bulkDefaultStockField);
        leftGen.add(generateCombosBtn);

        JPanel rightSel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        rightSel.setOpaque(false);
        JButton selAllBtn = LunenComponents.createSecondaryButton("Tümünü Seç");
        selAllBtn.addActionListener(e -> {
            if (variantTable.getRowCount() > 0) variantTable.setRowSelectionInterval(0, variantTable.getRowCount() - 1);
        });
        JButton clrSelBtn = LunenComponents.createSecondaryButton("Seçimi Temizle");
        clrSelBtn.addActionListener(e -> clearDraftVariantEditor());
        rightSel.add(selAllBtn);
        rightSel.add(clrSelBtn);

        toolBar.add(leftGen, BorderLayout.WEST);
        toolBar.add(rightSel, BorderLayout.EAST);

        headerStack.add(titleRow);
        headerStack.add(Box.createVerticalStrut(3));
        headerStack.add(hint);
        headerStack.add(Box.createVerticalStrut(8));
        headerStack.add(toolBar);

        variantTable.setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);
        variantTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) onDraftVariantSelectionChanged();
        });

        JScrollPane tableScroll = new JScrollPane(variantTable);
        tableScroll.setColumnHeaderView(variantTable.getTableHeader());
        tableScroll.setBorder(BorderFactory.createLineBorder(LunenTheme.BORDER));
        tableScroll.getViewport().setBackground(LunenTheme.BG_CARD);
        installSmartWheelForwarding(tableScroll);

        tableCard.add(headerStack, BorderLayout.NORTH);
        tableCard.add(tableScroll, BorderLayout.CENTER);

        // Tekli Editör
        JPanel singleEditor = createSubBox();
        JPanel detailGrid = new JPanel(new GridLayout(1, 3, 10, 0));
        detailGrid.setOpaque(false);
        detailGrid.setAlignmentX(Component.LEFT_ALIGNMENT);
        detailGrid.setMaximumSize(new Dimension(Integer.MAX_VALUE, 64));
        detailGrid.add(wrapField("Görünen Ad (Opsiyonel)", varDisplayNameField));
        detailGrid.add(wrapField("Fiyat (TL) *", varPriceField));
        detailGrid.add(wrapField("Stok Adedi *", varStockField));

        ResponsiveWrapPanel actionRow = new ResponsiveWrapPanel(FlowLayout.LEFT, 8, 6);
        actionRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        actionRow.add(varActiveCheck);
        actionRow.add(varStockMinusBtn);
        actionRow.add(varStockPlusBtn);
        actionRow.add(varSaveRowBtn);
        actionRow.add(varNewRowBtn);
        actionRow.add(varRemoveRowBtn);

        singleEditor.add(manualOptionSelectorsPanel);
        singleEditor.add(Box.createVerticalStrut(8));
        singleEditor.add(detailGrid);
        singleEditor.add(Box.createVerticalStrut(10));
        singleEditor.add(actionRow);

        // Toplu Editör (2+ satır seçilince otomatik açılır)
        JPanel bulkEditor = new JPanel();
        bulkEditor.setOpaque(true);
        bulkEditor.setBackground(new Color(0xF5, 0xF3, 0xFF));
        bulkEditor.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(LunenTheme.ACCENT, 1, true),
                BorderFactory.createEmptyBorder(12, 14, 12, 14)
        ));
        bulkEditor.setLayout(new BoxLayout(bulkEditor, BoxLayout.Y_AXIS));

        bulkModeTitleLabel = new JLabel("Toplu Düzenleme Modu");
        bulkModeTitleLabel.setFont(LunenTheme.FONT_BODY_BOLD);
        bulkModeTitleLabel.setForeground(LunenTheme.ACCENT);
        bulkModeTitleLabel.setAlignmentX(Component.LEFT_ALIGNMENT);

        ResponsiveWrapPanel quickRow = new ResponsiveWrapPanel(FlowLayout.LEFT, 6, 6);
        quickRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        quickRow.add(createFieldLabel("Toplu Stok:"));
        for (int delta : new int[]{-10, -5, -1, 1, 5, 10}) {
            JButton dBtn = LunenComponents.createSecondaryButton((delta > 0 ? "+" : "") + delta);
            dBtn.addActionListener(e -> handleBulkAdjustDraftStock(delta));
            quickRow.add(dBtn);
        }

        JPanel bulkGrid = new JPanel(new GridLayout(1, 3, 10, 0));
        bulkGrid.setOpaque(false);
        bulkGrid.setAlignmentX(Component.LEFT_ALIGNMENT);
        bulkGrid.setMaximumSize(new Dimension(Integer.MAX_VALUE, 64));
        bulkEditPriceField = createInput("Boş = koru");
        bulkEditStockField = createInput("Boş = koru");
        bulkEditStatusCombo = new JComboBox<>(new String[]{"Değiştirme", "Aktif Yap", "Pasif Yap"});
        bulkEditStatusCombo.setFont(LunenTheme.FONT_BODY);
        bulkGrid.add(wrapField("Toplu Fiyat (TL)", bulkEditPriceField));
        bulkGrid.add(wrapField("Toplu Stok", bulkEditStockField));
        bulkGrid.add(wrapField("Durum", bulkEditStatusCombo));

        bulkApplyImagesCheck = new JCheckBox("Sağdaki seçili görselleri de toplu ata", false);
        bulkApplyImagesCheck.setOpaque(false);
        bulkApplyImagesCheck.setFont(LunenTheme.FONT_SMALL_BOLD);
        bulkApplyImagesCheck.setAlignmentX(Component.LEFT_ALIGNMENT);

        ResponsiveWrapPanel bulkBtns = new ResponsiveWrapPanel(FlowLayout.LEFT, 8, 6);
        bulkBtns.setAlignmentX(Component.LEFT_ALIGNMENT);
        bulkApplyChangesBtn = LunenComponents.createPrimaryButton("Seçili Satırlara Uygula");
        bulkApplyChangesBtn.addActionListener(e -> handleBulkApplyDraftVariants());
        bulkDeleteRowsBtn = LunenComponents.createDangerButton("Seçilileri Sil");
        bulkDeleteRowsBtn.addActionListener(e -> handleRemoveSelectedDraftVariantRows());
        bulkBtns.add(bulkApplyChangesBtn);
        bulkBtns.add(bulkDeleteRowsBtn);

        bulkEditor.add(bulkModeTitleLabel);
        bulkEditor.add(Box.createVerticalStrut(6));
        bulkEditor.add(quickRow);
        bulkEditor.add(Box.createVerticalStrut(6));
        bulkEditor.add(bulkGrid);
        bulkEditor.add(Box.createVerticalStrut(6));
        bulkEditor.add(bulkApplyImagesCheck);
        bulkEditor.add(Box.createVerticalStrut(8));
        bulkEditor.add(bulkBtns);

        variantEditorHost.setOpaque(false);
        variantEditorHost.add(singleEditor, EDITOR_SINGLE);
        variantEditorHost.add(bulkEditor, EDITOR_BULK);

        // Sağ kart: Kaydırılabilir Çoklu Görsel Seçici
        JPanel pickerBox = createBorderSubBox();
        JPanel pickerHeader = new JPanel(new BorderLayout(0, 4));
        pickerHeader.setOpaque(false);

        JPanel pickerTopRow = new JPanel(new BorderLayout(8, 0));
        pickerTopRow.setOpaque(false);
        JLabel pickerTitle = new JLabel("Bağlı Görseller");
        pickerTitle.setFont(LunenTheme.FONT_BODY_BOLD);
        pickerTitle.setForeground(LunenTheme.TEXT_PRIMARY);

        JPanel pickerBtns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 4, 0));
        pickerBtns.setOpaque(false);
        pickerBtns.add(varSelectAllImagesBtn);
        pickerBtns.add(varClearImagesBtn);

        pickerTopRow.add(pickerTitle, BorderLayout.WEST);
        pickerTopRow.add(pickerBtns, BorderLayout.EAST);

        varImageSelectionSummaryLabel.setFont(LunenTheme.FONT_SMALL);
        varImageSelectionSummaryLabel.setForeground(LunenTheme.TEXT_SECONDARY);

        pickerHeader.add(pickerTopRow, BorderLayout.NORTH);
        pickerHeader.add(varImageSelectionSummaryLabel, BorderLayout.SOUTH);

        JScrollPane pickerScroll = new JScrollPane(varImagePickerPanel);
        pickerScroll.setBorder(BorderFactory.createLineBorder(LunenTheme.BORDER, 1, true));
        pickerScroll.getViewport().setBackground(Color.WHITE);
        pickerScroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        installSmartWheelForwarding(pickerScroll);

        pickerBox.add(pickerHeader, BorderLayout.NORTH);
        pickerBox.add(pickerScroll, BorderLayout.CENTER);

        // Alt 2 sütun: Sol %54 Tekli / Toplu Editör | Sağ %46 Çoklu Görsel Seçici (Saran satırlara göre dinamik yükseklik)
        JPanel bottomSplit = new JPanel(null) {
            private int resolveAvailWidth() {
                int w = getWidth();
                if (w <= 0 && getParent() != null) {
                    w = getParent().getWidth();
                }
                return w > 0 ? w : 1040;
            }

            private int computeActiveEditorHeight(int leftW) {
                JPanel activeCard = bulkEditor.isVisible() && !singleEditor.isVisible() ? bulkEditor : singleEditor;
                Insets cardIn = activeCard.getInsets();
                int innerW = Math.max(180, leftW - cardIn.left - cardIn.right);
                if (activeCard == singleEditor) {
                    manualOptionSelectorsPanel.setSize(innerW, Math.max(1, manualOptionSelectorsPanel.getHeight()));
                    actionRow.setSize(innerW, Math.max(1, actionRow.getHeight()));
                } else {
                    quickRow.setSize(innerW, Math.max(1, quickRow.getHeight()));
                    bulkBtns.setSize(innerW, Math.max(1, bulkBtns.getHeight()));
                }
                activeCard.setSize(leftW, Math.max(1, activeCard.getHeight()));
                return Math.max(255, activeCard.getPreferredSize().height);
            }

            @Override
            public Dimension getPreferredSize() {
                int availW = resolveAvailWidth();
                int gap = 14;
                int leftW = Math.max(240, (int) Math.round((availW - gap) * 0.54));
                return new Dimension(600, computeActiveEditorHeight(leftW));
            }

            @Override
            public void doLayout() {
                int availW = getWidth();
                int availH = getHeight();
                if (availW <= 0 || availH <= 0) return;
                int gap = 14;
                int leftW = Math.max(200, (int) Math.round((availW - gap) * 0.54));
                int rightW = Math.max(160, availW - gap - leftW);
                variantEditorHost.setBounds(0, 0, leftW, availH);
                variantEditorHost.doLayout();
                pickerBox.setBounds(leftW + gap, 0, rightW, availH);
                pickerBox.doLayout();
            }
        };
        bottomSplit.setOpaque(false);
        bottomSplit.add(variantEditorHost);
        bottomSplit.add(pickerBox);

        panel.addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                bottomSplit.revalidate();
                panel.revalidate();
            }
        });

        panel.add(tableCard, BorderLayout.CENTER);
        panel.add(bottomSplit, BorderLayout.SOUTH);
        return panel;
    }

    // =========================================================================
    // DIŞ API & KATALOG YÖNETİMİ
    // =========================================================================

    public void refreshData() {
        applyRoleRestrictions();
        try {
            loadCategories();
            reloadCatalogProductsAndStocks();
            applyProductFilter();
            updateCatalogSelectionState();
            rootCards.show(rootHost, VIEW_CATALOG);
        } catch (RuntimeException ex) {
            setCatalogStatus("Ürünler yüklenemedi: " + ex.getMessage(), true);
        }
    }

    public void setOnProductDataChanged(Runnable onProductDataChanged) {
        this.onProductDataChanged = onProductDataChanged;
    }

    private void reloadCatalogProductsAndStocks() {
        allProducts = productDAO.getAllProducts(false);
        stockSummaryByProductId.clear();
        for (Product p : allProducts) {
            List<ProductVariant> variants = productDAO.getVariantsByProductId(p.getId(), false);
            int total = 0;
            int critical = 0;
            int out = 0;
            for (ProductVariant v : variants) {
                int s = Math.max(0, v.getStock());
                total += s;
                if (v.isActive()) {
                    if (s == 0) out++;
                    else if (s < 10) critical++;
                }
            }
            stockSummaryByProductId.put(p.getId(), new StockSummary(total, variants.size(), critical, out));
        }
    }

    private void loadCategories() {
        updatingFilterControls = true;
        try {
            CategoryFilterItem prev = (CategoryFilterItem) categoryFilterCombo.getSelectedItem();
            Integer prevId = prev != null ? prev.categoryId : null;

            allCategories = categoryDAO.getAllCategories();

            DefaultComboBoxModel<CategoryFilterItem> filterModel = new DefaultComboBoxModel<>();
            filterModel.addElement(new CategoryFilterItem(null, "Tüm Kategoriler"));
            CategoryFilterItem toSelect = filterModel.getElementAt(0);

            DefaultComboBoxModel<Category> formModel = new DefaultComboBoxModel<>();
            for (Category c : allCategories) {
                CategoryFilterItem item = new CategoryFilterItem(c.getId(), c.getName());
                filterModel.addElement(item);
                if (prevId != null && prevId.equals(c.getId())) {
                    toSelect = item;
                }
                formModel.addElement(c);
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
            boolean matchesCat = filterCatId == null || p.getCategoryId() == filterCatId;

            if (matchesQuery && matchesCat) {
                displayedProducts.add(p);
                StockSummary summary = stockSummaryByProductId.getOrDefault(
                        p.getId(), new StockSummary(0, 0, 0, 0)
                );
                productTableModel.addRow(new Object[]{
                        p.getId(),
                        brand,
                        name,
                        catName,
                        p.getMinPrice() > 0 ? LunenTheme.formatPrice(p.getMinPrice()) : "-",
                        summary,
                        p.isActive() ? "Aktif" : "Pasif"
                });
            }
        }

        countTitleLabel.setText(displayedProducts.size() == allProducts.size()
                ? "Ürün & Stok Kataloğu (" + allProducts.size() + ")"
                : "Ürün & Stok Kataloğu (" + displayedProducts.size() + " / " + allProducts.size() + ")");
        updateCatalogSelectionState();
    }

    private void updateCatalogSelectionState() {
        int viewRow = productTable.getSelectedRow();
        if (viewRow >= 0) {
            int modelRow = productTable.convertRowIndexToModel(viewRow);
            selectedCatalogProduct = (modelRow >= 0 && modelRow < displayedProducts.size())
                    ? displayedProducts.get(modelRow)
                    : null;
        } else {
            selectedCatalogProduct = null;
        }

        boolean hasSel = selectedCatalogProduct != null;
        boolean canManage = hasManagePermission();
        stockManageButton.setEnabled(hasSel && canManage);
        editProductButton.setEnabled(hasSel && canManage);
        toggleActiveButton.setEnabled(hasSel && canManage);
        toggleActiveButton.setText(!hasSel
                ? "Pasife Al / Aktif Et"
                : (selectedCatalogProduct.isActive() ? "Pasife Al" : "Aktif Et"));
    }

    // =========================================================================
    // GÖRÜNÜM 2: BAĞIMSIZ STOK & FİYAT YÖNETİMİ (ÇOKLU SEÇİM)
    // =========================================================================

    private void openStockManagerForSelected() {
        if (selectedCatalogProduct == null || !hasManagePermission()) return;
        stockTargetProduct = selectedCatalogProduct;
        stockScreenBadge.setText("STOK YÖNETİMİ · #" + stockTargetProduct.getId());
        stockScreenTitle.setText(stockTargetProduct.getName());
        stockStatusLabel.setText(" ");
        reloadStockScreenVariants(Collections.emptySet());
        rootCards.show(rootHost, VIEW_STOCK);
    }

    private void returnToCatalogFromStock() {
        Integer keepId = stockTargetProduct != null ? stockTargetProduct.getId() : null;
        reloadCatalogProductsAndStocks();
        applyProductFilter();
        if (keepId != null) {
            reselectCatalogProductById(keepId);
        }
        rootCards.show(rootHost, VIEW_CATALOG);
    }

    private void reloadStockScreenVariants(Set<Integer> keepVariantIds) {
        if (stockTargetProduct == null) return;
        stockScreenVariants = productDAO.getVariantsByProductId(stockTargetProduct.getId(), false);
        stockTableModel.setRowCount(0);

        int totalStock = 0;
        int criticalCount = 0;
        int outCount = 0;
        for (ProductVariant v : stockScreenVariants) {
            totalStock += Math.max(0, v.getStock());
            if (v.getStock() <= 0) outCount++;
            else if (v.getStock() < 10) criticalCount++;

            String optSummary = v.getOptions().isEmpty()
                    ? "Standart"
                    : v.getOptions().entrySet().stream()
                    .map(e -> e.getKey() + ": " + e.getValue())
                    .collect(Collectors.joining(" · "));

            stockTableModel.addRow(new Object[]{
                    v.getId(),
                    v.getDisplayName(),
                    optSummary,
                    LunenTheme.formatPrice(v.getPrice()),
                    v.getStock(),
                    v.isActive() ? "Aktif" : "Pasif"
            });
        }

        stockScreenSummary.setText(
                "Toplam Stok: " + totalStock + " adet  ·  Varyant Sayısı: " + stockScreenVariants.size()
                        + (criticalCount > 0 ? "  ·  Kritik: " + criticalCount : "")
                        + (outCount > 0 ? "  ·  Tükenen: " + outCount : "")
        );

        stockTable.clearSelection();
        boolean restoredAny = false;
        if (keepVariantIds != null && !keepVariantIds.isEmpty()) {
            for (int i = 0; i < stockScreenVariants.size(); i++) {
                if (keepVariantIds.contains(stockScreenVariants.get(i).getId())) {
                    stockTable.addRowSelectionInterval(i, i);
                    restoredAny = true;
                }
            }
        }
        if (!restoredAny && !stockScreenVariants.isEmpty()) {
            stockTable.setRowSelectionInterval(0, 0);
        }
        onStockVariantSelectionChanged();
    }

    private void setStockControlsEnabled(boolean enabled) {
        for (JButton btn : quickDeltaButtons) {
            btn.setEnabled(enabled);
        }
        stockCustomDeltaField.setEnabled(enabled);
        stockApplyDeltaBtn.setEnabled(enabled);
        stockExactField.setEnabled(enabled);
        stockPriceField.setEnabled(enabled);
        stockVariantActiveCheck.setEnabled(enabled);
        stockBulkStatusCombo.setEnabled(enabled);
        stockSaveExactBtn.setEnabled(enabled);
    }

    private void onStockVariantSelectionChanged() {
        selectedStockVariants.clear();
        for (int row : stockTable.getSelectedRows()) {
            if (row >= 0 && row < stockScreenVariants.size()) {
                selectedStockVariants.add(stockScreenVariants.get(row));
            }
        }
        int count = selectedStockVariants.size();
        boolean canManage = hasManagePermission();

        if (count == 0) {
            setStockControlsEnabled(false);
            stockVariantActiveCheck.setVisible(true);
            stockBulkStatusCombo.setVisible(false);
            stockSaveExactBtn.setText("Stok ve Fiyatı Kaydet");
            stockSelectedVariantLabel.setText("Bir veya birden fazla varyant seçin (Ctrl / Shift).");
        } else if (count == 1) {
            ProductVariant single = selectedStockVariants.get(0);
            stockSelectedVariantLabel.setText("Seçili: " + single.getDisplayName() + " (#" + single.getId() + ") — Stok: " + single.getStock());
            stockExactField.setText(String.valueOf(single.getStock()));
            stockPriceField.setText(String.valueOf(single.getPrice()));
            stockVariantActiveCheck.setSelected(single.isActive());
            stockVariantActiveCheck.setVisible(true);
            stockBulkStatusCombo.setVisible(false);
            stockSaveExactBtn.setText("Stok ve Fiyatı Kaydet");
            setStockControlsEnabled(canManage);
        } else {
            stockSelectedVariantLabel.setText("Toplu İşlem: " + count + " kombinasyon seçili (Yalnızca dolu alanlar uygulanır)");
            stockExactField.setText("");
            stockPriceField.setText("");
            stockVariantActiveCheck.setVisible(false);
            stockBulkStatusCombo.setSelectedIndex(0);
            stockBulkStatusCombo.setVisible(true);
            stockSaveExactBtn.setText("Seçili " + count + " Varyanta Uygula");
            setStockControlsEnabled(canManage);
        }
        revalidate();
        repaint();
    }

    private void handleStockScreenQuickDelta(int delta) {
        if (selectedStockVariants.isEmpty() || !hasManagePermission()) return;
        Set<Integer> keepIds = selectedStockVariants.stream().map(ProductVariant::getId).collect(Collectors.toCollection(LinkedHashSet::new));
        int updated = 0, skipped = 0;
        for (ProductVariant v : new ArrayList<>(selectedStockVariants)) {
            try {
                productDAO.changeVariantStock(v.getId(), delta);
                updated++;
            } catch (IllegalStateException | IllegalArgumentException ex) {
                skipped++;
            }
        }
        reloadStockScreenVariants(null);
        stockTable.clearSelection();
        for (int i = 0; i < stockScreenVariants.size(); i++) {
            if (keepIds.contains(stockScreenVariants.get(i).getId())) stockTable.addRowSelectionInterval(i, i);
        }
        if (updated > 0) notifyProductDataChanged();
        setStockStatus(skipped == 0
                ? updated + " varyant stoğu güncellendi (" + (delta > 0 ? "+" : "") + delta + ")."
                : updated + " güncellendi, " + skipped + " satır 0 altına düşeceği için atlandı.", skipped > 0);
    }

    private void handleStockScreenCustomDelta() {
        if (selectedStockVariants.isEmpty() || !hasManagePermission()) return;
        String raw = stockCustomDeltaField.getText().trim();
        if (raw.isEmpty()) {
            setStockStatus("Lütfen uygulanacak stok değişim miktarını girin (Örn: +25 veya -3).", true);
            return;
        }
        try {
            int delta = Integer.parseInt(raw.startsWith("+") ? raw.substring(1).trim() : raw);
            if (delta == 0) {
                setStockStatus("Stok değişim miktarı 0 olamaz.", true);
                return;
            }
            stockCustomDeltaField.setText("");
            handleStockScreenQuickDelta(delta);
        } catch (NumberFormatException ex) {
            setStockStatus("Geçerli bir tam sayı girin (Örn: +25 veya -3).", true);
        }
    }

    private void handleStockScreenSaveExact() {
        if (selectedStockVariants.isEmpty() || !hasManagePermission()) return;
        boolean multi = selectedStockVariants.size() > 1;
        String rawStock = stockExactField.getText().trim();
        String rawPrice = stockPriceField.getText().trim();

        Integer parsedStock = null;
        Double parsedPrice = null;
        try {
            if (!multi) {
                parsedStock = parseRequiredInt(rawStock, "Yeni stok adedi");
                parsedPrice = parseRequiredDouble(rawPrice, "Satış fiyatı");
            } else {
                if (!rawStock.isEmpty()) parsedStock = parseRequiredInt(rawStock, "Yeni stok adedi");
                if (!rawPrice.isEmpty()) parsedPrice = parseRequiredDouble(rawPrice, "Satış fiyatı");
            }
        } catch (IllegalArgumentException ex) {
            setStockStatus(ex.getMessage(), true);
            return;
        }

        Boolean bulkActive = null;
        if (multi) {
            int idx = stockBulkStatusCombo.getSelectedIndex();
            if (idx == 1) bulkActive = Boolean.TRUE;
            else if (idx == 2) bulkActive = Boolean.FALSE;
            if (parsedStock == null && parsedPrice == null && bulkActive == null) {
                setStockStatus("Toplu güncelleme için en az fiyat, stok veya durum seçin.", true);
                return;
            }
        }

        Set<Integer> keepIds = selectedStockVariants.stream().map(ProductVariant::getId).collect(Collectors.toCollection(LinkedHashSet::new));
        for (ProductVariant v : new ArrayList<>(selectedStockVariants)) {
            if (parsedStock != null) v.setStock(parsedStock);
            if (parsedPrice != null) v.setPrice(parsedPrice);
            if (!multi) v.setActive(stockVariantActiveCheck.isSelected());
            else if (bulkActive != null) v.setActive(bulkActive);
            productDAO.updateVariant(v);
        }
        reloadStockScreenVariants(null);
        stockTable.clearSelection();
        for (int i = 0; i < stockScreenVariants.size(); i++) {
            if (keepIds.contains(stockScreenVariants.get(i).getId())) stockTable.addRowSelectionInterval(i, i);
        }
        setStockStatus(multi ? keepIds.size() + " varyant toplu güncellendi." : "Varyant kaydedildi.", false);
        notifyProductDataChanged();
    }

    private void setStockStatus(String msg, boolean error) {
        stockStatusLabel.setForeground(error ? LunenTheme.DANGER : LunenTheme.SUCCESS);
        stockStatusLabel.setText(msg != null && !msg.isBlank() ? msg : " ");
    }

    // =========================================================================
    // GÖRÜNÜM 3: EKLEME VE DÜZENLEME SİHİRBAZI AÇMA / YÜKLEME
    // =========================================================================

    private void openCreateWizard() {
        editMode = false;
        editingProduct = null;

        modeBadgeLabel.setText("YENİ ÜRÜN EKLEME");
        modeBadgeLabel.setBackground(new Color(0xF3, 0xF0, 0xFF));
        modeBadgeLabel.setForeground(LunenTheme.ACCENT);
        wizardHeaderLabel.setText("Yeni Ürün Oluştur");
        publishButton.setText("Ürünü Kaydet & Yayınla");

        resetWizardFields();
        showStep(0);
        rootCards.show(rootHost, VIEW_WIZARD);
    }

    private void openEditWizardForSelected() {
        if (selectedCatalogProduct == null) return;
        editMode = true;
        editingProduct = selectedCatalogProduct;

        modeBadgeLabel.setText("ÜRÜN DÜZENLEME · #" + editingProduct.getId());
        modeBadgeLabel.setBackground(LunenTheme.INFO_SOFT);
        modeBadgeLabel.setForeground(LunenTheme.INFO);
        wizardHeaderLabel.setText(editingProduct.getName());
        publishButton.setText("Değişiklikleri Kaydet");

        resetWizardFields();
        populateWizardFromProduct(editingProduct);
        showStep(0);
        rootCards.show(rootHost, VIEW_WIZARD);
    }

    private void confirmAndReturnToCatalog() {
        int res = JOptionPane.showConfirmDialog(
                this,
                "Kaydedilmemiş değişiklikler iptal edilerek ürün kataloğuna dönülsün mü?",
                "Kataloğa Dön",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.QUESTION_MESSAGE
        );
        if (res == JOptionPane.YES_OPTION) {
            rootCards.show(rootHost, VIEW_CATALOG);
        }
    }

    private void resetWizardFields() {
        if (productCategoryCombo.getItemCount() > 0) {
            productCategoryCombo.setSelectedIndex(0);
        }
        brandField.setText("");
        productNameField.setText("");
        pcPartTypeCombo.setSelectedIndex(0);
        productActiveCheck.setSelected(true);
        singleModeRadio.setSelected(true);
        plainDescRadio.setSelected(true);
        productDescArea.setText("");

        singleVariantId = 0;
        singlePriceField.setText("");
        singleStockField.setText("10");
        singleImageDropZone.clear();

        variantGalleryDropZone.clear();
        draftOptionGroups.clear();
        selectedGroupIndex = -1;
        draftVariants.clear();
        editingVariantIndex = -1;
        editingSelectedImagePaths.clear();

        newGroupNameField.setText("");
        newGroupValueField.setText("");
        bulkDefaultPriceField.setText("");
        bulkDefaultStockField.setText("10");

        rebuildGalleryOverviewCards();
        rebuildVariantImagePicker();
        rebuildGroupChips();
        rebuildGroupListPanel();
        rebuildSelectedGroupValuesUI();
        rebuildLiveStorefrontOptionPreview();
        rebuildManualOptionSelectors();
        rebuildVariantTable();
        clearDraftVariantEditor();

        draftBlocks.clear();
        rebuildBlockTable();
        clearBlockEditor();

        draftSpecs.clear();
        rebuildSpecTable();
        clearSpecEditor();

        onStructureOrDescModeChanged();
        showFormStatus(" ", false);
    }

    private void populateWizardFromProduct(Product p) {
        selectCategoryInCombo(p.getCategoryId());
        brandField.setText(p.getBrand() != null ? p.getBrand() : "");
        productNameField.setText(p.getName() != null ? p.getName() : "");
        pcPartTypeCombo.setSelectedItem(p.getPcPartType() != null ? p.getPcPartType() : "");
        productActiveCheck.setSelected(p.isActive());
        productDescArea.setText(p.getDescription() != null ? p.getDescription() : "");

        List<ProductOption> options = productDAO.getOptionsWithValues(p.getId());
        List<ProductVariant> variants = productDAO.getVariantsByProductId(p.getId(), false);
        List<ProductImage> images = productDAO.getProductImages(p.getId());
        List<ProductDescriptionBlock> blocks = productDAO.getDescriptionBlocks(p.getId());
        List<ProductSpec> specs = productDAO.getProductSpecs(p.getId());

        if (!blocks.isEmpty()) {
            blockDescRadio.setSelected(true);
            draftBlocks.addAll(blocks);
            rebuildBlockTable();
        } else {
            plainDescRadio.setSelected(true);
        }

        boolean isVariantProduct = !options.isEmpty() || variants.size() > 1;
        if (!isVariantProduct) {
            singleModeRadio.setSelected(true);
            if (!variants.isEmpty()) {
                ProductVariant v = variants.get(0);
                singleVariantId = v.getId();
                singlePriceField.setText(String.valueOf(v.getPrice()));
                singleStockField.setText(String.valueOf(v.getStock()));
            }
            List<String> singlePaths = new ArrayList<>();
            for (ProductImage img : images) {
                if (img.getImagePath() != null && !img.getImagePath().isBlank()) {
                    singlePaths.add(img.getImagePath());
                }
            }
            if (singlePaths.isEmpty() && p.getImagePath() != null && !p.getImagePath().isBlank()) {
                singlePaths.add(p.getImagePath());
            }
            singleImageDropZone.setImagePaths(singlePaths);
        } else {
            variantModeRadio.setSelected(true);

            Set<String> galleryPaths = new LinkedHashSet<>();
            Map<Integer, LinkedHashSet<String>> imgsByVariantId = new HashMap<>();
            Map<String, LinkedHashSet<String>> imgsByOptionValLower = new HashMap<>();

            for (ProductImage img : images) {
                if (img.getImagePath() == null || img.getImagePath().isBlank()) continue;
                String path = img.getImagePath().trim();
                galleryPaths.add(path);
                if (img.getVariantId() != null) {
                    imgsByVariantId.computeIfAbsent(img.getVariantId(), k -> new LinkedHashSet<>()).add(path);
                } else if (img.getOptionValueName() != null && !img.getOptionValueName().isBlank()) {
                    imgsByOptionValLower
                            .computeIfAbsent(img.getOptionValueName().trim().toLowerCase(Locale.ROOT), k -> new LinkedHashSet<>())
                            .add(path);
                }
            }
            for (ProductVariant v : variants) {
                if (v.getImagePath() != null && !v.getImagePath().isBlank()) {
                    galleryPaths.add(v.getImagePath().trim());
                }
            }
            if (galleryPaths.isEmpty() && p.getImagePath() != null && !p.getImagePath().isBlank()) {
                galleryPaths.add(p.getImagePath().trim());
            }
            variantGalleryDropZone.setImagePaths(new ArrayList<>(galleryPaths));

            for (ProductOption opt : options) {
                DraftOptionGroup grp = new DraftOptionGroup(opt.getId(), opt.getOptionName());
                for (ProductOptionValue val : opt.getValues()) {
                    grp.values.add(val.getValueName());
                    grp.valueIds.put(val.getValueName(), val.getId());
                }
                draftOptionGroups.add(grp);
            }
            if (draftOptionGroups.isEmpty() && !variants.isEmpty()) {
                DraftOptionGroup fallbackGrp = new DraftOptionGroup(0, "Seçenek");
                for (ProductVariant v : variants) {
                    String dn = (v.getDisplayName() != null && !v.getDisplayName().isBlank()) ? v.getDisplayName() : "Standart";
                    if (!fallbackGrp.values.contains(dn)) fallbackGrp.values.add(dn);
                }
                draftOptionGroups.add(fallbackGrp);
            }

            for (ProductVariant v : variants) {
                Map<String, String> optMap = new LinkedHashMap<>();
                if (v.getOptions() != null && !v.getOptions().isEmpty()) {
                    optMap.putAll(v.getOptions());
                } else if (!draftOptionGroups.isEmpty()) {
                    optMap.put(draftOptionGroups.get(0).name, v.getDisplayName());
                }

                LinkedHashSet<String> linkedPaths = new LinkedHashSet<>();
                if (imgsByVariantId.containsKey(v.getId())) {
                    linkedPaths.addAll(imgsByVariantId.get(v.getId()));
                }
                if (linkedPaths.isEmpty()) {
                    for (String val : optMap.values()) {
                        if (val == null) continue;
                        LinkedHashSet<String> byVal = imgsByOptionValLower.get(val.trim().toLowerCase(Locale.ROOT));
                        if (byVal != null) {
                            linkedPaths.addAll(byVal);
                        }
                    }
                }
                if (linkedPaths.isEmpty() && v.getImagePath() != null && !v.getImagePath().isBlank()) {
                    linkedPaths.add(v.getImagePath().trim());
                }

                draftVariants.add(new DraftVariant(
                        v.getId(), optMap, v.getDisplayName(), v.getPrice(), v.getStock(),
                        new ArrayList<>(linkedPaths), v.isActive()
                ));
            }

            selectedGroupIndex = draftOptionGroups.isEmpty() ? -1 : 0;
            rebuildGalleryOverviewCards();
            rebuildGroupChips();
            rebuildGroupListPanel();
            rebuildSelectedGroupValuesUI();
            rebuildLiveStorefrontOptionPreview();
            rebuildManualOptionSelectors();
            rebuildVariantImagePicker();
            rebuildVariantTable();
            clearDraftVariantEditor();
        }

        draftSpecs.addAll(specs);
        rebuildSpecTable();
        clearSpecEditor();
        onStructureOrDescModeChanged();
    }

    // =========================================================================
    // AŞAMALI ADIM AKIŞI
    // =========================================================================

    private void onStructureOrDescModeChanged() {
        plainDescBox.setVisible(plainDescRadio.isSelected());
        rebuildActiveSteps();
        renderStepperBar();
        updateWizardFooterButtons();
        revalidate();
        repaint();
    }

    private void rebuildActiveSteps() {
        activeStepKeys = new ArrayList<>();
        activeStepKeys.add(STEP_BASIC);
        if (variantModeRadio != null && variantModeRadio.isSelected()) {
            activeStepKeys.add(STEP_GALLERY);
            activeStepKeys.add(STEP_GROUPS);
            activeStepKeys.add(STEP_VARIANTS);
        } else {
            activeStepKeys.add(STEP_SINGLE_DETAILS);
        }
        if (blockDescRadio != null && blockDescRadio.isSelected()) {
            activeStepKeys.add(STEP_BLOCKS);
        }
        activeStepKeys.add(STEP_SPECS);
        if (currentStepIndex >= activeStepKeys.size()) {
            currentStepIndex = activeStepKeys.size() - 1;
        }
    }

    private String getStepDisplayName(int idx, String key) {
        int num = idx + 1;
        return switch (key) {
            case STEP_BASIC -> num + ". Temel Bilgiler";
            case STEP_SINGLE_DETAILS -> num + ". Fiyat & Galeri";
            case STEP_GALLERY -> num + ". Ürün Galerisi";
            case STEP_GROUPS -> num + ". Seçenek Grupları";
            case STEP_VARIANTS -> num + ". Varyant & Fiyat";
            case STEP_BLOCKS -> num + ". İçerik Blokları";
            default -> num + ". Teknik Özellikler";
        };
    }

    private void showStep(int index) {
        if (index < 0 || index >= activeStepKeys.size()) return;
        currentStepIndex = index;
        String stepKey = activeStepKeys.get(index);

        if (STEP_GALLERY.equals(stepKey)) {
            rebuildGalleryOverviewCards();
        } else if (STEP_GROUPS.equals(stepKey)) {
            rebuildGroupListPanel();
            rebuildSelectedGroupValuesUI();
            rebuildLiveStorefrontOptionPreview();
        } else if (STEP_VARIANTS.equals(stepKey)) {
            rebuildManualOptionSelectors();
            rebuildVariantImagePicker();
            rebuildVariantTable();
        }

        wizardCards.show(wizardHost, stepKey);
        renderStepperBar();
        updateWizardFooterButtons();
        showFormStatus(" ", false);
    }

    private void renderStepperBar() {
        stepperBar.removeAll();
        for (int i = 0; i < activeStepKeys.size(); i++) {
            final int targetIdx = i;
            String title = getStepDisplayName(i, activeStepKeys.get(i));
            boolean isCurrent = (i == currentStepIndex);
            boolean isDone = (i < currentStepIndex);

            JLabel pill = new JLabel(isDone ? (title + " (Tamam)") : title, SwingConstants.CENTER);
            pill.setOpaque(true);
            pill.setFont(LunenTheme.FONT_SMALL_BOLD);
            pill.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(
                            isCurrent ? LunenTheme.PRIMARY : (isDone ? LunenTheme.SUCCESS : LunenTheme.BORDER), 1, true
                    ),
                    BorderFactory.createEmptyBorder(8, 6, 8, 6)
            ));
            if (isCurrent) {
                pill.setBackground(LunenTheme.PRIMARY);
                pill.setForeground(Color.WHITE);
            } else if (isDone) {
                pill.setBackground(LunenTheme.SUCCESS_SOFT);
                pill.setForeground(LunenTheme.SUCCESS);
                pill.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
                pill.setToolTipText("Bu adıma dönmek için tıklayın");
                pill.addMouseListener(new MouseAdapter() {
                    @Override
                    public void mouseClicked(MouseEvent e) {
                        showStep(targetIdx);
                    }
                });
            } else {
                pill.setBackground(LunenTheme.BG_SUBTLE);
                pill.setForeground(LunenTheme.TEXT_MUTED);
            }
            stepperBar.add(pill);
        }
        stepperBar.revalidate();
        stepperBar.repaint();
    }

    private boolean validateCurrentStep() {
        String stepKey = activeStepKeys.get(currentStepIndex);

        if (STEP_BASIC.equals(stepKey)) {
            if (productCategoryCombo.getSelectedItem() == null) {
                showFormStatus("Devam etmek için bir kategori seçmelisiniz.", true);
                return false;
            }
            if (productNameField.getText().trim().isEmpty()) {
                showFormStatus("Devam etmek için ürün adını girmelisiniz.", true);
                productNameField.requestFocusInWindow();
                return false;
            }
            return true;
        }

        if (STEP_SINGLE_DETAILS.equals(stepKey)) {
            try {
                parseRequiredDouble(singlePriceField.getText(), "Satış fiyatı");
                parseRequiredInt(singleStockField.getText(), "Başlangıç stoğu");
                return true;
            } catch (IllegalArgumentException ex) {
                showFormStatus(ex.getMessage(), true);
                return false;
            }
        }

        if (STEP_GROUPS.equals(stepKey)) {
            if (draftOptionGroups.isEmpty()) {
                showFormStatus("Devam etmek için en az bir seçenek grubu eklemelisiniz.", true);
                return false;
            }
            for (DraftOptionGroup grp : draftOptionGroups) {
                if (grp.values.isEmpty()) {
                    showFormStatus("'" + grp.name + "' grubuna en az bir seçenek değeri eklemelisiniz.", true);
                    return false;
                }
            }
            return true;
        }

        if (STEP_VARIANTS.equals(stepKey)) {
            if (draftVariants.isEmpty()) {
                showFormStatus("Devam etmeden önce en az bir varyant kombinasyonu oluşturun.", true);
                return false;
            }
            return true;
        }

        return true;
    }

    private void updateWizardFooterButtons() {
        boolean isFirst = currentStepIndex <= 0;
        boolean isLast = activeStepKeys.isEmpty() || currentStepIndex >= activeStepKeys.size() - 1;
        prevStepButton.setEnabled(!isFirst);
        nextStepButton.setVisible(!isLast);
        publishButton.setVisible(editMode || isLast);
        publishButton.setEnabled(hasManagePermission());
    }

    private void handlePrevStep() {
        if (currentStepIndex > 0) {
            showStep(currentStepIndex - 1);
        }
    }

    private void handleNextStep() {
        if (!validateCurrentStep()) {
            return;
        }
        if (currentStepIndex < activeStepKeys.size() - 1) {
            showStep(currentStepIndex + 1);
        }
    }

    // =========================================================================
    // VARYANTLI ADIM 2, 3, 4: GALERİ, SEÇENEK GRUPLARI VE TEKLİ/TOPLU VARYANTLAR
    // =========================================================================

    private void rebuildVariantImagePicker() {
        varImagePickerPanel.removeAll();
        List<String> galleryPaths = variantGalleryDropZone.getImagePaths();
        boolean canEdit = hasManagePermission();
        boolean multiSelected = variantTable.getSelectedRowCount() > 1;

        varSelectAllImagesBtn.setEnabled(canEdit && !galleryPaths.isEmpty());
        varClearImagesBtn.setEnabled(canEdit && !editingSelectedImagePaths.isEmpty());

        if (galleryPaths.isEmpty()) {
            varImageSelectionSummaryLabel.setText("Önceki 'Ürün Galerisi' adımından ürün fotoğraflarını yükleyin.");
            JLabel empty = new JLabel("Henüz galeriye fotoğraf yüklenmedi.");
            empty.setFont(LunenTheme.FONT_SMALL);
            empty.setForeground(LunenTheme.TEXT_MUTED);
            varImagePickerPanel.add(empty);
        } else {
            int selCount = editingSelectedImagePaths.size();
            if (multiSelected) {
                varImageSelectionSummaryLabel.setText(selCount == 0
                        ? "Toplu atama: Seçim yok (boş bırakırsanız mevcut görseller korunur)"
                        : "Toplu atama: " + selCount + " görsel seçili (uygulandığında tüm satırlara atanır)");
            } else {
                varImageSelectionSummaryLabel.setText(selCount == 0
                        ? "0 görsel seçili — Tıklayarak seçin (boş bırakılırsa otomatik kapak kullanılır)"
                        : selCount + " görsel seçili — #1 bu varyantın kapak fotoğrafı olur");
            }

            for (int i = 0; i < galleryPaths.size(); i++) {
                String path = galleryPaths.get(i);
                int selOrderIdx = editingSelectedImagePaths.indexOf(path);
                boolean isSelected = selOrderIdx >= 0;

                String badgeText = isSelected
                        ? (selOrderIdx == 0 ? "#1 Kapak" : ("#" + (selOrderIdx + 1) + " Seçili"))
                        : ("Görsel " + (i + 1));

                LunenComponents.RoundedPanel card = new LunenComponents.RoundedPanel(
                        new BorderLayout(0, 4),
                        10,
                        isSelected ? new Color(0xF5, 0xF3, 0xFF) : Color.WHITE,
                        isSelected ? LunenTheme.ACCENT : LunenTheme.BORDER_STRONG
                );
                card.setBorder(BorderFactory.createEmptyBorder(5, 5, 5, 5));
                card.setPreferredSize(new Dimension(92, 92));
                card.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
                card.setToolTipText("Görsel " + (i + 1) + " — Seçmek/kaldırmak için tıklayın");

                JLabel tag = new JLabel(badgeText, SwingConstants.CENTER);
                tag.setFont(LunenTheme.FONT_SMALL_BOLD);
                tag.setForeground(isSelected ? LunenTheme.ACCENT : LunenTheme.TEXT_MUTED);

                BufferedImage raw = LunenComponents.loadImage(path);
                PickerThumbCanvas thumb = new PickerThumbCanvas(raw, String.valueOf(i + 1));

                card.add(tag, BorderLayout.NORTH);
                card.add(thumb, BorderLayout.CENTER);

                if (canEdit) {
                    MouseAdapter toggleClick = new MouseAdapter() {
                        @Override
                        public void mouseClicked(MouseEvent e) {
                            if (editingSelectedImagePaths.contains(path)) {
                                editingSelectedImagePaths.remove(path);
                            } else {
                                editingSelectedImagePaths.add(path);
                                if (variantTable.getSelectedRowCount() > 1) {
                                    bulkApplyImagesCheck.setSelected(true);
                                }
                            }
                            rebuildVariantImagePicker();
                        }
                    };
                    card.addMouseListener(toggleClick);
                    tag.addMouseListener(toggleClick);
                    thumb.addMouseListener(toggleClick);
                }

                varImagePickerPanel.add(card);
            }
        }

        varImagePickerPanel.revalidate();
        varImagePickerPanel.repaint();
    }

    private String describeLinkedImages(List<String> paths) {
        if (paths == null || paths.isEmpty()) {
            return "Kapak (Otomatik)";
        }
        List<String> gallery = variantGalleryDropZone.getImagePaths();
        List<String> nums = new ArrayList<>();
        for (String p : paths) {
            int idx = gallery.indexOf(p);
            if (idx >= 0) {
                nums.add("#" + (idx + 1));
            }
        }
        if (nums.isEmpty()) {
            return paths.size() + " görsel";
        }
        String joined = nums.size() <= 4
                ? String.join(", ", nums)
                : String.join(", ", nums.subList(0, 4)) + "...";
        return nums.size() + " görsel (" + joined + ")";
    }

    private void handleAddOptionGroup() {
        String name = newGroupNameField.getText().trim();
        if (name.isEmpty()) return;
        for (DraftOptionGroup existing : draftOptionGroups) {
            if (existing.name.equalsIgnoreCase(name)) {
                showFormStatus("'" + name + "' seçenek grubu zaten mevcut.", true);
                return;
            }
        }
        draftOptionGroups.add(new DraftOptionGroup(0, name));
        selectedGroupIndex = draftOptionGroups.size() - 1;
        newGroupNameField.setText("");

        rebuildGroupChips();
        rebuildGroupListPanel();
        rebuildSelectedGroupValuesUI();
        rebuildLiveStorefrontOptionPreview();
        rebuildManualOptionSelectors();
        showFormStatus("'" + name + "' grubu eklendi. Şimdi seçenek değerlerini girebilirsiniz.", false);
    }

    private void removeOptionGroup(int idx) {
        if (idx < 0 || idx >= draftOptionGroups.size()) return;
        DraftOptionGroup removed = draftOptionGroups.remove(idx);
        for (DraftVariant dv : draftVariants) {
            dv.options.remove(removed.name);
        }
        if (draftOptionGroups.isEmpty()) {
            selectedGroupIndex = -1;
            draftVariants.clear();
        } else if (selectedGroupIndex >= draftOptionGroups.size()) {
            selectedGroupIndex = draftOptionGroups.size() - 1;
        }
        rebuildGroupChips();
        rebuildGroupListPanel();
        rebuildSelectedGroupValuesUI();
        rebuildLiveStorefrontOptionPreview();
        rebuildManualOptionSelectors();
        rebuildVariantTable();
        clearDraftVariantEditor();
    }

    private void removeOptionValue(DraftOptionGroup grp, String val) {
        grp.values.remove(val);
        draftVariants.removeIf(dv -> val.equalsIgnoreCase(dv.options.get(grp.name)));
        rebuildGroupChips();
        rebuildGroupListPanel();
        rebuildSelectedGroupValuesUI();
        rebuildLiveStorefrontOptionPreview();
        rebuildManualOptionSelectors();
        rebuildVariantTable();
        clearDraftVariantEditor();
    }

    private void rebuildGroupChips() {
        groupChipsPanel.removeAll();
        if (draftOptionGroups.isEmpty()) {
            JLabel empty = new JLabel("Henüz seçenek grubu eklenmedi (Örn: Model, Kasa Rengi, Desen Rengi, Switch).");
            empty.setFont(LunenTheme.FONT_SMALL);
            empty.setForeground(LunenTheme.TEXT_MUTED);
            groupChipsPanel.add(empty);
        } else {
            for (int i = 0; i < draftOptionGroups.size(); i++) {
                final int idx = i;
                DraftOptionGroup grp = draftOptionGroups.get(i);
                boolean selected = (i == selectedGroupIndex);

                JPanel chip = new LunenComponents.RoundedPanel(
                        new FlowLayout(FlowLayout.LEFT, 4, 2),
                        12,
                        selected ? LunenTheme.PRIMARY : LunenTheme.BG_CARD,
                        selected ? LunenTheme.PRIMARY : LunenTheme.BORDER_STRONG
                );
                chip.setBorder(BorderFactory.createEmptyBorder(3, 8, 3, 6));

                JButton selBtn = new JButton((i + 1) + ". " + grp.name + " (" + grp.values.size() + ")");
                selBtn.setFont(LunenTheme.FONT_SMALL_BOLD);
                selBtn.setForeground(selected ? Color.WHITE : LunenTheme.TEXT_PRIMARY);
                selBtn.setContentAreaFilled(false);
                selBtn.setBorderPainted(false);
                selBtn.setFocusPainted(false);
                selBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
                selBtn.setBorder(BorderFactory.createEmptyBorder(2, 4, 2, 4));
                selBtn.addActionListener(e -> {
                    selectedGroupIndex = idx;
                    rebuildGroupChips();
                    rebuildSelectedGroupValuesUI();
                });

                JButton delBtn = new JButton("X");
                delBtn.setFont(LunenTheme.FONT_SMALL_BOLD);
                delBtn.setForeground(selected ? new Color(0xFC, 0xA5, 0xA5) : LunenTheme.DANGER);
                delBtn.setContentAreaFilled(false);
                delBtn.setBorderPainted(false);
                delBtn.setFocusPainted(false);
                delBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
                delBtn.setBorder(BorderFactory.createEmptyBorder(2, 4, 2, 4));
                delBtn.setEnabled(hasManagePermission());
                delBtn.addActionListener(e -> removeOptionGroup(idx));

                chip.add(selBtn);
                chip.add(delBtn);
                groupChipsPanel.add(chip);
            }
        }
        groupChipsPanel.revalidate();
        groupChipsPanel.repaint();
    }

    private void rebuildSelectedGroupValuesUI() {
        groupValuesChipsPanel.removeAll();
        boolean hasGroup = selectedGroupIndex >= 0 && selectedGroupIndex < draftOptionGroups.size();
        newGroupValueField.setEnabled(hasGroup && hasManagePermission());
        addGroupValueBtn.setEnabled(hasGroup && hasManagePermission());

        if (!hasGroup) {
            selectedGroupHeaderLabel.setText("Değer eklemek için yukarıdan bir seçenek grubu ekleyin veya seçin.");
        } else {
            DraftOptionGroup grp = draftOptionGroups.get(selectedGroupIndex);
            selectedGroupHeaderLabel.setText("Seçili Grup: " + (selectedGroupIndex + 1) + ". " + grp.name + " — Değerler:");

            if (grp.values.isEmpty()) {
                JLabel empty = new JLabel("Bu gruba henüz değer eklenmedi.");
                empty.setFont(LunenTheme.FONT_SMALL);
                empty.setForeground(LunenTheme.TEXT_MUTED);
                groupValuesChipsPanel.add(empty);
            } else {
                for (String val : grp.values) {
                    JPanel chip = new LunenComponents.RoundedPanel(
                            new FlowLayout(FlowLayout.LEFT, 4, 2),
                            12,
                            LunenTheme.BG_CARD,
                            LunenTheme.BORDER_STRONG
                    );
                    chip.setBorder(BorderFactory.createEmptyBorder(3, 10, 3, 6));

                    JLabel lbl = new JLabel(val);
                    lbl.setFont(LunenTheme.FONT_SMALL_BOLD);
                    lbl.setForeground(LunenTheme.TEXT_PRIMARY);

                    JButton delBtn = new JButton("X");
                    delBtn.setFont(LunenTheme.FONT_SMALL_BOLD);
                    delBtn.setForeground(LunenTheme.DANGER);
                    delBtn.setContentAreaFilled(false);
                    delBtn.setBorderPainted(false);
                    delBtn.setFocusPainted(false);
                    delBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
                    delBtn.setEnabled(hasManagePermission());
                    delBtn.addActionListener(e -> removeOptionValue(grp, val));

                    chip.add(lbl);
                    chip.add(delBtn);
                    groupValuesChipsPanel.add(chip);
                }
            }
        }
        groupValuesChipsPanel.revalidate();
        groupValuesChipsPanel.repaint();
    }

    private void rebuildManualOptionSelectors() {
        manualOptionSelectorsPanel.removeAll();
        manualOptionCombos.clear();

        if (draftOptionGroups.isEmpty()) {
            JLabel hint = new JLabel("Kombinasyon eklemek için önceki adımdan seçenek gruplarını oluşturun.");
            hint.setFont(LunenTheme.FONT_SMALL);
            hint.setForeground(LunenTheme.TEXT_MUTED);
            manualOptionSelectorsPanel.add(hint);
        } else {
            for (int i = 0; i < draftOptionGroups.size(); i++) {
                DraftOptionGroup grp = draftOptionGroups.get(i);
                JComboBox<String> combo = new JComboBox<>();
                combo.setFont(LunenTheme.FONT_BODY);
                combo.setPreferredSize(new Dimension(170, 36));
                for (String val : grp.values) {
                    combo.addItem(val);
                }
                combo.setEnabled(!grp.values.isEmpty() && hasManagePermission());
                manualOptionCombos.put(grp.name, combo);

                JPanel col = wrapField((i + 1) + ". " + grp.name, combo);
                manualOptionSelectorsPanel.add(col);
            }
        }
        manualOptionSelectorsPanel.revalidate();
        manualOptionSelectorsPanel.repaint();
        if (variantEditorHost.getParent() != null) {
            variantEditorHost.getParent().revalidate();
        }
    }

    private void handleGenerateCombinations() {
        if (draftOptionGroups.isEmpty()) {
            showFormStatus("Önce 'Seçenek Grupları' adımında en az bir grup ekleyin.", true);
            return;
        }
        long totalProjected = 1;
        for (DraftOptionGroup grp : draftOptionGroups) {
            if (grp.values.isEmpty()) {
                showFormStatus("'" + grp.name + "' grubunda en az bir değer bulunmalıdır.", true);
                return;
            }
            totalProjected *= grp.values.size();
            if (totalProjected > MAX_AUTO_COMBINATIONS) {
                showFormStatus("Çok fazla otomatik kombinasyon oluşuyor (" + totalProjected + "). Sadece geçerli kombinasyonları tek tek ekleyebilirsiniz.", true);
                return;
            }
        }

        double defaultPrice = 0.0;
        int defaultStock = 10;
        try {
            if (!bulkDefaultPriceField.getText().trim().isEmpty()) {
                defaultPrice = parseRequiredDouble(bulkDefaultPriceField.getText(), "Varsayılan fiyat");
            }
            if (!bulkDefaultStockField.getText().trim().isEmpty()) {
                defaultStock = parseRequiredInt(bulkDefaultStockField.getText(), "Varsayılan stok");
            }
        } catch (IllegalArgumentException ex) {
            showFormStatus(ex.getMessage(), true);
            return;
        }

        List<Map<String, String>> generated = new ArrayList<>();
        buildCartesianCombinations(0, new LinkedHashMap<>(), generated);

        int added = 0;
        for (Map<String, String> combo : generated) {
            if (!hasDraftCombination(combo)) {
                String autoName = String.join(" / ", combo.values());
                draftVariants.add(new DraftVariant(0, combo, autoName, defaultPrice, defaultStock, new ArrayList<>(), true));
                added++;
            }
        }
        rebuildVariantTable();
        showFormStatus(added > 0
                ? added + " yeni varyant satırı oluşturuldu. Tekli veya çoklu (Ctrl/Shift) seçip güncelleyebilirsiniz."
                : "Tüm kombinasyonlar zaten tabloda mevcut.", false);
    }

    private void buildCartesianCombinations(int groupIdx, Map<String, String> current, List<Map<String, String>> out) {
        if (groupIdx == draftOptionGroups.size()) {
            out.add(new LinkedHashMap<>(current));
            return;
        }
        DraftOptionGroup grp = draftOptionGroups.get(groupIdx);
        for (String val : grp.values) {
            current.put(grp.name, val);
            buildCartesianCombinations(groupIdx + 1, current, out);
        }
        current.remove(grp.name);
    }

    private boolean hasDraftCombination(Map<String, String> target) {
        for (DraftVariant dv : draftVariants) {
            if (sameOptionCombination(dv.options, target)) {
                return true;
            }
        }
        return false;
    }

    private boolean sameOptionCombination(Map<String, String> a, Map<String, String> b) {
        if (a.size() != b.size()) return false;
        for (Map.Entry<String, String> e : a.entrySet()) {
            String other = b.get(e.getKey());
            if (other == null || !other.equalsIgnoreCase(e.getValue())) return false;
        }
        return true;
    }

   private void rebuildVariantTable() {
        variantTableModel.setRowCount(0);
        for (DraftVariant dv : draftVariants) {
            String comboSummary = dv.options.entrySet().stream()
                    .map(e -> e.getKey() + ": " + e.getValue())
                    .collect(Collectors.joining(" · "));
            variantTableModel.addRow(new Object[]{
                    comboSummary,
                    dv.displayName,
                    LunenTheme.formatPrice(dv.price),
                    dv.stock,
                    describeLinkedImages(dv.imagePaths),
                    dv.active ? "Aktif" : "Pasif"
            });
        }
        if (variantSummaryPill != null) {
            int total = draftVariants.stream().mapToInt(v -> Math.max(0, v.stock)).sum();
            variantSummaryPill.setText(draftVariants.size() + " Kombinasyon · Toplam " + total + " Stok");
        }
    }

    private void onDraftVariantSelectionChanged() {
        int[] selectedRows = variantTable.getSelectedRows();
        boolean canManage = hasManagePermission();

        if (selectedRows.length == 0) {
            editingVariantIndex = -1;
            variantEditorCards.show(variantEditorHost, EDITOR_SINGLE);
            varSaveRowBtn.setText("Kombinasyon Ekle");
            varRemoveRowBtn.setEnabled(false);
            varStockMinusBtn.setEnabled(false);
            varStockPlusBtn.setEnabled(false);
            rebuildVariantImagePicker();
            return;
        }

        if (selectedRows.length == 1) {
            int row = selectedRows[0];
            if (row < 0 || row >= draftVariants.size()) return;
            editingVariantIndex = row;
            DraftVariant dv = draftVariants.get(row);

            for (Map.Entry<String, JComboBox<String>> entry : manualOptionCombos.entrySet()) {
                String val = dv.options.get(entry.getKey());
                if (val != null) {
                    entry.getValue().setSelectedItem(val);
                }
            }
            editingSelectedImagePaths.clear();
            editingSelectedImagePaths.addAll(dv.imagePaths);
            rebuildVariantImagePicker();

            varDisplayNameField.setText(dv.displayName != null ? dv.displayName : "");
            varPriceField.setText(String.valueOf(dv.price));
            varStockField.setText(String.valueOf(dv.stock));
            varActiveCheck.setSelected(dv.active);
            varSaveRowBtn.setText("Satırı Güncelle");
            varRemoveRowBtn.setEnabled(canManage);
            varStockMinusBtn.setEnabled(canManage);
            varStockPlusBtn.setEnabled(canManage);
            variantEditorCards.show(variantEditorHost, EDITOR_SINGLE);
        } else {
            // Çoklu seçim -> Toplu Düzenleme Modu
            editingVariantIndex = -1;
            bulkModeTitleLabel.setText(
                    "Toplu Düzenleme Modu (" + selectedRows.length
                            + " kombinasyon seçili) — Yalnızca doldurduğunuz alanlar güncellenir."
            );
            bulkEditPriceField.setText("");
            bulkEditStockField.setText("");
            bulkEditStatusCombo.setSelectedIndex(0);
            bulkApplyImagesCheck.setSelected(false);
            bulkApplyChangesBtn.setText("Seçili " + selectedRows.length + " Satıra Uygula");
            bulkApplyChangesBtn.setEnabled(canManage);
            bulkDeleteRowsBtn.setEnabled(canManage);
            editingSelectedImagePaths.clear();
            rebuildVariantImagePicker();
            variantEditorCards.show(variantEditorHost, EDITOR_BULK);
        }
        variantEditorHost.revalidate();
        variantEditorHost.repaint();
        if (variantEditorHost.getParent() != null) {
            variantEditorHost.getParent().revalidate();
            if (variantEditorHost.getParent().getParent() != null) {
                variantEditorHost.getParent().getParent().revalidate();
            }
        }
    }

    private void handleSaveDraftVariantRow() {
        if (draftOptionGroups.isEmpty()) {
            showFormStatus("Önce 'Seçenek Grupları' adımında grup ve değer eklemelisiniz.", true);
            return;
        }
        Map<String, String> selectedOpts = new LinkedHashMap<>();
        for (DraftOptionGroup grp : draftOptionGroups) {
            JComboBox<String> combo = manualOptionCombos.get(grp.name);
            String val = combo != null ? (String) combo.getSelectedItem() : null;
            if (val == null || val.isBlank()) {
                showFormStatus("'" + grp.name + "' grubu için bir değer seçmelisiniz.", true);
                return;
            }
            selectedOpts.put(grp.name, val);
        }

        double price;
        int stock;
        try {
            price = parseRequiredDouble(varPriceField.getText(), "Varyant fiyatı");
            stock = parseRequiredInt(varStockField.getText(), "Varyant stoğu");
        } catch (IllegalArgumentException ex) {
            showFormStatus(ex.getMessage(), true);
            return;
        }

        List<String> chosenImages = new ArrayList<>(editingSelectedImagePaths);
        String dispName = varDisplayNameField.getText().trim();
        if (dispName.isEmpty()) {
            dispName = String.join(" / ", selectedOpts.values());
        }

        if (editingVariantIndex >= 0 && editingVariantIndex < draftVariants.size()) {
            DraftVariant dv = draftVariants.get(editingVariantIndex);
            dv.options = selectedOpts;
            dv.displayName = dispName;
            dv.price = price;
            dv.stock = stock;
            dv.imagePaths = chosenImages;
            dv.active = varActiveCheck.isSelected();
            int keep = editingVariantIndex;
            rebuildVariantTable();
            variantTable.setRowSelectionInterval(keep, keep);
            showFormStatus("Varyant satırı ve bağlı görselleri güncellendi.", false);
        } else {
            if (hasDraftCombination(selectedOpts)) {
                showFormStatus("Bu seçenek kombinasyonu zaten var; düzenlemek için tablodan seçin.", true);
                return;
            }
            draftVariants.add(new DraftVariant(
                    0, selectedOpts, dispName, price, stock, chosenImages, varActiveCheck.isSelected()
            ));
            rebuildVariantTable();
            clearDraftVariantEditor();
            showFormStatus("Yeni varyant kombinasyonu eklendi.", false);
        }
    }

    private void handleBulkApplyDraftVariants() {
        int[] selectedRows = variantTable.getSelectedRows();
        if (selectedRows.length < 2) return;

        String rawPrice = bulkEditPriceField.getText().trim();
        String rawStock = bulkEditStockField.getText().trim();
        Double newPrice = null;
        Integer newStock = null;

        try {
            if (!rawPrice.isEmpty()) {
                newPrice = parseRequiredDouble(rawPrice, "Toplu fiyat");
            }
            if (!rawStock.isEmpty()) {
                newStock = parseRequiredInt(rawStock, "Toplu stok");
            }
        } catch (IllegalArgumentException ex) {
            showFormStatus(ex.getMessage(), true);
            return;
        }

        int statusIdx = bulkEditStatusCombo.getSelectedIndex();
        Boolean newActive = (statusIdx == 1) ? Boolean.TRUE : (statusIdx == 2 ? Boolean.FALSE : null);
        boolean applyImages = bulkApplyImagesCheck.isSelected();

        if (newPrice == null && newStock == null && newActive == null && !applyImages) {
            showFormStatus("Toplu güncelleme için en az fiyat, stok, durum veya görsel seçimi yapmalısınız.", true);
            return;
        }

        for (int row : selectedRows) {
            if (row < 0 || row >= draftVariants.size()) continue;
            DraftVariant dv = draftVariants.get(row);
            if (newPrice != null) dv.price = newPrice;
            if (newStock != null) dv.stock = newStock;
            if (newActive != null) dv.active = newActive;
            if (applyImages) {
                dv.imagePaths = new ArrayList<>(editingSelectedImagePaths);
            }
        }

        int[] keepRows = Arrays.copyOf(selectedRows, selectedRows.length);
        rebuildVariantTable();
        reselectVariantRows(keepRows);
        showFormStatus(keepRows.length + " kombinasyon toplu olarak güncellendi.", false);
    }

    private void handleBulkAdjustDraftStock(int delta) {
        int[] selectedRows = variantTable.getSelectedRows();
        if (selectedRows.length == 0) return;

        int updated = 0;
        int clamped = 0;
        for (int row : selectedRows) {
            if (row < 0 || row >= draftVariants.size()) continue;
            DraftVariant dv = draftVariants.get(row);
            int next = dv.stock + delta;
            if (next < 0) {
                dv.stock = 0;
                clamped++;
            } else {
                dv.stock = next;
                updated++;
            }
        }

        int[] keepRows = Arrays.copyOf(selectedRows, selectedRows.length);
        rebuildVariantTable();
        reselectVariantRows(keepRows);
        showFormStatus(
                clamped > 0
                        ? (updated + clamped) + " satırın stoğu güncellendi (" + clamped + " satır 0'da sabitlendi)."
                        : updated + " kombinasyonun stoğu toplu güncellendi (" + (delta > 0 ? "+" : "") + delta + ").",
                false
        );
    }

    private void reselectVariantRows(int[] rows) {
        variantTable.clearSelection();
        for (int r : rows) {
            if (r >= 0 && r < variantTable.getRowCount()) {
                variantTable.addRowSelectionInterval(r, r);
            }
        }
    }

    private void adjustSelectedDraftStock(int delta) {
        if (editingVariantIndex < 0 || editingVariantIndex >= draftVariants.size()) return;
        DraftVariant dv = draftVariants.get(editingVariantIndex);
        int next = dv.stock + delta;
        if (next < 0) {
            showFormStatus("Stok 0'ın altına düşemez.", true);
            return;
        }
        dv.stock = next;
        varStockField.setText(String.valueOf(next));
        int keep = editingVariantIndex;
        rebuildVariantTable();
        variantTable.setRowSelectionInterval(keep, keep);
    }

    private void handleRemoveSelectedDraftVariantRows() {
        int[] selectedRows = variantTable.getSelectedRows();
        if (selectedRows.length == 0) return;
        Arrays.sort(selectedRows);
        for (int i = selectedRows.length - 1; i >= 0; i--) {
            int row = selectedRows[i];
            if (row >= 0 && row < draftVariants.size()) {
                draftVariants.remove(row);
            }
        }
        rebuildVariantTable();
        clearDraftVariantEditor();
        showFormStatus(selectedRows.length + " varyant satırı silindi.", false);
    }

    private void clearDraftVariantEditor() {
        editingVariantIndex = -1;
        variantTable.clearSelection();
        editingSelectedImagePaths.clear();
        bulkApplyImagesCheck.setSelected(false);
        variantEditorCards.show(variantEditorHost, EDITOR_SINGLE);
        rebuildVariantImagePicker();
        varDisplayNameField.setText("");
        varPriceField.setText("");
        varStockField.setText("");
        varActiveCheck.setSelected(true);
        varSaveRowBtn.setText("Kombinasyon Ekle");
        varRemoveRowBtn.setEnabled(false);
        varStockMinusBtn.setEnabled(false);
        varStockPlusBtn.setEnabled(false);
    }

    // =========================================================================
    // İÇERİK BLOKLARI
    // =========================================================================

    private void updateBlockImageAvailability() {
        LayoutOption opt = (LayoutOption) blockLayoutCombo.getSelectedItem();
        boolean textOnly = opt != null && ProductDescriptionBlock.LAYOUT_TEXT_ONLY.equals(opt.code);
        blockImageDropZone.setEnabled(!textOnly && hasManagePermission());
        if (textOnly) {
            blockImageDropZone.clear();
        }
    }

    private void rebuildBlockTable() {
        blockTableModel.setRowCount(0);
        for (int i = 0; i < draftBlocks.size(); i++) {
            ProductDescriptionBlock b = draftBlocks.get(i);
            String layoutLabel = switch (b.getLayoutType()) {
                case ProductDescriptionBlock.LAYOUT_FULL_BANNER -> "Tam Banner";
                case ProductDescriptionBlock.LAYOUT_TEXT_ONLY -> "Sadece Metin";
                default -> "İkili Kart";
            };
            String titlePreview = (b.getTitle() != null && !b.getTitle().isBlank())
                    ? b.getTitle()
                    : (b.getBodyText() != null ? b.getBodyText() : "(Başlıksız)");
            String hasImg = (b.getImagePath() != null && !b.getImagePath().isBlank()) ? "Var" : "-";
            blockTableModel.addRow(new Object[]{i + 1, layoutLabel, titlePreview, hasImg});
        }
    }

    private void onBlockSelected() {
        int row = blockTable.getSelectedRow();
        boolean valid = row >= 0 && row < draftBlocks.size();
        blockMoveUpBtn.setEnabled(valid && row > 0 && hasManagePermission());
        blockMoveDownBtn.setEnabled(valid && row < draftBlocks.size() - 1 && hasManagePermission());
        blockDeleteBtn.setEnabled(valid && hasManagePermission());
        if (!valid) return;

        editingBlockIndex = row;
        ProductDescriptionBlock b = draftBlocks.get(row);
        for (int i = 0; i < blockLayoutCombo.getItemCount(); i++) {
            if (blockLayoutCombo.getItemAt(i).code.equals(b.getLayoutType())) {
                blockLayoutCombo.setSelectedIndex(i);
                break;
            }
        }
        blockImageDropZone.setImagePath(b.getImagePath());
        blockTitleField.setText(b.getTitle() != null ? b.getTitle() : "");
        blockBodyArea.setText(b.getBodyText() != null ? b.getBodyText() : "");
        blockSaveBtn.setText("Seçili Bloğu Güncelle");
        updateBlockImageAvailability();
    }

    private void handleSaveBlock() {
        LayoutOption opt = (LayoutOption) blockLayoutCombo.getSelectedItem();
        String layout = opt != null ? opt.code : ProductDescriptionBlock.LAYOUT_GRID_CARD;
        String img = ProductDescriptionBlock.LAYOUT_TEXT_ONLY.equals(layout) ? null : blockImageDropZone.getImagePath();
        String title = blockTitleField.getText().trim();
        String body = blockBodyArea.getText().trim();

        if ((img == null || img.isBlank()) && title.isEmpty() && body.isEmpty()) {
            showFormStatus("İçerik bloğu için en az görsel, başlık veya metin girmelisiniz.", true);
            return;
        }

        if (editingBlockIndex >= 0 && editingBlockIndex < draftBlocks.size()) {
            ProductDescriptionBlock b = draftBlocks.get(editingBlockIndex);
            b.setLayoutType(layout);
            b.setImagePath(img);
            b.setTitle(title);
            b.setBodyText(body);
            rebuildBlockTable();
            clearBlockEditor();
            showFormStatus("İçerik bloğu güncellendi.", false);
        } else {
            draftBlocks.add(new ProductDescriptionBlock(layout, title, body, img, draftBlocks.size()));
            rebuildBlockTable();
            clearBlockEditor();
            showFormStatus("İçerik bloğu eklendi.", false);
        }
    }

    private void moveSelectedBlock(int delta) {
        int row = blockTable.getSelectedRow();
        int target = row + delta;
        if (row < 0 || target < 0 || target >= draftBlocks.size()) return;
        Collections.swap(draftBlocks, row, target);
        rebuildBlockTable();
        blockTable.setRowSelectionInterval(target, target);
    }

    private void deleteSelectedBlock() {
        int row = blockTable.getSelectedRow();
        if (row < 0 || row >= draftBlocks.size()) return;
        draftBlocks.remove(row);
        rebuildBlockTable();
        clearBlockEditor();
    }

    private void clearBlockEditor() {
        editingBlockIndex = -1;
        blockTable.clearSelection();
        blockLayoutCombo.setSelectedIndex(0);
        blockImageDropZone.clear();
        blockTitleField.setText("");
        blockBodyArea.setText("");
        blockSaveBtn.setText("İçerik Bloğu Ekle");
        blockMoveUpBtn.setEnabled(false);
        blockMoveDownBtn.setEnabled(false);
        blockDeleteBtn.setEnabled(false);
        updateBlockImageAvailability();
    }

    // =========================================================================
    // TEKNİK ÖZELLİKLER
    // =========================================================================

    private void rebuildSpecTable() {
        specTableModel.setRowCount(0);
        for (int i = 0; i < draftSpecs.size(); i++) {
            ProductSpec s = draftSpecs.get(i);
            String compactVal = s.getSpecValue() != null ? s.getSpecValue().replace("\n", " · ") : "";
            specTableModel.addRow(new Object[]{i + 1, s.getSpecKey(), compactVal});
        }
    }

    private void onSpecSelected() {
        int row = specTable.getSelectedRow();
        boolean valid = row >= 0 && row < draftSpecs.size();
        specMoveUpBtn.setEnabled(valid && row > 0 && hasManagePermission());
        specMoveDownBtn.setEnabled(valid && row < draftSpecs.size() - 1 && hasManagePermission());
        specDeleteBtn.setEnabled(valid && hasManagePermission());
        if (!valid) return;

        editingSpecIndex = row;
        ProductSpec s = draftSpecs.get(row);
        specKeyField.setText(s.getSpecKey() != null ? s.getSpecKey() : "");
        specValueArea.setText(s.getSpecValue() != null ? s.getSpecValue() : "");
        specSaveBtn.setText("Seçili Özelliği Güncelle");
    }

    private void handleSaveSpec() {
        String key = specKeyField.getText().trim();
        String val = specValueArea.getText().trim();
        if (key.isEmpty() || val.isEmpty()) {
            showFormStatus("Özellik adı ve değeri boş bırakılamaz.", true);
            return;
        }
        if (editingSpecIndex >= 0 && editingSpecIndex < draftSpecs.size()) {
            ProductSpec s = draftSpecs.get(editingSpecIndex);
            s.setSpecKey(key);
            s.setSpecValue(val);
            rebuildSpecTable();
            clearSpecEditor();
            showFormStatus("Teknik özellik güncellendi.", false);
        } else {
            draftSpecs.add(new ProductSpec(key, val, draftSpecs.size()));
            rebuildSpecTable();
            clearSpecEditor();
            showFormStatus("Teknik özellik eklendi.", false);
        }
    }

    private void moveSelectedSpec(int delta) {
        int row = specTable.getSelectedRow();
        int target = row + delta;
        if (row < 0 || target < 0 || target >= draftSpecs.size()) return;
        Collections.swap(draftSpecs, row, target);
        rebuildSpecTable();
        specTable.setRowSelectionInterval(target, target);
    }

    private void deleteSelectedSpec() {
        int row = specTable.getSelectedRow();
        if (row < 0 || row >= draftSpecs.size()) return;
        draftSpecs.remove(row);
        rebuildSpecTable();
        clearSpecEditor();
    }

    private void clearSpecEditor() {
        editingSpecIndex = -1;
        specTable.clearSelection();
        specKeyField.setText("");
        specValueArea.setText("");
        specSaveBtn.setText("Özellik Satırı Ekle");
        specMoveUpBtn.setEnabled(false);
        specMoveDownBtn.setEnabled(false);
        specDeleteBtn.setEnabled(false);
    }

    // =========================================================================
    // ATOMİK KAYDETME
    // =========================================================================

    private void handlePublishCompleteProduct() {
        if (!hasManagePermission()) {
            showFormStatus("Ürün kaydetme yetkiniz bulunmuyor.", true);
            return;
        }

        Category selectedCat = (Category) productCategoryCombo.getSelectedItem();
        String name = productNameField.getText().trim();
        if (selectedCat == null || name.isEmpty()) {
            showFormStatus("Temel bilgiler eksik; lütfen 1. adıma dönüp kontrol edin.", true);
            return;
        }

        Product prod = (editMode && editingProduct != null) ? editingProduct : new Product();
        prod.setCategoryId(selectedCat.getId());
        String brand = brandField.getText().trim();
        prod.setBrand(brand.isEmpty() ? "LUNEN" : brand);
        prod.setName(name);
        String partType = (String) pcPartTypeCombo.getSelectedItem();
        prod.setPcPartType(partType != null && !partType.isEmpty() ? partType : null);
        prod.setDescription(plainDescRadio.isSelected() ? productDescArea.getText().trim() : "");
        prod.setActive(productActiveCheck.isSelected());

        List<ProductOption> optionsToSave = new ArrayList<>();
        List<ProductVariant> variantsToSave = new ArrayList<>();
        List<ProductImage> imagesToSave = new ArrayList<>();

        if (singleModeRadio.isSelected()) {
            double price;
            int stock;
            try {
                price = parseRequiredDouble(singlePriceField.getText(), "Satış fiyatı");
                stock = parseRequiredInt(singleStockField.getText(), "Başlangıç stoğu");
            } catch (IllegalArgumentException ex) {
                showFormStatus(ex.getMessage(), true);
                return;
            }
            List<String> paths = singleImageDropZone.getImagePaths();
            String coverPath = paths.isEmpty() ? null : paths.get(0);
            prod.setImagePath(coverPath);

            ProductVariant v = new ProductVariant();
            v.setId(singleVariantId);
            v.setDisplayName("Standart");
            v.setPrice(price);
            v.setStock(stock);
            v.setImagePath(coverPath);
            v.setActive(prod.isActive());
            variantsToSave.add(v);

            for (int i = 0; i < paths.size(); i++) {
                imagesToSave.add(new ProductImage(paths.get(i), i + 1));
            }
        } else {
            for (DraftOptionGroup grp : draftOptionGroups) {
                ProductOption po = new ProductOption(grp.id, prod.getId(), grp.name, true);
                for (String val : grp.values) {
                    int valId = grp.valueIds.getOrDefault(val, 0);
                    po.getValues().add(new ProductOptionValue(valId, grp.id, val));
                }
                optionsToSave.add(po);
            }

            List<String> galleryPaths = variantGalleryDropZone.getImagePaths();
            Map<String, Integer> galleryOrderMap = new LinkedHashMap<>();
            for (int i = 0; i < galleryPaths.size(); i++) {
                galleryOrderMap.put(galleryPaths.get(i), i + 1);
            }

            String firstCover = galleryPaths.isEmpty() ? null : galleryPaths.get(0);
            prod.setImagePath(firstCover);

            Set<String> assignedPaths = new HashSet<>();
            for (DraftVariant dv : draftVariants) {
                ProductVariant v = new ProductVariant();
                v.setId(dv.id);
                v.setDisplayName(dv.displayName);
                v.setPrice(dv.price);
                v.setStock(dv.stock);
                v.setActive(dv.active);
                v.setOptions(new LinkedHashMap<>(dv.options));

                String variantCover = !dv.imagePaths.isEmpty() ? dv.imagePaths.get(0) : firstCover;
                v.setImagePath(variantCover);
                variantsToSave.add(v);

                for (String imgPath : dv.imagePaths) {
                    if (imgPath == null || imgPath.isBlank()) continue;
                    int order = galleryOrderMap.getOrDefault(imgPath, imagesToSave.size() + 1);
                    ProductImage pi = new ProductImage(imgPath, order);
                    if (dv.id > 0) {
                        pi.setVariantId(dv.id);
                    }
                    pi.setVisualOptionValues(dv.options);
                    pi.setVariantDisplayName(dv.displayName);
                    imagesToSave.add(pi);
                    assignedPaths.add(imgPath);
                }
            }

            for (int i = 0; i < galleryPaths.size(); i++) {
                String path = galleryPaths.get(i);
                if (path != null && !path.isBlank() && !assignedPaths.contains(path)) {
                    imagesToSave.add(new ProductImage(path, i + 1));
                }
            }
        }

        List<ProductDescriptionBlock> blocksToSave = new ArrayList<>();
        if (blockDescRadio.isSelected()) {
            for (int i = 0; i < draftBlocks.size(); i++) {
                ProductDescriptionBlock b = draftBlocks.get(i);
                b.setDisplayOrder(i);
                blocksToSave.add(b);
            }
        }

        List<ProductSpec> specsToSave = new ArrayList<>();
        for (int i = 0; i < draftSpecs.size(); i++) {
            ProductSpec s = draftSpecs.get(i);
            s.setDisplayOrder(i);
            specsToSave.add(s);
        }

        try {
            ProductDAO.CompleteProductData payload = new ProductDAO.CompleteProductData(
                    prod, optionsToSave, variantsToSave, imagesToSave, blocksToSave, specsToSave
            );
            int savedId = productDAO.saveCompleteProduct(payload);

            reloadCatalogProductsAndStocks();
            applyProductFilter();
            reselectCatalogProductById(savedId);
            rootCards.show(rootHost, VIEW_CATALOG);
            setCatalogStatus(editMode
                    ? "'" + name + "' güncellendi ve mağaza vitrinine yansıtıldı."
                    : "'" + name + "' mağazaya başarıyla eklendi.", false);
            notifyProductDataChanged();
        } catch (IllegalArgumentException | SecurityException ex) {
            showFormStatus(ex.getMessage(), true);
        } catch (RuntimeException ex) {
            showFormStatus("Ürün kaydedilemedi: " + ex.getMessage(), true);
        }
    }

    // =========================================================================
    // KATALOG SATIR İŞLEMLERİ
    // =========================================================================

    private void handleToggleProductActive() {
        if (!hasManagePermission() || selectedCatalogProduct == null) return;
        int keepId = selectedCatalogProduct.getId();
        boolean nextState = !selectedCatalogProduct.isActive();
        try {
            productDAO.setProductActive(keepId, nextState);
            reloadCatalogProductsAndStocks();
            applyProductFilter();
            reselectCatalogProductById(keepId);
            setCatalogStatus("Ürün durumu '" + (nextState ? "Aktif" : "Pasif") + "' olarak güncellendi.", false);
            notifyProductDataChanged();
        } catch (RuntimeException ex) {
            setCatalogStatus("Durum güncellenemedi: " + ex.getMessage(), true);
        }
    }

    private void reselectCatalogProductById(int productId) {
        for (int i = 0; i < displayedProducts.size(); i++) {
            if (displayedProducts.get(i).getId() == productId) {
                int viewRow = productTable.convertRowIndexToView(i);
                if (viewRow >= 0) {
                    productTable.setRowSelectionInterval(viewRow, viewRow);
                    updateCatalogSelectionState();
                    return;
                }
            }
        }
    }

    // =========================================================================
    // YARDIMCI METOTLAR & İÇ SINIFLAR
    // =========================================================================

    private void selectCategoryInCombo(int categoryId) {
        for (int i = 0; i < productCategoryCombo.getItemCount(); i++) {
            Category c = productCategoryCombo.getItemAt(i);
            if (c != null && c.getId() == categoryId) {
                productCategoryCombo.setSelectedIndex(i);
                return;
            }
        }
    }

    private void applyRoleRestrictions() {
        boolean canManage = hasManagePermission();
        newProductButton.setEnabled(canManage);
        stockManageButton.setEnabled(canManage && selectedCatalogProduct != null);
        editProductButton.setEnabled(canManage && selectedCatalogProduct != null);
        publishButton.setEnabled(canManage);
    }

    private boolean hasManagePermission() {
        return SessionManager.getInstance().hasPermission(Permission.MANAGE_PRODUCTS);
    }

    private void notifyProductDataChanged() {
        if (onProductDataChanged != null) {
            onProductDataChanged.run();
        }
    }

    private double parseRequiredDouble(String raw, String fieldName) {
        if (raw == null || raw.trim().isEmpty()) {
            throw new IllegalArgumentException(fieldName + " boş bırakılamaz.");
        }
        try {
            double val = Double.parseDouble(raw.trim().replace(",", "."));
            if (val < 0) throw new IllegalArgumentException(fieldName + " 0'dan küçük olamaz.");
            return val;
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException(fieldName + " geçerli bir sayı olmalıdır.");
        }
    }

    private int parseRequiredInt(String raw, String fieldName) {
        if (raw == null || raw.trim().isEmpty()) {
            throw new IllegalArgumentException(fieldName + " boş bırakılamaz.");
        }
        try {
            int val = Integer.parseInt(raw.trim());
            if (val < 0) throw new IllegalArgumentException(fieldName + " 0'dan küçük olamaz.");
            return val;
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException(fieldName + " geçerli bir tam sayı olmalıdır.");
        }
    }

    private void showFormStatus(String msg, boolean error) {
        formStatusLabel.setForeground(error ? LunenTheme.DANGER : LunenTheme.SUCCESS);
        formStatusLabel.setText(msg != null && !msg.isBlank() ? msg : " ");
    }

    private void setCatalogStatus(String msg, boolean error) {
        catalogStatusLabel.setForeground(error ? LunenTheme.DANGER : LunenTheme.SUCCESS);
        catalogStatusLabel.setText(msg != null && !msg.isBlank() ? msg : " ");
    }

    private static JScrollPane wrapCompactScroll(JPanel content) {
        JScrollPane sp = LunenComponents.createCleanScrollPane(new VerticalAnchorPanel(content));
        sp.getViewport().setBackground(LunenTheme.BG_CARD);
        return sp;
    }

    private static JPanel createCompactStack() {
        JPanel stack = new JPanel();
        stack.setOpaque(false);
        stack.setLayout(new BoxLayout(stack, BoxLayout.Y_AXIS));
        stack.setBorder(BorderFactory.createEmptyBorder(4, 2, 12, 6));
        return stack;
    }

    private static JPanel createSubBox() {
        JPanel box = new JPanel();
        box.setOpaque(true);
        box.setBackground(LunenTheme.BG_SUBTLE);
        box.setLayout(new BoxLayout(box, BoxLayout.Y_AXIS));
        box.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(LunenTheme.BORDER, 1, true),
                BorderFactory.createEmptyBorder(14, 16, 14, 16)
        ));
        box.setAlignmentX(Component.LEFT_ALIGNMENT);
        return box;
    }

    private static JPanel wrapField(String labelText, JComponent field) {
        JPanel wrap = new JPanel(new BorderLayout(0, 4));
        wrap.setOpaque(false);
        wrap.add(createFieldLabel(labelText), BorderLayout.NORTH);
        wrap.add(field, BorderLayout.CENTER);
        return wrap;
    }

    private static JTextField createInput(String placeholder) {
        JTextField field = LunenComponents.createTextField(placeholder);
        field.setPreferredSize(new Dimension(180, 36));
        field.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));
        field.setAlignmentX(Component.LEFT_ALIGNMENT);
        return field;
    }

    private static JLabel createFieldLabel(String text) {
        JLabel lbl = new JLabel(text);
        lbl.setFont(LunenTheme.FONT_SMALL_BOLD);
        lbl.setForeground(LunenTheme.TEXT_PRIMARY);
        lbl.setAlignmentX(Component.LEFT_ALIGNMENT);
        return lbl;
    }

    private static void installSmartWheelForwarding(JScrollPane innerScroll) {
        innerScroll.setWheelScrollingEnabled(false);
        innerScroll.addMouseWheelListener(e -> {
            JScrollBar bar = innerScroll.getVerticalScrollBar();
            int max = Math.max(0, bar.getMaximum() - bar.getVisibleAmount());
            int rot = e.getWheelRotation();
            boolean canScrollInner = max > 0
                    && ((rot < 0 && bar.getValue() > 0) || (rot > 0 && bar.getValue() < max));
            if (canScrollInner) {
                bar.setValue(Math.max(0, Math.min(max, bar.getValue() + rot * 36)));
                e.consume();
            } else {
                Container parentScroll = SwingUtilities.getAncestorOfClass(JScrollPane.class, innerScroll);
                if (parentScroll != null) {
                    parentScroll.dispatchEvent(SwingUtilities.convertMouseEvent(innerScroll, e, parentScroll));
                }
            }
        });
    }

    private static JPanel createWeightedSplit() {
        JPanel p = new JPanel(new GridBagLayout());
        p.setOpaque(false);
        return p;
    }

    private static void addWeightedChildren(JPanel host, Component left, Component right,
                                            double leftW, double rightW, int gap) {
        GridBagConstraints l = new GridBagConstraints();
        l.gridx = 0; l.gridy = 0; l.weightx = leftW; l.weighty = 1.0;
        l.fill = GridBagConstraints.BOTH; l.insets = new Insets(0, 0, 0, gap / 2);
        host.add(left, l);

        GridBagConstraints r = new GridBagConstraints();
        r.gridx = 1; r.gridy = 0; r.weightx = rightW; r.weighty = 1.0;
        r.fill = GridBagConstraints.BOTH; r.insets = new Insets(0, gap - gap / 2, 0, 0);
        host.add(right, r);
    }

    private static JPanel createBorderSubBox() {
        JPanel box = new JPanel(new BorderLayout(0, 10));
        box.setOpaque(true);
        box.setBackground(LunenTheme.BG_SUBTLE);
        box.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(LunenTheme.BORDER, 1, true),
                BorderFactory.createEmptyBorder(14, 16, 14, 16)
        ));
        return box;
    }

    private static JPanel createInfoTile(String title, String body) {
        JPanel tile = new JPanel(new BorderLayout(0, 6));
        tile.setOpaque(true);
        tile.setBackground(Color.WHITE);
        tile.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(LunenTheme.BORDER, 1, true),
                BorderFactory.createEmptyBorder(10, 12, 10, 12)
        ));
        tile.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel tLbl = new JLabel(title);
        tLbl.setFont(LunenTheme.FONT_SMALL_BOLD);
        tLbl.setForeground(LunenTheme.TEXT_PRIMARY);

        JTextArea area = new JTextArea(body);
        area.setFont(LunenTheme.FONT_SMALL);
        area.setForeground(LunenTheme.TEXT_SECONDARY);
        area.setEditable(false);
        area.setFocusable(false);
        area.setOpaque(false);
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        area.setBorder(BorderFactory.createEmptyBorder());

        tile.add(tLbl, BorderLayout.NORTH);
        tile.add(area, BorderLayout.CENTER);
        return tile;
    }

    private static JLabel createInfoPill(String text, Color bg, Color fg) {
        JLabel pill = new JLabel(text);
        pill.setOpaque(true);
        pill.setBackground(bg);
        pill.setForeground(fg);
        pill.setFont(LunenTheme.FONT_SMALL_BOLD);
        pill.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(LunenTheme.BORDER, 1, true),
                BorderFactory.createEmptyBorder(4, 10, 4, 10)
        ));
        return pill;
    }

    private static JButton createCompactTagButton(String text) {
        JButton btn = new JButton(text);
        btn.setFont(LunenTheme.FONT_SMALL_BOLD);
        btn.setForeground(LunenTheme.TEXT_PRIMARY);
        btn.setBackground(Color.WHITE);
        btn.setOpaque(true);
        btn.setFocusPainted(false);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        btn.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(LunenTheme.BORDER_STRONG, 1, true),
                BorderFactory.createEmptyBorder(4, 9, 4, 9)
        ));
        return btn;
    }

    private static JButton createTinyActionButton(String text) {
        JButton btn = new JButton(text);
        btn.setFont(new Font("Segoe UI", Font.BOLD, 11));
        btn.setForeground(LunenTheme.TEXT_PRIMARY);
        btn.setBackground(Color.WHITE);
        btn.setOpaque(true);
        btn.setFocusPainted(false);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        btn.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(LunenTheme.BORDER_STRONG, 1, true),
                BorderFactory.createEmptyBorder(2, 6, 2, 6)
        ));
        return btn;
    }

    private static final class PickerThumbCanvas extends JPanel {
        private final BufferedImage image;
        private final String fallbackLabel;

        PickerThumbCanvas(BufferedImage image, String fallbackLabel) {
            this.image = image;
            this.fallbackLabel = fallbackLabel != null ? fallbackLabel : "";
            setOpaque(false);
            setPreferredSize(new Dimension(76, 56));
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            int w = getWidth(), h = getHeight();
            if (w <= 4 || h <= 4) return;
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            RoundRectangle2D rect = new RoundRectangle2D.Float(0.5f, 0.5f, w - 1f, h - 1f, 8, 8);
            g2.setColor(Color.WHITE);
            g2.fill(rect);
            g2.setColor(LunenTheme.BORDER);
            g2.draw(rect);
            g2.clip(new RoundRectangle2D.Float(1.5f, 1.5f, w - 3f, h - 3f, 7, 7));
            if (image != null && image.getWidth() > 0 && image.getHeight() > 0) {
                LunenImageScaler.drawContain(g2, image, w, h, 4);
            } else {
                String txt = "#" + fallbackLabel;
                g2.setColor(LunenTheme.TEXT_MUTED);
                g2.setFont(LunenTheme.FONT_SMALL_BOLD);
                FontMetrics fm = g2.getFontMetrics();
                g2.drawString(txt, Math.max(4, (w - fm.stringWidth(txt)) / 2), (h + fm.getAscent() - fm.getDescent()) / 2);
            }
            g2.dispose();
        }
    }

    private static final class LivePreviewCanvas extends JPanel {
        private BufferedImage image;
        private String placeholder;

        LivePreviewCanvas(String placeholder) {
            this.placeholder = placeholder;
            setOpaque(false);
            setPreferredSize(new Dimension(320, 300));
        }

        void setImage(BufferedImage image, String placeholder) {
            this.image = image;
            this.placeholder = placeholder != null ? placeholder : "";
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            int w = getWidth(), h = getHeight();
            if (w <= 4 || h <= 4) return;
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            RoundRectangle2D rect = new RoundRectangle2D.Float(1, 1, w - 2, h - 2, 14, 14);
            g2.setColor(Color.WHITE);
            g2.fill(rect);
            g2.setColor(LunenTheme.BORDER);
            g2.draw(rect);
            g2.clip(new RoundRectangle2D.Float(2, 2, w - 4, h - 4, 12, 12));
            if (image != null && image.getWidth() > 0 && image.getHeight() > 0) {
                LunenImageScaler.drawContain(g2, image, w, h, 14);
            } else {
                g2.setColor(LunenTheme.TEXT_MUTED);
                g2.setFont(LunenTheme.FONT_SMALL_BOLD);
                FontMetrics fm = g2.getFontMetrics();
                g2.drawString(placeholder, Math.max(12, (w - fm.stringWidth(placeholder)) / 2), (h + fm.getAscent() - fm.getDescent()) / 2);
            }
            g2.dispose();
        }
    }

    private static final class VerticalAnchorPanel extends JPanel implements Scrollable {
        VerticalAnchorPanel(JPanel content) {
            super(new BorderLayout());
            setBackground(LunenTheme.BG_CARD);
            add(content, BorderLayout.NORTH);
        }

        @Override public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
        @Override public int getScrollableUnitIncrement(Rectangle r, int o, int d) { return 24; }
        @Override public int getScrollableBlockIncrement(Rectangle r, int o, int d) { return 120; }
        @Override public boolean getScrollableTracksViewportWidth() { return true; }
        @Override public boolean getScrollableTracksViewportHeight() { return false; }
    }

    private record StockSummary(int totalStock, int variantCount, int criticalVariants, int outOfStockVariants)
            implements Comparable<StockSummary> {
        @Override
        public int compareTo(StockSummary other) {
            return Integer.compare(this.totalStock, other != null ? other.totalStock : 0);
        }
    }

    private static final class DraftOptionGroup {
        int id;
        String name;
        final List<String> values = new ArrayList<>();
        final Map<String, Integer> valueIds = new LinkedHashMap<>();

        DraftOptionGroup(int id, String name) {
            this.id = id;
            this.name = name;
        }
    }

    private static final class DraftVariant {
        int id;
        Map<String, String> options;
        String displayName;
        double price;
        int stock;
        List<String> imagePaths;
        boolean active;

        DraftVariant(int id, Map<String, String> options, String displayName,
                     double price, int stock, List<String> imagePaths, boolean active) {
            this.id = id;
            this.options = options != null ? new LinkedHashMap<>(options) : new LinkedHashMap<>();
            this.displayName = displayName;
            this.price = price;
            this.stock = stock;
            this.imagePaths = imagePaths != null ? new ArrayList<>(imagePaths) : new ArrayList<>();
            this.active = active;
        }
    }

    private record LayoutOption(String code, String label) {
        @Override public String toString() { return label; }
    }

    private static final class CategoryFilterItem {
        final Integer categoryId;
        final String label;

        CategoryFilterItem(Integer categoryId, String label) {
            this.categoryId = categoryId;
            this.label = label;
        }

        @Override public String toString() { return label; }
    }

    private static final class CatalogStockRenderer extends AdminUiSupport.PillBadgeCellRenderer {
        @Override
        protected BadgeStyle resolveStyle(Object value) {
            if (!(value instanceof StockSummary s)) {
                return new BadgeStyle("-", LunenTheme.BG_SUBTLE, LunenTheme.TEXT_MUTED);
            }
            if (s.totalStock() <= 0) {
                return new BadgeStyle("Tükendi (0)", LunenTheme.DANGER_SOFT, LunenTheme.DANGER);
            }
            if (s.outOfStockVariants() > 0 || s.criticalVariants() > 0 || s.totalStock() < 10) {
                return new BadgeStyle(s.totalStock() + " adet · Kritik", LunenTheme.WARNING_SOFT, LunenTheme.DANGER);
            }
            return new BadgeStyle(s.totalStock() + " adet", LunenTheme.SUCCESS_SOFT, LunenTheme.SUCCESS);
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
            return new BadgeStyle(stock + " adet", LunenTheme.SUCCESS_SOFT, LunenTheme.SUCCESS);
        }
    }
}