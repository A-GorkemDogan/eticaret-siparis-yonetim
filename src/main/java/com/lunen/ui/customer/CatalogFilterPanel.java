package com.lunen.ui.customer;

import com.lunen.dao.CategoryDAO;
import com.lunen.dao.FavoriteDAO;
import com.lunen.dao.ProductDAO;
import com.lunen.model.Category;
import com.lunen.model.Product;
import com.lunen.model.ProductOption;
import com.lunen.model.ProductOptionValue;
import com.lunen.model.ProductVariant;
import com.lunen.security.Permission;
import com.lunen.security.SessionManager;
import com.lunen.ui.theme.LunenComponents;
import com.lunen.ui.theme.LunenFooter;
import com.lunen.ui.theme.LunenIcons;
import com.lunen.ui.theme.LunenProductCard;
import com.lunen.ui.theme.LunenTheme;
import com.lunen.ui.theme.ResponsiveWrapPanel;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Wraith ilhamlı, LUNEN tasarım diliyle birleştirilmiş Katalog Arama & Sol Akordeon Filtre Ekranı:
 * - Üstte ortalı sonuç başlığı ("<sorgu>" için X sonuç) ve altı çizgili minimal arama çubuğu
 * - Ara şeritte solda Filtreler + Temizle, sağda "Şuna göre sırala" seçicisi
 * - Solda açılır/kapanır akordeon filtreler (Fiyat, Ürün Türü/Kategori, Markalar, Yalnızca Stoktakiler toggle, Dinamik Özellikler)
 * - Sağ/orta alanda filtrelenen ürünlerin kart ızgarası
 */
public class CatalogFilterPanel extends JPanel {

    private static final String SORT_RELEVANCE = "Alaka";
    private static final String SORT_NEWEST = "En Yeni";
    private static final String SORT_PRICE_ASC = "Fiyat: Artan";
    private static final String SORT_PRICE_DESC = "Fiyat: Azalan";
    private static final String SORT_RATING = "En Yüksek Puan";

    private static final Locale TR_LOCALE = Locale.of("tr", "TR");
    private static final Pattern PRICE_UNDER_PATTERN =
            Pattern.compile("(\\d+(?:[.,]\\d+)?)\\s*tl\\s*alt[ıi]", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    private static final Pattern PRICE_OVER_PATTERN =
            Pattern.compile("(\\d+(?:[.,]\\d+)?)\\s*tl\\s*[üu]zeri", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

    public static class FilterCriteria {
        private String keyword = "";
        private final Set<Integer> categoryIds = new LinkedHashSet<>();
        private final Set<String> brands = new LinkedHashSet<>();
        private Double minPrice;
        private Double maxPrice;
        private boolean inStockOnly = false;
        private final Map<String, Set<String>> selectedOptions = new LinkedHashMap<>();

        public FilterCriteria setKeyword(String keyword) {
            this.keyword = keyword != null ? keyword.trim() : "";
            return this;
        }

        public FilterCriteria addCategoryId(Integer categoryId) {
            if (categoryId != null && categoryId > 0) categoryIds.add(categoryId);
            return this;
        }

        public FilterCriteria addBrand(String brand) {
            if (brand != null && !brand.isBlank()) brands.add(brand.trim());
            return this;
        }

        public FilterCriteria setPriceRange(Double minPrice, Double maxPrice) {
            this.minPrice = minPrice;
            this.maxPrice = maxPrice;
            return this;
        }

        public FilterCriteria setInStockOnly(boolean inStockOnly) {
            this.inStockOnly = inStockOnly;
            return this;
        }

        public FilterCriteria addOptionValue(String optionName, String valueName) {
            if (optionName != null && !optionName.isBlank() && valueName != null && !valueName.isBlank()) {
                selectedOptions.computeIfAbsent(optionName.trim(), k -> new LinkedHashSet<>()).add(valueName.trim());
            }
            return this;
        }

        public String getKeyword() { return keyword; }
        public Set<Integer> getCategoryIds() { return categoryIds; }
        public Set<String> getBrands() { return brands; }
        public Double getMinPrice() { return minPrice; }
        public Double getMaxPrice() { return maxPrice; }
        public boolean isInStockOnly() { return inStockOnly; }
        public Map<String, Set<String>> getSelectedOptions() { return selectedOptions; }
    }

    /** Ürün + varyant listesi + stok özeti + dinamik seçenek değerleri + arama metni önbellek kaydı */
    private static class EnrichedProduct {
        final Product product;
        final List<ProductVariant> variants;
        final int totalStock;
        final Integer stockBadgeCount; // 0 = Tükendi, 1..9 = Son X, null = normal stok
        final Map<String, Set<String>> optionValues;
        final String searchHaystackLower;

        EnrichedProduct(Product product, List<ProductVariant> variants, int totalStock,
                        Integer stockBadgeCount, Map<String, Set<String>> optionValues, String searchHaystackLower) {
            this.product = product;
            this.variants = variants;
            this.totalStock = totalStock;
            this.stockBadgeCount = stockBadgeCount;
            this.optionValues = optionValues;
            this.searchHaystackLower = searchHaystackLower;
        }
    }

    private final CategoryDAO categoryDAO;
    private final ProductDAO productDAO;
    private final FavoriteDAO favoriteDAO;

    private final LunenComponents.ResponsivePageContainer page;
    private final LunenFooter footer = new LunenFooter();

    // Üst başlık ve satır içi arama bileşenleri
    private final JLabel heroResultHeading;
    private final JTextField inlineSearchField;
    private final JButton clearSearchTextBtn;

    // Ara kontrol şeridi
    private final JButton clearAllFiltersBtn;
    private final JComboBox<String> sortCombo;

    // Sol akordeon filtre sütunu + Sağ ürün ızgarası
    private final JPanel sidebarFiltersHost;
    private final JPanel resultsGridHost;

    // Aktif filtre durumu
    private String activeKeyword = "";
    private final Set<Integer> selectedCategoryIds = new LinkedHashSet<>();
    private final Set<String> selectedBrands = new LinkedHashSet<>();
    private Double activeMinPrice;
    private Double activeMaxPrice;
    private boolean activeInStockOnly = false;
    private final Map<String, Set<String>> selectedOptionValues = new LinkedHashMap<>();
    private final Set<String> openAccordions = new HashSet<>(Set.of("PRICE", "CATEGORY", "BRAND"));
    private final Set<String> manuallyClosedAccordions = new HashSet<>();

    private JTextField sidebarMinPriceField;
    private JTextField sidebarMaxPriceField;
    private JLabel priceValidationLbl;

    // Veritabanından tazelenen katalog anlık görüntüsü
    private List<Category> allCategories = new ArrayList<>();
    private Map<Integer, String> categoryNameById = new HashMap<>();
    private List<EnrichedProduct> allEnrichedProducts = new ArrayList<>();

    private boolean suppressSortEvent = false;

    private Runnable onBack;
    private Consumer<Product> onProductSelect;
    private Consumer<String> onAuthRequired;
    private Runnable onFavoriteChanged;
    private Consumer<String> onSearchRecorded;

    public CatalogFilterPanel(CategoryDAO categoryDAO, ProductDAO productDAO, FavoriteDAO favoriteDAO) {
        super(new BorderLayout());
        this.categoryDAO = categoryDAO;
        this.productDAO = productDAO;
        this.favoriteDAO = favoriteDAO;
        setBackground(LunenTheme.BG_PAGE);

        page = new LunenComponents.ResponsivePageContainer(1280);

        // 1. Üst Geri Dön Satırı
        JPanel topNav = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        topNav.setOpaque(false);
        JButton backBtn = LunenComponents.createBackButton("Ana Sayfaya Dön");
        backBtn.addActionListener(e -> {
            if (onBack != null) onBack.run();
        });
        topNav.add(backBtn);
        page.addSection(topNav, 8);

        // 2. Ortalı Sonuç Başlığı + Altı Çizgili Minimal Arama Çubuğu
        JPanel heroSearchSection = new JPanel();
        heroSearchSection.setOpaque(false);
        heroSearchSection.setLayout(new BoxLayout(heroSearchSection, BoxLayout.Y_AXIS));

        heroResultHeading = new JLabel("Tüm Ürünler", SwingConstants.CENTER);
        heroResultHeading.setFont(new Font("Segoe UI", Font.BOLD, 28));
        heroResultHeading.setForeground(LunenTheme.TEXT_PRIMARY);
        heroResultHeading.setAlignmentX(CENTER_ALIGNMENT);

        JPanel underlineSearchBox = new JPanel(new BorderLayout(8, 0));
        underlineSearchBox.setOpaque(false);
        underlineSearchBox.setMaximumSize(new Dimension(460, 40));
        underlineSearchBox.setPreferredSize(new Dimension(460, 40));
        underlineSearchBox.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 2, 0, LunenTheme.PRIMARY),
                BorderFactory.createEmptyBorder(4, 2, 6, 2)
        ));

        inlineSearchField = new JTextField();
        inlineSearchField.setFont(new Font("Segoe UI", Font.BOLD, 15));
        inlineSearchField.setForeground(LunenTheme.TEXT_PRIMARY);
        inlineSearchField.setOpaque(false);
        inlineSearchField.setBorder(BorderFactory.createEmptyBorder());
        inlineSearchField.putClientProperty("JTextField.placeholderText", "Ürün, marka veya özellik ara...");
        inlineSearchField.addActionListener(e -> submitInlineSearch());

        JPanel searchRightIcons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 4, 0));
        searchRightIcons.setOpaque(false);

        clearSearchTextBtn = new JButton(LunenIcons.close(14, LunenTheme.TEXT_MUTED));
        clearSearchTextBtn.setContentAreaFilled(false);
        clearSearchTextBtn.setBorderPainted(false);
        clearSearchTextBtn.setFocusPainted(false);
        clearSearchTextBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        clearSearchTextBtn.setToolTipText("Aramayı temizle");
        clearSearchTextBtn.setVisible(false);
        clearSearchTextBtn.addActionListener(e -> {
            inlineSearchField.setText("");
            activeKeyword = "";
            clearSearchTextBtn.setVisible(false);
            applyFiltersAndRender(true);
        });

        JButton triggerSearchBtn = new JButton(LunenIcons.search(16, LunenTheme.TEXT_PRIMARY));
        triggerSearchBtn.setContentAreaFilled(false);
        triggerSearchBtn.setBorderPainted(false);
        triggerSearchBtn.setFocusPainted(false);
        triggerSearchBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        triggerSearchBtn.setToolTipText("Ara");
        triggerSearchBtn.addActionListener(e -> submitInlineSearch());

        searchRightIcons.add(clearSearchTextBtn);
        searchRightIcons.add(triggerSearchBtn);

        underlineSearchBox.add(inlineSearchField, BorderLayout.CENTER);
        underlineSearchBox.add(searchRightIcons, BorderLayout.EAST);
        underlineSearchBox.setAlignmentX(CENTER_ALIGNMENT);

        heroSearchSection.add(heroResultHeading);
        heroSearchSection.add(Box.createVerticalStrut(16));
        heroSearchSection.add(underlineSearchBox);
        page.addSection(heroSearchSection, 24);

        // 3. Ara Kontrol Şeridi: Solda "Filtreler" + Temizle | Sağda "Şuna göre sırala"
        JPanel toolbarRow = new JPanel(new BorderLayout(12, 0));
        toolbarRow.setOpaque(false);

        JPanel leftFilterHeader = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        leftFilterHeader.setOpaque(false);

        JLabel filterTitleLbl = new JLabel("Filtreler", LunenIcons.sliders(15, LunenTheme.TEXT_PRIMARY), SwingConstants.LEFT);
        filterTitleLbl.setFont(LunenTheme.FONT_BODY_BOLD);
        filterTitleLbl.setForeground(LunenTheme.TEXT_PRIMARY);
        filterTitleLbl.setIconTextGap(7);

        clearAllFiltersBtn = new JButton("Temizle");
        clearAllFiltersBtn.setFont(LunenTheme.FONT_SMALL_BOLD);
        clearAllFiltersBtn.setForeground(LunenTheme.ACCENT);
        clearAllFiltersBtn.setContentAreaFilled(false);
        clearAllFiltersBtn.setBorderPainted(false);
        clearAllFiltersBtn.setFocusPainted(false);
        clearAllFiltersBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        clearAllFiltersBtn.setVisible(false);
        clearAllFiltersBtn.addActionListener(e -> resetAllFilters());

        leftFilterHeader.add(filterTitleLbl);
        leftFilterHeader.add(clearAllFiltersBtn);

        JPanel rightSortBar = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        rightSortBar.setOpaque(false);

        JLabel sortCaption = new JLabel("Şuna göre sırala:");
        sortCaption.setFont(LunenTheme.FONT_SMALL_BOLD);
        sortCaption.setForeground(LunenTheme.TEXT_SECONDARY);

        sortCombo = new JComboBox<>(new String[]{
                SORT_RELEVANCE, SORT_NEWEST, SORT_PRICE_ASC, SORT_PRICE_DESC, SORT_RATING
        });
        sortCombo.setFont(LunenTheme.FONT_SMALL_BOLD);
        sortCombo.setPreferredSize(new Dimension(156, 34));
        sortCombo.addActionListener(e -> {
            if (!suppressSortEvent) {
                applyFiltersAndRender(false);
            }
        });

        rightSortBar.add(sortCaption);
        rightSortBar.add(sortCombo);

        toolbarRow.add(leftFilterHeader, BorderLayout.WEST);
        toolbarRow.add(rightSortBar, BorderLayout.EAST);
        page.addSection(toolbarRow, 14);

        // 4. Ana Gövde: Sol Akordeon Filtre Sütunu (256px) + Sağ Ürün Kartları Izgarası
        sidebarFiltersHost = new JPanel();
        sidebarFiltersHost.setOpaque(false);
        sidebarFiltersHost.setLayout(new BoxLayout(sidebarFiltersHost, BoxLayout.Y_AXIS));

        resultsGridHost = new JPanel(new BorderLayout());
        resultsGridHost.setOpaque(false);

        CatalogBodySplitPanel mainSplit = new CatalogBodySplitPanel(sidebarFiltersHost, resultsGridHost, 256, 24, 780);
        page.addSection(mainSplit, 32);

        page.setFooter(footer);
        add(LunenComponents.createCleanScrollPane(page), BorderLayout.CENTER);
    }

    // =========================================================================
    // DIŞARIDAN AÇILIŞ METOTLARI
    // =========================================================================

    public void openWithCategory(Category category) {
        FilterCriteria c = new FilterCriteria();
        if (category != null) {
            c.addCategoryId(category.getId());
        }
        openWithCriteria(c);
    }

    public void openWithBrand(String brand) {
        FilterCriteria c = new FilterCriteria();
        if (brand != null && !brand.isBlank()) {
            c.addBrand(brand);
        }
        openWithCriteria(c);
    }

    public void openWithSearch(String query) {
        openWithCriteria(parseSmartQueryCriteria(query));
    }

    private static FilterCriteria parseSmartQueryCriteria(String rawQuery) {
        FilterCriteria criteria = new FilterCriteria();
        if (rawQuery == null || rawQuery.isBlank()) {
            return criteria;
        }
        String working = rawQuery.trim();

        Matcher underM = PRICE_UNDER_PATTERN.matcher(working);
        if (underM.find()) {
            try {
                double max = Double.parseDouble(underM.group(1).replace(",", "."));
                criteria.setPriceRange(null, max);
                working = (working.substring(0, underM.start()) + " " + working.substring(underM.end())).trim();
            } catch (NumberFormatException ignored) {
            }
        }

        Matcher overM = PRICE_OVER_PATTERN.matcher(working);
        if (overM.find()) {
            try {
                double min = Double.parseDouble(overM.group(1).replace(",", "."));
                criteria.setPriceRange(min, criteria.getMaxPrice());
                working = (working.substring(0, overM.start()) + " " + working.substring(overM.end())).trim();
            } catch (NumberFormatException ignored) {
            }
        }

        criteria.setKeyword(working.replaceAll("\\s+", " ").trim());
        return criteria;
    }

    public void openWithCriteria(FilterCriteria criteria) {
        reloadCatalogSnapshot();

        activeKeyword = criteria != null ? criteria.getKeyword() : "";
        inlineSearchField.setText(activeKeyword);
        clearSearchTextBtn.setVisible(!activeKeyword.isEmpty());

        selectedCategoryIds.clear();
        selectedBrands.clear();
        selectedOptionValues.clear();
        openAccordions.clear();
        openAccordions.addAll(Set.of("PRICE", "CATEGORY", "BRAND"));
        manuallyClosedAccordions.clear();
        activeMinPrice = null;
        activeMaxPrice = null;
        activeInStockOnly = false;

        if (criteria != null) {
            selectedCategoryIds.addAll(criteria.getCategoryIds());
            for (String b : criteria.getBrands()) {
                // Büyük/küçük harf duyarsız eşleştirme
                String matchedBrand = resolveCanonicalBrand(b);
                selectedBrands.add(matchedBrand != null ? matchedBrand : b);
            }
            activeMinPrice = criteria.getMinPrice();
            activeMaxPrice = criteria.getMaxPrice();
            activeInStockOnly = criteria.isInStockOnly();
            for (Map.Entry<String, Set<String>> e : criteria.getSelectedOptions().entrySet()) {
                selectedOptionValues.put(e.getKey(), new LinkedHashSet<>(e.getValue()));
                openAccordions.add("OPT:" + e.getKey());
            }
        }

        suppressSortEvent = true;
        sortCombo.setSelectedItem(!activeKeyword.isEmpty() ? SORT_RELEVANCE : SORT_NEWEST);
        suppressSortEvent = false;

        applyFiltersAndRender(true);
    }

    public void refreshCurrentResults() {
        reloadCatalogSnapshot();
        applyFiltersAndRender(true);
    }

    // =========================================================================
    // VERİ ANLIK GÖRÜNTÜSÜ VE FİLTRELEME MOTORU
    // =========================================================================

    private void reloadCatalogSnapshot() {
        allCategories = new ArrayList<>(categoryDAO.getActiveCategories());
        allCategories.sort(Comparator.comparingInt(Category::getId));
        categoryNameById.clear();
        for (Category c : allCategories) {
            categoryNameById.put(c.getId(), c.getName());
        }

        List<Product> rawProducts = productDAO.getAllProducts(true);
        allEnrichedProducts = new ArrayList<>(rawProducts.size());

        for (Product p : rawProducts) {
            List<ProductVariant> variants = productDAO.getVariantsByProductId(p.getId(), true);
            int totalStock = 0;
            int minPositive = Integer.MAX_VALUE;
            Map<String, Set<String>> optMap = new LinkedHashMap<>();

            for (ProductVariant v : variants) {
                totalStock += Math.max(0, v.getStock());
                if (v.getStock() > 0 && v.getStock() < minPositive) {
                    minPositive = v.getStock();
                }
                for (Map.Entry<String, String> opt : v.getOptions().entrySet()) {
                    optMap.computeIfAbsent(opt.getKey(), k -> new LinkedHashSet<>()).add(opt.getValue());
                }
            }

            // Varyant köprüsünde olmayan ek seçenek tanımları varsa onları da dahil et
            for (ProductOption po : productDAO.getOptionsWithValues(p.getId())) {
                Set<String> vals = optMap.computeIfAbsent(po.getOptionName(), k -> new LinkedHashSet<>());
                for (ProductOptionValue val : po.getValues()) {
                    vals.add(val.getValueName());
                }
            }

            Integer badge = null;
            if (totalStock == 0) {
                badge = 0;
            } else if (minPositive < 10) {
                badge = minPositive;
            }

            StringBuilder haystack = new StringBuilder();
            if (p.getName() != null) haystack.append(p.getName()).append(' ');
            if (p.getBrand() != null) haystack.append(p.getBrand()).append(' ');
            if (p.getCategoryName() != null) haystack.append(p.getCategoryName()).append(' ');
            if (p.getDescription() != null) haystack.append(p.getDescription()).append(' ');
            for (Map.Entry<String, Set<String>> e : optMap.entrySet()) {
                haystack.append(e.getKey()).append(' ');
                for (String v : e.getValue()) haystack.append(v).append(' ');
            }

            allEnrichedProducts.add(new EnrichedProduct(
                    p, variants, totalStock, badge, optMap, haystack.toString().toLowerCase(TR_LOCALE)
            ));
        }
    }

    private String resolveCanonicalBrand(String brand) {
        if (brand == null) return null;
        for (EnrichedProduct ep : allEnrichedProducts) {
            String b = ep.product.getBrand();
            if (b != null && b.trim().equalsIgnoreCase(brand.trim())) {
                return b.trim();
            }
        }
        return null;
    }

    private void submitInlineSearch() {
        String rawTyped = inlineSearchField.getText().trim();
        if (!rawTyped.isEmpty() && onSearchRecorded != null) {
            onSearchRecorded.accept(rawTyped);
        }

        // Yeni arama yapıldığında önceki gezintiden kalan uyumsuz yan filtreleri sıfırla
        FilterCriteria parsed = parseSmartQueryCriteria(rawTyped);
        activeKeyword = parsed.getKeyword();
        inlineSearchField.setText(activeKeyword);
        clearSearchTextBtn.setVisible(!activeKeyword.isEmpty());

        selectedCategoryIds.clear();
        selectedBrands.clear();
        selectedOptionValues.clear();
        openAccordions.clear();
        openAccordions.addAll(Set.of("PRICE", "CATEGORY", "BRAND"));
        manuallyClosedAccordions.clear();
        activeMinPrice = parsed.getMinPrice();
        activeMaxPrice = parsed.getMaxPrice();
        activeInStockOnly = false;

        suppressSortEvent = true;
        sortCombo.setSelectedItem(!activeKeyword.isEmpty() ? SORT_RELEVANCE : SORT_NEWEST);
        suppressSortEvent = false;
        applyFiltersAndRender(true);
    }

    private void resetAllFilters() {
        selectedCategoryIds.clear();
        selectedBrands.clear();
        selectedOptionValues.clear();
        openAccordions.clear();
        openAccordions.addAll(Set.of("PRICE", "CATEGORY", "BRAND"));
        manuallyClosedAccordions.clear();
        activeMinPrice = null;
        activeMaxPrice = null;
        activeInStockOnly = false;
        applyFiltersAndRender(true);
    }

    private boolean hasActiveSidebarFilter() {
        return !selectedCategoryIds.isEmpty()
                || !selectedBrands.isEmpty()
                || activeMinPrice != null
                || activeMaxPrice != null
                || activeInStockOnly
                || !selectedOptionValues.isEmpty();
    }

    private String[] currentKeywordTokens() {
        return activeKeyword.isEmpty()
                ? new String[0]
                : activeKeyword.toLowerCase(TR_LOCALE).split("\\s+");
    }

    /**
     * Dinamik fasetli filtre eşleştirici:
     * Hem ana sonuç ızgarası hem de sol menüdeki her bir filtre grubunun (Kategori, Marka, Fiyat, Özellik)
     * parantez içi (N) adet hesaplaması aynı motoru kullanır; böylece alakasız (0 sonuçlu) seçenekler gizlenir
     * ve gösterilen her adet sayısı sonuçlarla birebir örtüşür.
     */
    private boolean matchesFacetContext(EnrichedProduct ep,
                                        String[] tokens,
                                        boolean applyCategory,
                                        boolean applyBrand,
                                        Double minPriceOverride,
                                        Double maxPriceOverride,
                                        boolean applyStock,
                                        String ignoredOptionGroup,
                                        String candidateOptionGroup,
                                        String candidateOptionValue) {
        Product p = ep.product;

        // 1. Arama terimi (her zaman uygulanır)
        for (String token : tokens) {
            if (!ep.searchHaystackLower.contains(token)) {
                return false;
            }
        }

        // 2. Kategori filtresi
        if (applyCategory && !selectedCategoryIds.isEmpty() && !selectedCategoryIds.contains(p.getCategoryId())) {
            return false;
        }

        // 3. Marka filtresi
        if (applyBrand && !selectedBrands.isEmpty()) {
            boolean brandMatch = false;
            for (String b : selectedBrands) {
                if (p.getBrand() != null && p.getBrand().trim().equalsIgnoreCase(b)) {
                    brandMatch = true;
                    break;
                }
            }
            if (!brandMatch) return false;
        }

        boolean requireStock = applyStock && activeInStockOnly;

        // 4. Varyant bazlı Fiyat + Stok + Dinamik Özellik kontrolü
        if (ep.variants == null || ep.variants.isEmpty()) {
            if (minPriceOverride != null && p.getMinPrice() < minPriceOverride) return false;
            if (maxPriceOverride != null && p.getMinPrice() > maxPriceOverride) return false;
            if (requireStock && ep.totalStock <= 0) return false;

            for (Map.Entry<String, Set<String>> req : selectedOptionValues.entrySet()) {
                if (req.getKey().equals(ignoredOptionGroup) || req.getValue().isEmpty()) continue;
                Set<String> prodVals = ep.optionValues.get(req.getKey());
                if (prodVals == null || Collections.disjoint(prodVals, req.getValue())) return false;
            }
            if (candidateOptionGroup != null && candidateOptionValue != null) {
                Set<String> prodVals = ep.optionValues.get(candidateOptionGroup);
                if (prodVals == null || !prodVals.contains(candidateOptionValue)) return false;
            }
            return true;
        }

        for (ProductVariant v : ep.variants) {
            if (minPriceOverride != null && v.getPrice() < minPriceOverride) continue;
            if (maxPriceOverride != null && v.getPrice() > maxPriceOverride) continue;
            if (requireStock && v.getStock() <= 0) continue;

            boolean variantOptionsOk = true;
            for (Map.Entry<String, Set<String>> req : selectedOptionValues.entrySet()) {
                String group = req.getKey();
                Set<String> allowed = req.getValue();
                if (group.equals(ignoredOptionGroup) || allowed.isEmpty()) continue;
                if (!variantMatchesOptionSet(ep, v, group, allowed)) {
                    variantOptionsOk = false;
                    break;
                }
            }
            if (!variantOptionsOk) continue;

            if (candidateOptionGroup != null && candidateOptionValue != null) {
                if (!variantMatchesOptionSet(ep, v, candidateOptionGroup, Set.of(candidateOptionValue))) {
                    continue;
                }
            }
            return true;
        }
        return false;
    }

    private static boolean variantMatchesOptionSet(EnrichedProduct ep, ProductVariant v,
                                                   String optionGroup, Set<String> allowedValues) {
        Map<String, String> vOpts = v.getOptions();
        if (vOpts != null && vOpts.containsKey(optionGroup)) {
            return allowedValues.contains(vOpts.get(optionGroup));
        }
        Set<String> prodVals = ep.optionValues.get(optionGroup);
        return prodVals != null && !Collections.disjoint(prodVals, allowedValues);
    }

    private void applyFiltersAndRender(boolean rebuildSidebar) {
        rebuildSidebarControls();
        clearAllFiltersBtn.setVisible(hasActiveSidebarFilter());

        List<EnrichedProduct> matched = new ArrayList<>();
        String[] tokens = currentKeywordTokens();

        for (EnrichedProduct ep : allEnrichedProducts) {
            if (matchesFacetContext(ep, tokens, true, true, activeMinPrice, activeMaxPrice, true, null, null, null)) {
                matched.add(ep);
            }
        }

        // Sıralama
        String sortMode = (String) sortCombo.getSelectedItem();
        if (SORT_PRICE_ASC.equals(sortMode)) {
            matched.sort(Comparator.comparingDouble(ep -> ep.product.getMinPrice()));
        } else if (SORT_PRICE_DESC.equals(sortMode)) {
            matched.sort(Comparator.comparingDouble((EnrichedProduct ep) -> ep.product.getMinPrice()).reversed());
        } else if (SORT_RATING.equals(sortMode)) {
            matched.sort(Comparator.comparingDouble((EnrichedProduct ep) -> ep.product.getAverageRating()).reversed()
                    .thenComparing(Comparator.comparingInt((EnrichedProduct ep) -> ep.product.getReviewCount()).reversed()));
        } else if (SORT_RELEVANCE.equals(sortMode) && !activeKeyword.isEmpty()) {
            String qLower = activeKeyword.toLowerCase(TR_LOCALE);
            matched.sort(Comparator.comparingInt((EnrichedProduct ep) -> relevanceScore(ep, qLower)).reversed()
                    .thenComparing(Comparator.comparingInt((EnrichedProduct ep) -> ep.product.getId()).reversed()));
        } else {
            matched.sort(Comparator.comparing((EnrichedProduct ep) -> ep.product.getCreatedAt() != null ? ep.product.getCreatedAt() : "", Comparator.reverseOrder())
                    .thenComparing(Comparator.comparingInt((EnrichedProduct ep) -> ep.product.getId()).reversed()));
        }

        updateHeroHeading(matched.size());
        renderProductCards(matched);
    }

    private int relevanceScore(EnrichedProduct ep, String queryLower) {
        int score = 0;
        String name = ep.product.getName() != null ? ep.product.getName().toLowerCase(TR_LOCALE) : "";
        String brand = ep.product.getBrand() != null ? ep.product.getBrand().toLowerCase(TR_LOCALE) : "";
        String cat = ep.product.getCategoryName() != null ? ep.product.getCategoryName().toLowerCase(TR_LOCALE) : "";
        if (name.startsWith(queryLower)) score += 100;
        if (name.contains(queryLower)) score += 60;
        if (brand.equals(queryLower) || brand.startsWith(queryLower)) score += 50;
        if (cat.contains(queryLower)) score += 30;
        if (ep.totalStock > 0) score += 5;
        return score;
    }

    private void updateHeroHeading(int count) {
        if (!activeKeyword.isEmpty()) {
            heroResultHeading.setText("\"" + activeKeyword + "\" için " + count + " sonuç");
        } else if (selectedCategoryIds.size() == 1 && selectedBrands.isEmpty() && selectedOptionValues.isEmpty()) {
            Integer cid = selectedCategoryIds.iterator().next();
            String cname = categoryNameById.getOrDefault(cid, "Kategori");
            heroResultHeading.setText(cname + " · " + count + " sonuç");
        } else if (selectedBrands.size() == 1 && selectedCategoryIds.isEmpty() && selectedOptionValues.isEmpty()) {
            String bname = selectedBrands.iterator().next();
            heroResultHeading.setText(bname + " Ürünleri · " + count + " sonuç");
        } else if (selectedOptionValues.size() == 1) {
            Map.Entry<String, Set<String>> first = selectedOptionValues.entrySet().iterator().next();
            if (first.getValue().size() == 1) {
                heroResultHeading.setText(first.getValue().iterator().next() + " · " + count + " sonuç");
                return;
            }
            heroResultHeading.setText("Filtrelenen Ürünler · " + count + " sonuç");
        } else if (hasActiveSidebarFilter()) {
            heroResultHeading.setText("Filtrelenen Ürünler · " + count + " sonuç");
        } else {
            heroResultHeading.setText("Tüm Ürünler · " + count + " sonuç");
        }
    }

    // =========================================================================
    // SOL AKORDEON FİLTRE SÜTUNU (Wraith İlhamlı Minimal LUNEN Akordeonları)
    // =========================================================================

    private void rebuildSidebarControls() {
        sidebarFiltersHost.removeAll();

        LunenComponents.RoundedPanel sidebarCard = new LunenComponents.RoundedPanel(
                new BorderLayout(), LunenTheme.RADIUS_MD, LunenTheme.BG_CARD, LunenTheme.BORDER
        );
        sidebarCard.setAlignmentX(LEFT_ALIGNMENT);

        JPanel stack = new JPanel();
        stack.setOpaque(false);
        stack.setLayout(new BoxLayout(stack, BoxLayout.Y_AXIS));

        Map<String, Map<String, Integer>> optionCounts = collectDynamicOptionCounts();
        List<String> optionNames = new ArrayList<>(optionCounts.keySet());

        // Odaklı arama/kategori sonuçlarında (en fazla 3 özellik grubu varsa) ilgili özellik akordeonlarını otomatik aç
        if (optionNames.size() <= 3) {
            for (String optName : optionNames) {
                String key = "OPT:" + optName;
                if (!manuallyClosedAccordions.contains(key)) {
                    openAccordions.add(key);
                }
            }
        }

        JPanel categoryBody = buildCategoryFilterBody();
        JPanel brandBody = buildBrandFilterBody();

        // 1. Fiyat Akordeonu
        stack.add(buildAccordionSection("PRICE", "Fiyat", buildPriceFilterBody(), true));

        // 2. Ürün Türü (Kategoriler) Akordeonu — yalnızca eşleşen kategoriler varsa göster
        if (categoryBody != null) {
            stack.add(buildAccordionSection("CATEGORY", "Ürün türü", categoryBody, true));
        }

        // 3. Markalar Akordeonu — yalnızca eşleşen markalar varsa göster
        if (brandBody != null) {
            stack.add(buildAccordionSection("BRAND", "Markalar", brandBody, true));
        }

        // 4. Yalnızca Stoktakiler (Toggle satırı)
        stack.add(buildInStockToggleRow(!optionNames.isEmpty()));

        // 5. Dinamik Özellik Akordeonları — yalnızca aranan/filtrelenen ürünlerde bulunan özellikler gösterilir
        for (int i = 0; i < optionNames.size(); i++) {
            String optName = optionNames.get(i);
            boolean hasBottomDivider = i < optionNames.size() - 1;
            stack.add(buildAccordionSection(
                    "OPT:" + optName,
                    optName,
                    buildDynamicOptionBody(optName, optionCounts.get(optName)),
                    hasBottomDivider
            ));
        }

        sidebarCard.add(stack, BorderLayout.CENTER);
        sidebarFiltersHost.add(sidebarCard);
        sidebarFiltersHost.revalidate();
        sidebarFiltersHost.repaint();
    }

    private JPanel buildAccordionSection(String key, String title, JPanel bodyContent, boolean bottomBorder) {
        boolean isOpen = openAccordions.contains(key);

        JPanel section = new JPanel(new BorderLayout(0, 0));
        section.setOpaque(false);
        if (bottomBorder) {
            section.setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, LunenTheme.BORDER));
        }

        JPanel headerRow = new JPanel(new BorderLayout(8, 0));
        headerRow.setOpaque(false);
        headerRow.setBorder(BorderFactory.createEmptyBorder(14, 16, 14, 16));
        headerRow.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

        JLabel titleLbl = new JLabel(title);
        titleLbl.setFont(LunenTheme.FONT_BODY_BOLD);
        titleLbl.setForeground(LunenTheme.TEXT_PRIMARY);

        JPanel circleChevron = new JPanel(new BorderLayout()) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(LunenTheme.BG_SUBTLE);
                g2.fillOval(0, 0, getWidth(), getHeight());
                g2.dispose();
                super.paintComponent(g);
            }
        };
        circleChevron.setOpaque(false);
        circleChevron.setPreferredSize(new Dimension(24, 24));
        JLabel chevIcon = new JLabel(
                isOpen ? LunenIcons.chevronUp(12, LunenTheme.TEXT_PRIMARY) : LunenIcons.chevronDown(12, LunenTheme.TEXT_SECONDARY),
                SwingConstants.CENTER
        );
        circleChevron.add(chevIcon, BorderLayout.CENTER);

        headerRow.add(titleLbl, BorderLayout.WEST);
        headerRow.add(circleChevron, BorderLayout.EAST);

        bodyContent.setBorder(BorderFactory.createEmptyBorder(0, 16, 14, 16));
        bodyContent.setVisible(isOpen);

        MouseAdapter toggleListener = new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (openAccordions.contains(key)) {
                    openAccordions.remove(key);
                    manuallyClosedAccordions.add(key);
                } else {
                    openAccordions.add(key);
                    manuallyClosedAccordions.remove(key);
                }
                boolean nowOpen = openAccordions.contains(key);
                bodyContent.setVisible(nowOpen);
                chevIcon.setIcon(nowOpen
                        ? LunenIcons.chevronUp(12, LunenTheme.TEXT_PRIMARY)
                        : LunenIcons.chevronDown(12, LunenTheme.TEXT_SECONDARY));
                sidebarFiltersHost.revalidate();
                page.revalidate();
                page.repaint();
            }
        };
        headerRow.addMouseListener(toggleListener);
        titleLbl.addMouseListener(toggleListener);
        circleChevron.addMouseListener(toggleListener);

        section.add(headerRow, BorderLayout.NORTH);
        section.add(bodyContent, BorderLayout.CENTER);
        return section;
    }

    private JPanel buildPriceFilterBody() {
        JPanel body = new JPanel();
        body.setOpaque(false);
        body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));

        JPanel inputsRow = new JPanel(new GridLayout(1, 2, 8, 0));
        inputsRow.setOpaque(false);
        inputsRow.setAlignmentX(LEFT_ALIGNMENT);

        sidebarMinPriceField = LunenComponents.createTextField("Min TL");
        sidebarMinPriceField.setPreferredSize(new Dimension(80, 34));
        if (activeMinPrice != null) {
            sidebarMinPriceField.setText(String.valueOf(activeMinPrice.intValue()));
        }

        sidebarMaxPriceField = LunenComponents.createTextField("Maks TL");
        sidebarMaxPriceField.setPreferredSize(new Dimension(80, 34));
        if (activeMaxPrice != null) {
            sidebarMaxPriceField.setText(String.valueOf(activeMaxPrice.intValue()));
        }

        Runnable applyTypedPrice = () -> {
            priceValidationLbl.setText(" ");
            Double min = parsePrice(sidebarMinPriceField.getText());
            Double max = parsePrice(sidebarMaxPriceField.getText());
            if ((sidebarMinPriceField.getText().trim().length() > 0 && min == null)
                    || (sidebarMaxPriceField.getText().trim().length() > 0 && max == null)) {
                priceValidationLbl.setText("Geçerli tutar girin.");
                return;
            }
            if (min != null && max != null && min > max) {
                priceValidationLbl.setText("Min > Maks olamaz.");
                return;
            }
            activeMinPrice = min;
            activeMaxPrice = max;
            applyFiltersAndRender(false);
        };

        sidebarMinPriceField.addActionListener(e -> applyTypedPrice.run());
        sidebarMaxPriceField.addActionListener(e -> applyTypedPrice.run());

        inputsRow.add(sidebarMinPriceField);
        inputsRow.add(sidebarMaxPriceField);

        priceValidationLbl = new JLabel(" ");
        priceValidationLbl.setFont(new Font("Segoe UI", Font.BOLD, 11));
        priceValidationLbl.setForeground(LunenTheme.DANGER);
        priceValidationLbl.setAlignmentX(LEFT_ALIGNMENT);

        JButton applyPriceBtn = LunenComponents.createSecondaryButton("Fiyatı Uygula");
        applyPriceBtn.setFont(LunenTheme.FONT_SMALL_BOLD);
        applyPriceBtn.setAlignmentX(LEFT_ALIGNMENT);
        applyPriceBtn.setMaximumSize(new Dimension(Integer.MAX_VALUE, 32));
        applyPriceBtn.addActionListener(e -> applyTypedPrice.run());

        // Hızlı fiyat aralığı hapları — yalnızca mevcut aramayla eşleşen ürünü olan (veya seçili) aralıklar gösterilir
        String[] tokens = currentKeywordTokens();
        JPanel presets = new JPanel(new GridLayout(0, 1, 0, 5));
        presets.setOpaque(false);
        presets.setAlignmentX(LEFT_ALIGNMENT);

        addPricePresetIfRelevant(presets, tokens, "0 – 1.500 TL", null, 1500.0);
        addPricePresetIfRelevant(presets, tokens, "1.500 – 5.000 TL", 1500.0, 5000.0);
        addPricePresetIfRelevant(presets, tokens, "5.000 – 15.000 TL", 5000.0, 15000.0);
        addPricePresetIfRelevant(presets, tokens, "15.000 TL üzeri", 15000.0, null);

        body.add(inputsRow);
        body.add(Box.createVerticalStrut(6));
        body.add(applyPriceBtn);
        body.add(Box.createVerticalStrut(4));
        body.add(priceValidationLbl);
        if (presets.getComponentCount() > 0) {
            body.add(Box.createVerticalStrut(6));
            body.add(presets);
        }
        return body;
    }

    private void addPricePresetIfRelevant(JPanel host, String[] tokens, String baseLabel, Double min, Double max) {
        int cnt = 0;
        for (EnrichedProduct ep : allEnrichedProducts) {
            if (matchesFacetContext(ep, tokens, true, true, min, max, true, null, null, null)) {
                cnt++;
            }
        }
        boolean selected = java.util.Objects.equals(activeMinPrice, min)
                && java.util.Objects.equals(activeMaxPrice, max)
                && (min != null || max != null);
        if (cnt > 0 || selected) {
            host.add(createPricePresetBtn(baseLabel + " (" + cnt + ")", min, max, selected));
        }
    }

    private JButton createPricePresetBtn(String label, Double min, Double max, boolean selected) {
        JButton btn = new JButton(label);
        btn.setFont(new Font("Segoe UI", Font.BOLD, 11));
        btn.setFocusPainted(false);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        btn.setBackground(selected ? LunenTheme.PRIMARY : LunenTheme.BG_PAGE);
        btn.setForeground(selected ? Color.WHITE : LunenTheme.TEXT_SECONDARY);
        btn.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(selected ? LunenTheme.PRIMARY : LunenTheme.BORDER),
                BorderFactory.createEmptyBorder(6, 8, 6, 8)
        ));
        btn.addActionListener(e -> {
            if (selected) {
                activeMinPrice = null;
                activeMaxPrice = null;
            } else {
                activeMinPrice = min;
                activeMaxPrice = max;
            }
            applyFiltersAndRender(true);
        });
        return btn;
    }

    private JPanel buildCategoryFilterBody() {
        String[] tokens = currentKeywordTokens();
        Map<Integer, Integer> counts = new HashMap<>();
        for (EnrichedProduct ep : allEnrichedProducts) {
            if (matchesFacetContext(ep, tokens, false, true, activeMinPrice, activeMaxPrice, true, null, null, null)) {
                counts.merge(ep.product.getCategoryId(), 1, Integer::sum);
            }
        }

        JPanel body = new JPanel();
        body.setOpaque(false);
        body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));
        int added = 0;

        for (Category cat : allCategories) {
            int cnt = counts.getOrDefault(cat.getId(), 0);
            boolean checked = selectedCategoryIds.contains(cat.getId());
            if (cnt == 0 && !checked) {
                continue;
            }
            JCheckBox cb = createFilterCheckBox(cat.getName() + " (" + cnt + ")", checked);
            cb.addActionListener(e -> {
                if (cb.isSelected()) {
                    selectedCategoryIds.add(cat.getId());
                } else {
                    selectedCategoryIds.remove(cat.getId());
                }
                applyFiltersAndRender(true);
            });
            body.add(cb);
            body.add(Box.createVerticalStrut(4));
            added++;
        }
        return added > 0 ? body : null;
    }

    private JPanel buildBrandFilterBody() {
        String[] tokens = currentKeywordTokens();
        Set<String> sortedBrands = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        Map<String, Integer> countsByLower = new HashMap<>();

        for (EnrichedProduct ep : allEnrichedProducts) {
            String rawBrand = ep.product.getBrand();
            if (rawBrand == null || rawBrand.isBlank()) continue;
            String clean = rawBrand.trim();
            if (matchesFacetContext(ep, tokens, true, false, activeMinPrice, activeMaxPrice, true, null, null, null)) {
                sortedBrands.add(clean);
                countsByLower.merge(clean.toLowerCase(TR_LOCALE), 1, Integer::sum);
            }
        }
        // Seçili olup anlık sayısı 0'a düşen marka varsa kaldırılabilmesi için listede tut
        for (String sel : selectedBrands) {
            sortedBrands.add(sel);
        }

        JPanel body = new JPanel();
        body.setOpaque(false);
        body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));
        int added = 0;

        for (String brand : sortedBrands) {
            int cnt = countsByLower.getOrDefault(brand.toLowerCase(TR_LOCALE), 0);
            boolean checked = selectedBrands.stream().anyMatch(s -> s.equalsIgnoreCase(brand));
            if (cnt == 0 && !checked) {
                continue;
            }
            JCheckBox cb = createFilterCheckBox(brand + " (" + cnt + ")", checked);
            cb.addActionListener(e -> {
                selectedBrands.removeIf(s -> s.equalsIgnoreCase(brand));
                if (cb.isSelected()) {
                    selectedBrands.add(brand);
                }
                applyFiltersAndRender(true);
            });
            body.add(cb);
            body.add(Box.createVerticalStrut(4));
            added++;
        }
        return added > 0 ? body : null;
    }

    private JPanel buildInStockToggleRow(boolean hasBottomBorder) {
        JPanel row = new JPanel(new BorderLayout(8, 0));
        row.setOpaque(false);
        if (hasBottomBorder) {
            row.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createMatteBorder(0, 0, 1, 0, LunenTheme.BORDER),
                    BorderFactory.createEmptyBorder(14, 16, 14, 16)
            ));
        } else {
            row.setBorder(BorderFactory.createEmptyBorder(14, 16, 14, 16));
        }

        JLabel lbl = new JLabel("Yalnızca stoktakiler");
        lbl.setFont(LunenTheme.FONT_BODY_BOLD);
        lbl.setForeground(LunenTheme.TEXT_PRIMARY);

        LunenPillToggle toggle = new LunenPillToggle(activeInStockOnly, nowOn -> {
            activeInStockOnly = nowOn;
            applyFiltersAndRender(true);
        });

        row.add(lbl, BorderLayout.WEST);
        row.add(toggle, BorderLayout.EAST);
        return row;
    }

    private Map<String, Map<String, Integer>> collectDynamicOptionCounts() {
        String[] tokens = currentKeywordTokens();

        // Önce katalogdaki tüm olası seçenek grup/değer şemasını sırasıyla topla
        Map<String, Set<String>> schema = new LinkedHashMap<>();
        for (EnrichedProduct ep : allEnrichedProducts) {
            for (Map.Entry<String, Set<String>> e : ep.optionValues.entrySet()) {
                schema.computeIfAbsent(e.getKey(), k -> new LinkedHashSet<>()).addAll(e.getValue());
            }
        }

        // Yalnızca mevcut arama + aktif filtre bağlamında >0 sonuç veren (veya seçili olan) seçenekleri ekle
        Map<String, Map<String, Integer>> relevant = new LinkedHashMap<>();
        for (Map.Entry<String, Set<String>> groupEntry : schema.entrySet()) {
            String optName = groupEntry.getKey();
            Set<String> activeSet = selectedOptionValues.getOrDefault(optName, Collections.emptySet());
            Map<String, Integer> valCounts = new LinkedHashMap<>();

            for (String candidateVal : groupEntry.getValue()) {
                int cnt = 0;
                for (EnrichedProduct ep : allEnrichedProducts) {
                    if (matchesFacetContext(ep, tokens, true, true, activeMinPrice, activeMaxPrice, true,
                            optName, optName, candidateVal)) {
                        cnt++;
                    }
                }
                if (cnt > 0 || activeSet.contains(candidateVal)) {
                    valCounts.put(candidateVal, cnt);
                }
            }

            if (!valCounts.isEmpty()) {
                relevant.put(optName, valCounts);
            }
        }
        return relevant;
    }

    private JPanel buildDynamicOptionBody(String optionName, Map<String, Integer> valueCounts) {
        JPanel body = new JPanel();
        body.setOpaque(false);
        body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));

        Set<String> activeSet = selectedOptionValues.getOrDefault(optionName, Collections.emptySet());
        for (Map.Entry<String, Integer> entry : valueCounts.entrySet()) {
            String val = entry.getKey();
            JCheckBox cb = createFilterCheckBox(val + " (" + entry.getValue() + ")", activeSet.contains(val));
            cb.addActionListener(e -> {
                Set<String> set = selectedOptionValues.computeIfAbsent(optionName, k -> new LinkedHashSet<>());
                if (cb.isSelected()) {
                    set.add(val);
                } else {
                    set.remove(val);
                    if (set.isEmpty()) {
                        selectedOptionValues.remove(optionName);
                    }
                }
                applyFiltersAndRender(false);
            });
            body.add(cb);
            body.add(Box.createVerticalStrut(4));
        }
        return body;
    }

    private JCheckBox createFilterCheckBox(String text, boolean selected) {
        JCheckBox cb = new JCheckBox(text, selected);
        cb.setOpaque(false);
        cb.setFocusPainted(false);
        cb.setFont(LunenTheme.FONT_SMALL);
        cb.setForeground(LunenTheme.TEXT_PRIMARY);
        cb.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        cb.setAlignmentX(LEFT_ALIGNMENT);
        return cb;
    }

    private Double parsePrice(String raw) {
        if (raw == null || raw.trim().isEmpty()) return null;
        try {
            double v = Double.parseDouble(raw.trim().replace(",", "."));
            return v >= 0 ? v : null;
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    // =========================================================================
    // SAĞ ÜRÜN KARTLARI IZGARASI
    // =========================================================================

    private void renderProductCards(List<EnrichedProduct> matched) {
        resultsGridHost.removeAll();

        if (matched.isEmpty()) {
            JPanel emptyCard = LunenComponents.createCardPanel(new BorderLayout(), 42);
            JPanel box = new JPanel();
            box.setOpaque(false);
            box.setLayout(new BoxLayout(box, BoxLayout.Y_AXIS));

            JLabel title = new JLabel("Eşleşen ürün bulunamadı");
            title.setFont(LunenTheme.FONT_H2);
            title.setForeground(LunenTheme.TEXT_PRIMARY);
            title.setAlignmentX(CENTER_ALIGNMENT);

            JLabel sub = new JLabel("Farklı bir arama terimi yazabilir veya sol menüdeki filtreleri sıfırlayabilirsiniz.");
            sub.setFont(LunenTheme.FONT_BODY);
            sub.setForeground(LunenTheme.TEXT_SECONDARY);
            sub.setAlignmentX(CENTER_ALIGNMENT);

            JButton clearBtn = LunenComponents.createSecondaryButton("Tüm Filtreleri Temizle");
            clearBtn.setAlignmentX(CENTER_ALIGNMENT);
            clearBtn.addActionListener(e -> {
                inlineSearchField.setText("");
                activeKeyword = "";
                clearSearchTextBtn.setVisible(false);
                resetAllFilters();
            });

            box.add(title);
            box.add(Box.createVerticalStrut(8));
            box.add(sub);
            box.add(Box.createVerticalStrut(16));
            box.add(clearBtn);

            emptyCard.add(box, BorderLayout.CENTER);
            resultsGridHost.add(emptyCard, BorderLayout.NORTH);
        } else {
            SessionManager sm = SessionManager.getInstance();
            Set<Integer> favIds = (sm.isLoggedIn() && sm.hasPermission(Permission.SHOP_AND_INTERACT))
                    ? favoriteDAO.getFavoriteProductIds(sm.getCurrentUser().getId())
                    : Collections.emptySet();

            ResponsiveWrapPanel grid = new ResponsiveWrapPanel(FlowLayout.LEFT, 16, 16);
            for (EnrichedProduct ep : matched) {
                Product p = ep.product;
                LunenProductCard card = new LunenProductCard(
                        p,
                        favIds.contains(p.getId()),
                        ep.stockBadgeCount,
                        selected -> {
                            if (onProductSelect != null) onProductSelect.accept(selected);
                        },
                        (prod, nowFav) -> {
                            SessionManager currSm = SessionManager.getInstance();
                            if (!currSm.isLoggedIn()) {
                                if (onAuthRequired != null) {
                                    onAuthRequired.accept("Ürünleri favorilerinize eklemek için giriş yapmanız gerekiyor.");
                                }
                                applyFiltersAndRender(false);
                                return;
                            }
                            if (!currSm.hasPermission(Permission.SHOP_AND_INTERACT)) {
                                JOptionPane.showMessageDialog(this, "Favori işlemleri yalnızca müşteri hesaplarına açıktır.");
                                applyFiltersAndRender(false);
                                return;
                            }
                            favoriteDAO.toggleFavorite(currSm.getCurrentUser().getId(), prod.getId());
                            if (onFavoriteChanged != null) {
                                onFavoriteChanged.run();
                            }
                        }
                );
                grid.add(card);
            }
            resultsGridHost.add(grid, BorderLayout.NORTH);
        }

        resultsGridHost.revalidate();
        resultsGridHost.repaint();
        page.revalidate();
        page.repaint();
    }

    public LunenFooter getFooter() { return footer; }
    public void setOnBack(Runnable onBack) { this.onBack = onBack; }
    public void setOnProductSelect(Consumer<Product> onProductSelect) { this.onProductSelect = onProductSelect; }
    public void setOnAuthRequired(Consumer<String> onAuthRequired) { this.onAuthRequired = onAuthRequired; }
    public void setOnFavoriteChanged(Runnable onFavoriteChanged) { this.onFavoriteChanged = onFavoriteChanged; }
    public void setOnSearchRecorded(Consumer<String> onSearchRecorded) { this.onSearchRecorded = onSearchRecorded; }

    /**
     * Minimal LUNEN hap anahtar (toggle switch) bileşeni ("Yalnızca stoktakiler").
     */
    private static class LunenPillToggle extends JComponent {
        private boolean selected;

        LunenPillToggle(boolean initialSelected, Consumer<Boolean> onToggle) {
            this.selected = initialSelected;
            setPreferredSize(new Dimension(40, 22));
            setMinimumSize(new Dimension(40, 22));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            addMouseListener(new MouseAdapter() {
                @Override
                public void mouseClicked(MouseEvent e) {
                    selected = !selected;
                    repaint();
                    if (onToggle != null) onToggle.accept(selected);
                }
            });
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int w = getWidth();
            int h = getHeight();

            g2.setColor(selected ? LunenTheme.ACCENT : LunenTheme.BORDER_STRONG);
            g2.fillRoundRect(0, 0, w, h, h, h);

            int knob = h - 6;
            int kx = selected ? (w - knob - 3) : 3;
            g2.setColor(Color.WHITE);
            g2.fillOval(kx, 3, knob, knob);
            g2.dispose();
        }
    }

    /**
     * Sol filtre sütununu geniş ekranda sabit 256px, sağ ürün ızgarasını kalan tam genişlikte,
     * dar ekranda (<780px) ise alt alta dizen responsive düzenleyici.
     */
    private static class CatalogBodySplitPanel extends JPanel {
        private final JComponent sidebar;
        private final JComponent content;
        private final int sidebarWidth;
        private final int gap;
        private final int breakpoint;

        CatalogBodySplitPanel(JComponent sidebar, JComponent content, int sidebarWidth, int gap, int breakpoint) {
            super(null);
            this.sidebar = sidebar;
            this.content = content;
            this.sidebarWidth = sidebarWidth;
            this.gap = gap;
            this.breakpoint = breakpoint;
            setOpaque(false);
            add(sidebar);
            add(content);
        }

        @Override
        public Dimension getPreferredSize() {
            int w = getWidth();
            if (w <= 0 && getParent() != null) w = getParent().getWidth();
            if (w <= 0) w = 1200;

            if (w < breakpoint) {
                sidebar.setSize(w, Math.max(1, sidebar.getHeight()));
                content.setSize(w, Math.max(1, content.getHeight()));
                int sh = sidebar.getPreferredSize().height;
                int ch = content.getPreferredSize().height;
                return new Dimension(w, sh + gap + ch);
            } else {
                int rightW = Math.max(240, w - sidebarWidth - gap);
                sidebar.setSize(sidebarWidth, Math.max(1, sidebar.getHeight()));
                content.setSize(rightW, Math.max(1, content.getHeight()));
                int sh = sidebar.getPreferredSize().height;
                int ch = content.getPreferredSize().height;
                return new Dimension(w, Math.max(sh, ch));
            }
        }

        @Override
        public Dimension getMinimumSize() {
            return getPreferredSize();
        }

        @Override
        public void doLayout() {
            int w = getWidth();
            if (w <= 0) return;

            if (w < breakpoint) {
                sidebar.setSize(w, Math.max(1, sidebar.getHeight()));
                int sh = sidebar.getPreferredSize().height;
                sidebar.setBounds(0, 0, w, sh);
                sidebar.doLayout();

                content.setSize(w, Math.max(1, content.getHeight()));
                int ch = content.getPreferredSize().height;
                content.setBounds(0, sh + gap, w, ch);
                content.doLayout();
            } else {
                int rightW = Math.max(240, w - sidebarWidth - gap);
                sidebar.setSize(sidebarWidth, Math.max(1, sidebar.getHeight()));
                int sh = sidebar.getPreferredSize().height;
                sidebar.setBounds(0, 0, sidebarWidth, sh);
                sidebar.doLayout();

                content.setSize(rightW, Math.max(1, content.getHeight()));
                int ch = content.getPreferredSize().height;
                content.setBounds(sidebarWidth + gap, 0, rightW, ch);
                content.doLayout();
            }
        }
    }
}
