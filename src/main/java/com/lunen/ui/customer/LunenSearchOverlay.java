package com.lunen.ui.customer;

import com.lunen.dao.CategoryDAO;
import com.lunen.dao.ProductDAO;
import com.lunen.model.Category;
import com.lunen.model.Product;
import com.lunen.model.ProductOption;
import com.lunen.model.ProductOptionValue;
import com.lunen.model.ProductVariant;
import com.lunen.ui.theme.LunenComponents;
import com.lunen.ui.theme.LunenIcons;
import com.lunen.ui.theme.LunenTheme;
import com.lunen.ui.theme.ResponsiveWrapPanel;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.Scrollable;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.LayoutManager;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.ActionEvent;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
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
 * Tek pencere (JFrame GlassPane) içinde açılan Wraith ilhamlı LUNEN Spotlight Arama Katmanı:
 * - Boşken: Üstte Son Aramalar + Son Baktıkların; altta solda 3 sekme (Kategoriler, Markalar, Özellikler) ve sağda keşif alanı.
 * - Yazarken: Otomatik tamamlama (Tab), "<sorgu> için ara" barı, Olası Kategoriler şeridi,
 *   solda filtrelenen ürünler listesi ve sağda fareyle üzerine gelinen ürünün canlı büyük önizleme kartı.
 */
public class LunenSearchOverlay extends JPanel {

    private static final Locale TR_LOCALE = Locale.of("tr", "TR");
    private static final String MODE_DISCOVERY = "DISCOVERY";
    private static final String MODE_LIVE_RESULTS = "LIVE";

    private static final String TAB_CATEGORIES = "CATEGORIES";
    private static final String TAB_BRANDS = "BRANDS";
    private static final String TAB_FEATURES = "FEATURES";

    private static final Pattern PRICE_UNDER_PATTERN =
            Pattern.compile("(\\d+(?:[.,]\\d+)?)\\s*tl\\s*alt[ıi]", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    private static final Pattern PRICE_OVER_PATTERN =
            Pattern.compile("(\\d+(?:[.,]\\d+)?)\\s*tl\\s*[üu]zeri", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

    private static class SearchableProduct {
        final Product product;
        final int totalStock;
        final Integer lowStock;
        final boolean hasPriceSpread;
        final Map<String, Set<String>> options;
        final String searchHaystackLower;

        SearchableProduct(Product product, int totalStock, Integer lowStock,
                          boolean hasPriceSpread, Map<String, Set<String>> options, String haystack) {
            this.product = product;
            this.totalStock = totalStock;
            this.lowStock = lowStock;
            this.hasPriceSpread = hasPriceSpread;
            this.options = options;
            this.searchHaystackLower = haystack;
        }
    }

    private final CategoryDAO categoryDAO;
    private final ProductDAO productDAO;

    // Geçmiş verileri (oturum boyunca korunur)
    private final List<String> recentQueries = new ArrayList<>();
    private final List<Product> recentlyViewedProducts = new ArrayList<>();

    // Katalog önbelleği
    private List<Category> cachedCategories = new ArrayList<>();
    private List<SearchableProduct> cachedProducts = new ArrayList<>();
    private Map<Integer, Integer> categoryProductCounts = new HashMap<>();
    private Map<Integer, String> categorySampleImages = new HashMap<>();

    // Spotlight kartı ve arama alanı
    private final LunenComponents.RoundedPanel modalCard;
    private final JTextField searchInput;
    private String ghostSuggestion = "";

    private final CardLayout bodyModeCards = new CardLayout();
    private final JPanel bodyModeHost = new JPanel(bodyModeCards);

    // Keşif Modu (Durum A) bileşenleri
    private final JPanel historySectionHost;
    private final Map<String, JButton> discoveryTabButtons = new LinkedHashMap<>();
    private final CardLayout discoveryContentCards = new CardLayout();
    private final JPanel discoveryContentHost = new JPanel(discoveryContentCards);
    private String activeDiscoveryTab = TAB_CATEGORIES;
    private Integer selectedFeatureCategoryId = null; // null = Tümü, -1 = Sadece Fiyat

    // Canlı Sonuç Modu (Durum B) bileşenleri
    private final JLabel searchAllPromptLbl;
    private final JPanel matchedCategoriesRow;
    private final JPanel matchedProductsListPanel;
    private final JPanel hoverPreviewHost;
    private Product currentPreviewProduct;

    private boolean suppressInputEvents = false;

    private Consumer<Product> onProductSelect;
    private Consumer<CatalogFilterPanel.FilterCriteria> onSubmitCriteria;

    public LunenSearchOverlay(CategoryDAO categoryDAO, ProductDAO productDAO) {
        super(null);
        this.categoryDAO = categoryDAO;
        this.productDAO = productDAO;
        setOpaque(false);
        setVisible(false);

        // Arka plan tıklamalarının alt katmana sızmasını engelle; kart dışına tıklanınca kapat
        MouseAdapter backdropGuard = new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                Point p = e.getPoint();
                if (!modalCard.getBounds().contains(p)) {
                    hideOverlay();
                }
            }
        };
        addMouseListener(backdropGuard);
        addMouseMotionListener(new MouseAdapter() {});
        addMouseWheelListener(e -> {});

        // ESC tuşu ile her yerden kapatma
        getInputMap(JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT)
                .put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "closeOverlay");
        getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW)
                .put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "closeOverlay");
        getActionMap().put("closeOverlay", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                hideOverlay();
            }
        });

        // Ortalanmış Ana Spotlight Kartı
        modalCard = new LunenComponents.RoundedPanel(
                new BorderLayout(0, 0), LunenTheme.RADIUS_LG, LunenTheme.BG_CARD, LunenTheme.BORDER
        );

        // 1. Üst Arama Satırı (Büyüteç + Ghost Tamamlamalı Giriş + Kapat/Temizle)
        JPanel topSearchBar = new JPanel(new BorderLayout(12, 0));
        topSearchBar.setOpaque(false);
        topSearchBar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, LunenTheme.BORDER),
                BorderFactory.createEmptyBorder(16, 22, 16, 22)
        ));

        JLabel searchIconLbl = new JLabel(LunenIcons.search(18, LunenTheme.TEXT_SECONDARY));

        searchInput = new JTextField() {
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                String typed = getText();
                if (!typed.isEmpty() && !ghostSuggestion.isEmpty()
                        && ghostSuggestion.toLowerCase(TR_LOCALE).startsWith(typed.toLowerCase(TR_LOCALE))
                        && ghostSuggestion.length() > typed.length()) {
                    Graphics2D g2 = (Graphics2D) g.create();
                    g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                    g2.setFont(getFont());
                    FontMetrics fm = g2.getFontMetrics();
                    Insets in = getInsets();
                    int typedW = fm.stringWidth(typed);
                    int y = (getHeight() - fm.getHeight()) / 2 + fm.getAscent();
                    String suffix = ghostSuggestion.substring(typed.length());
                    g2.setColor(LunenTheme.TEXT_MUTED);
                    g2.drawString(suffix, in.left + typedW, y);

                    // Küçük "Tab" ipucu kutusu
                    int suffixW = fm.stringWidth(suffix);
                    int badgeX = in.left + typedW + suffixW + 8;
                    Font badgeFont = new Font("Segoe UI", Font.BOLD, 10);
                    g2.setFont(badgeFont);
                    FontMetrics bfm = g2.getFontMetrics();
                    int bw = bfm.stringWidth("Tab") + 10;
                    int bh = 18;
                    int by = (getHeight() - bh) / 2;
                    if (badgeX + bw < getWidth() - 8) {
                        g2.setColor(LunenTheme.BG_SUBTLE);
                        g2.fillRoundRect(badgeX, by, bw, bh, 6, 6);
                        g2.setColor(LunenTheme.BORDER_STRONG);
                        g2.drawRoundRect(badgeX, by, bw, bh, 6, 6);
                        g2.setColor(LunenTheme.TEXT_SECONDARY);
                        g2.drawString("Tab", badgeX + 5, by + ((bh - bfm.getHeight()) / 2) + bfm.getAscent());
                    }
                    g2.dispose();
                }
            }
        };
        searchInput.setFont(new Font("Segoe UI", Font.PLAIN, 17));
        searchInput.setForeground(LunenTheme.TEXT_PRIMARY);
        searchInput.setOpaque(false);
        searchInput.setBorder(BorderFactory.createEmptyBorder(2, 0, 2, 0));
        searchInput.putClientProperty("JTextField.placeholderText", "W1 Wireless Mouse, klavye veya 4000 TL altı mouse...");
        searchInput.setFocusTraversalKeysEnabled(false);

        searchInput.addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                if (e.getKeyCode() == KeyEvent.VK_TAB && !ghostSuggestion.isEmpty()) {
                    String typed = searchInput.getText();
                    if (!typed.isEmpty() && ghostSuggestion.toLowerCase(TR_LOCALE).startsWith(typed.toLowerCase(TR_LOCALE))) {
                        e.consume();
                        searchInput.setText(ghostSuggestion);
                        searchInput.setCaretPosition(ghostSuggestion.length());
                    }
                } else if (e.getKeyCode() == KeyEvent.VK_ESCAPE) {
                    hideOverlay();
                }
            }
        });
        searchInput.addActionListener(e -> submitTypedQuery());
        searchInput.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { onQueryChanged(); }
            @Override public void removeUpdate(DocumentEvent e) { onQueryChanged(); }
            @Override public void changedUpdate(DocumentEvent e) { onQueryChanged(); }
        });

        JButton closeOrClearBtn = createCircleCloseButton();
        closeOrClearBtn.addActionListener(e -> {
            if (!searchInput.getText().isEmpty()) {
                searchInput.setText("");
                searchInput.requestFocusInWindow();
            } else {
                hideOverlay();
            }
        });

        topSearchBar.add(searchIconLbl, BorderLayout.WEST);
        topSearchBar.add(searchInput, BorderLayout.CENTER);
        topSearchBar.add(closeOrClearBtn, BorderLayout.EAST);

        // 2. Durum A: Keşif Modu Gövdesi
        JPanel discoveryView = new JPanel(new BorderLayout(0, 12));
        discoveryView.setOpaque(false);
        discoveryView.setBorder(BorderFactory.createEmptyBorder(14, 22, 18, 22));

        historySectionHost = new JPanel();
        historySectionHost.setOpaque(false);
        historySectionHost.setLayout(new BoxLayout(historySectionHost, BoxLayout.Y_AXIS));

        JPanel discoveryMainSplit = new JPanel(new BorderLayout(18, 0));
        discoveryMainSplit.setOpaque(false);

        // Sol 3'lü Sekme Menüsü (Yalnızca Kategoriler, Markalar, Özellikler)
        JPanel leftRail = new JPanel();
        leftRail.setOpaque(false);
        leftRail.setLayout(new BoxLayout(leftRail, BoxLayout.Y_AXIS));
        leftRail.setPreferredSize(new Dimension(176, 100));

        addDiscoveryNavButton(leftRail, TAB_CATEGORIES, "Kategoriler", LunenIcons.grid(16, LunenTheme.TEXT_PRIMARY));
        leftRail.add(Box.createVerticalStrut(6));
        addDiscoveryNavButton(leftRail, TAB_BRANDS, "Markalar", LunenIcons.tag(16, LunenTheme.TEXT_PRIMARY));
        leftRail.add(Box.createVerticalStrut(6));
        addDiscoveryNavButton(leftRail, TAB_FEATURES, "Özellikler", LunenIcons.sliders(16, LunenTheme.TEXT_PRIMARY));
        leftRail.add(Box.createVerticalGlue());

        discoveryContentHost.setOpaque(false);

        discoveryMainSplit.add(leftRail, BorderLayout.WEST);
        discoveryMainSplit.add(discoveryContentHost, BorderLayout.CENTER);

        discoveryView.add(historySectionHost, BorderLayout.NORTH);
        discoveryView.add(discoveryMainSplit, BorderLayout.CENTER);

        // 3. Durum B: Canlı Filtreleme & Hover Önizleme Gövdesi
        JPanel liveView = new JPanel(new BorderLayout(0, 12));
        liveView.setOpaque(false);
        liveView.setBorder(BorderFactory.createEmptyBorder(14, 22, 18, 22));

        JPanel liveTopBlock = new JPanel();
        liveTopBlock.setOpaque(false);
        liveTopBlock.setLayout(new BoxLayout(liveTopBlock, BoxLayout.Y_AXIS));

        // "<sorgu> için ara" aksiyon çubuğu
        LunenComponents.RoundedPanel searchPromptBar = new LunenComponents.RoundedPanel(
                new BorderLayout(10, 0), 10, LunenTheme.BG_SUBTLE, null
        );
        searchPromptBar.setBorder(BorderFactory.createEmptyBorder(8, 10, 8, 14));
        searchPromptBar.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        searchPromptBar.setAlignmentX(LEFT_ALIGNMENT);
        searchPromptBar.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));

        LunenComponents.RoundedPanel darkSearchSquare = new LunenComponents.RoundedPanel(
                new BorderLayout(), 8, LunenTheme.PRIMARY, null
        );
        darkSearchSquare.setPreferredSize(new Dimension(28, 28));
        darkSearchSquare.add(new JLabel(LunenIcons.search(14, Color.WHITE), SwingConstants.CENTER), BorderLayout.CENTER);

        searchAllPromptLbl = new JLabel();
        searchAllPromptLbl.setFont(LunenTheme.FONT_BODY);
        searchAllPromptLbl.setForeground(LunenTheme.TEXT_PRIMARY);

        JLabel enterHintLbl = new JLabel("Enter");
        enterHintLbl.setFont(LunenTheme.FONT_SMALL_BOLD);
        enterHintLbl.setForeground(LunenTheme.TEXT_MUTED);

        searchPromptBar.add(darkSearchSquare, BorderLayout.WEST);
        searchPromptBar.add(searchAllPromptLbl, BorderLayout.CENTER);
        searchPromptBar.add(enterHintLbl, BorderLayout.EAST);

        MouseAdapter submitClick = new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                submitTypedQuery();
            }
        };
        searchPromptBar.addMouseListener(submitClick);
        searchAllPromptLbl.addMouseListener(submitClick);

        matchedCategoriesRow = new JPanel(new GridLayout(1, 0, 10, 0));
        matchedCategoriesRow.setOpaque(false);
        matchedCategoriesRow.setAlignmentX(LEFT_ALIGNMENT);
        matchedCategoriesRow.setBorder(BorderFactory.createEmptyBorder(10, 0, 2, 0));

        // "Ürünler" başlığı + "Tümünü görüntüle ›" (Koleksiyonlar yok)
        JPanel productsHeaderRow = new JPanel(new BorderLayout());
        productsHeaderRow.setOpaque(false);
        productsHeaderRow.setAlignmentX(LEFT_ALIGNMENT);
        productsHeaderRow.setBorder(BorderFactory.createEmptyBorder(8, 0, 2, 0));
        productsHeaderRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 30));

        JLabel productsSectionTitle = new JLabel("Ürünler");
        productsSectionTitle.setFont(LunenTheme.FONT_BODY_BOLD);
        productsSectionTitle.setForeground(LunenTheme.TEXT_PRIMARY);

        JButton viewAllBtn = new JButton("Tümünü görüntüle", LunenIcons.chevronRight(12, LunenTheme.TEXT_SECONDARY));
        viewAllBtn.setHorizontalTextPosition(SwingConstants.LEFT);
        viewAllBtn.setIconTextGap(4);
        viewAllBtn.setFont(LunenTheme.FONT_SMALL_BOLD);
        viewAllBtn.setForeground(LunenTheme.TEXT_SECONDARY);
        viewAllBtn.setContentAreaFilled(false);
        viewAllBtn.setBorderPainted(false);
        viewAllBtn.setFocusPainted(false);
        viewAllBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        viewAllBtn.addActionListener(e -> submitTypedQuery());

        productsHeaderRow.add(productsSectionTitle, BorderLayout.WEST);
        productsHeaderRow.add(viewAllBtn, BorderLayout.EAST);

        liveTopBlock.add(searchPromptBar);
        liveTopBlock.add(matchedCategoriesRow);
        liveTopBlock.add(productsHeaderRow);

        // Sol: Filtrelenen Ürün Satırları | Sağ: Canlı Hover Önizleme Vitrin Kartı
        JPanel liveSplitBody = new JPanel(new GridLayout(1, 2, 18, 0));
        liveSplitBody.setOpaque(false);

        matchedProductsListPanel = new JPanel();
        matchedProductsListPanel.setOpaque(false);
        matchedProductsListPanel.setLayout(new BoxLayout(matchedProductsListPanel, BoxLayout.Y_AXIS));

        JScrollPane listScroll = new JScrollPane(matchedProductsListPanel);
        listScroll.setBorder(BorderFactory.createEmptyBorder());
        listScroll.getViewport().setBackground(LunenTheme.BG_CARD);
        listScroll.getVerticalScrollBar().setUnitIncrement(18);
        listScroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);

        hoverPreviewHost = new JPanel(new BorderLayout());
        hoverPreviewHost.setOpaque(false);

        liveSplitBody.add(listScroll);
        liveSplitBody.add(hoverPreviewHost);

        liveView.add(liveTopBlock, BorderLayout.NORTH);
        liveView.add(liveSplitBody, BorderLayout.CENTER);

        bodyModeHost.setOpaque(false);
        bodyModeHost.add(discoveryView, MODE_DISCOVERY);
        bodyModeHost.add(liveView, MODE_LIVE_RESULTS);

        modalCard.add(topSearchBar, BorderLayout.NORTH);
        modalCard.add(bodyModeHost, BorderLayout.CENTER);
        add(modalCard);
    }

    // =========================================================================
    // AÇILIŞ / KAPANIŞ VE GEÇMİŞ KAYDI
    // =========================================================================

    public void showOverlay(String initialText) {
        refreshCatalogCache();
        rebuildHistoryBlock();
        rebuildDiscoveryTabsContent();
        selectDiscoveryTab(activeDiscoveryTab);

        setVisible(true);
        revalidate();
        repaint();

        suppressInputEvents = true;
        searchInput.setText(initialText != null ? initialText : "");
        suppressInputEvents = false;
        onQueryChanged();

        SwingUtilities.invokeLater(() -> {
            searchInput.requestFocusInWindow();
            searchInput.setCaretPosition(searchInput.getText().length());
        });
    }

    public void hideOverlay() {
        setVisible(false);
    }

    public void recordSearchQuery(String query) {
        if (query == null) return;
        String clean = query.trim();
        if (clean.isEmpty()) return;
        recentQueries.removeIf(q -> q.equalsIgnoreCase(clean));
        recentQueries.add(0, clean);
        while (recentQueries.size() > 6) {
            recentQueries.remove(recentQueries.size() - 1);
        }
    }

    public void recordViewedProduct(Product product) {
        if (product == null || product.getId() <= 0) return;
        recentlyViewedProducts.removeIf(p -> p.getId() == product.getId());
        recentlyViewedProducts.add(0, product);
        while (recentlyViewedProducts.size() > 4) {
            recentlyViewedProducts.remove(recentlyViewedProducts.size() - 1);
        }
    }

    @Override
    public void doLayout() {
        int w = getWidth();
        int h = getHeight();
        int cardW = Math.min(920, Math.max(480, w - 48));
        int cardH = Math.min(600, Math.max(420, h - 64));
        int x = (w - cardW) / 2;
        int y = Math.max(24, Math.min(54, (h - cardH) / 2));
        modalCard.setBounds(x, y, cardW, cardH);
        modalCard.validate();
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setColor(new Color(0x18, 0x18, 0x1B, 115));
        g2.fillRect(0, 0, getWidth(), getHeight());
        g2.dispose();
        super.paintComponent(g);
    }

    // =========================================================================
    // KATALOG ÖNBELLEĞİ VE ARAMA MOTORU
    // =========================================================================

    private void refreshCatalogCache() {
        cachedCategories = new ArrayList<>(categoryDAO.getAllCategories());
        cachedCategories.sort(Comparator.comparingInt(Category::getId));

        List<Product> prods = productDAO.getAllProducts(true);
        cachedProducts = new ArrayList<>(prods.size());
        categoryProductCounts.clear();
        categorySampleImages.clear();

        for (Product p : prods) {
            categoryProductCounts.merge(p.getCategoryId(), 1, Integer::sum);
            if (p.getImagePath() != null && !p.getImagePath().isBlank()) {
                categorySampleImages.putIfAbsent(p.getCategoryId(), p.getImagePath());
            }

            List<ProductVariant> variants = productDAO.getVariantsByProductId(p.getId(), true);
            int totalStock = 0;
            int minPositive = Integer.MAX_VALUE;
            double minP = Double.MAX_VALUE;
            double maxP = 0.0;
            Map<String, Set<String>> opts = new LinkedHashMap<>();

            for (ProductVariant v : variants) {
                totalStock += Math.max(0, v.getStock());
                if (v.getStock() > 0 && v.getStock() < minPositive) {
                    minPositive = v.getStock();
                }
                minP = Math.min(minP, v.getPrice());
                maxP = Math.max(maxP, v.getPrice());
                for (Map.Entry<String, String> e : v.getOptions().entrySet()) {
                    opts.computeIfAbsent(e.getKey(), k -> new LinkedHashSet<>()).add(e.getValue());
                }
            }
            for (ProductOption po : productDAO.getOptionsWithValues(p.getId())) {
                Set<String> set = opts.computeIfAbsent(po.getOptionName(), k -> new LinkedHashSet<>());
                for (ProductOptionValue val : po.getValues()) {
                    set.add(val.getValueName());
                }
            }

            StringBuilder hay = new StringBuilder();
            if (p.getName() != null) hay.append(p.getName()).append(' ');
            if (p.getBrand() != null) hay.append(p.getBrand()).append(' ');
            if (p.getCategoryName() != null) hay.append(p.getCategoryName()).append(' ');
            if (p.getDescription() != null) hay.append(p.getDescription()).append(' ');
            for (Map.Entry<String, Set<String>> e : opts.entrySet()) {
                hay.append(e.getKey()).append(' ');
                for (String v : e.getValue()) hay.append(v).append(' ');
            }

            Integer low = (totalStock > 0 && minPositive < 10) ? minPositive : null;
            boolean spread = variants.size() > 1 && maxP > minP;
            cachedProducts.add(new SearchableProduct(
                    p, totalStock, low, spread, opts, hay.toString().toLowerCase(TR_LOCALE)
            ));
        }
    }

    private void onQueryChanged() {
        if (suppressInputEvents) return;
        String raw = searchInput.getText();
        String trimmed = raw.trim();

        if (trimmed.isEmpty()) {
            ghostSuggestion = "";
            bodyModeCards.show(bodyModeHost, MODE_DISCOVERY);
            searchInput.repaint();
            return;
        }

        ghostSuggestion = computeGhostSuggestion(raw);
        searchInput.repaint();

        renderLivePredictions(trimmed);
        bodyModeCards.show(bodyModeHost, MODE_LIVE_RESULTS);
    }

    private String computeGhostSuggestion(String typed) {
        String lower = typed.toLowerCase(TR_LOCALE);
        for (SearchableProduct sp : cachedProducts) {
            String name = sp.product.getName();
            if (name != null && name.toLowerCase(TR_LOCALE).startsWith(lower)) {
                return typed + name.substring(typed.length());
            }
        }
        for (Category cat : cachedCategories) {
            String name = cat.getName();
            if (name != null && name.toLowerCase(TR_LOCALE).startsWith(lower)) {
                return typed + name.substring(typed.length());
            }
        }
        for (SearchableProduct sp : cachedProducts) {
            String brand = sp.product.getBrand();
            if (brand != null && brand.toLowerCase(TR_LOCALE).startsWith(lower)) {
                return typed + brand.substring(typed.length());
            }
        }
        return "";
    }

    /**
     * "4000 TL altı mouse" veya "5000 TL üzeri monitör" gibi doğal dil fiyat ifadelerini de çözer.
     */
    private CatalogFilterPanel.FilterCriteria parseSmartCriteria(String rawQuery) {
        CatalogFilterPanel.FilterCriteria criteria = new CatalogFilterPanel.FilterCriteria();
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

    private void submitTypedQuery() {
        String raw = searchInput.getText().trim();
        if (!raw.isEmpty()) {
            recordSearchQuery(raw);
        }
        CatalogFilterPanel.FilterCriteria criteria = parseSmartCriteria(raw);
        hideOverlay();
        if (onSubmitCriteria != null) {
            onSubmitCriteria.accept(criteria);
        }
    }

    // =========================================================================
    // DURUM A: GEÇMİŞ + KEŞİF SEKMELERİ (Kategoriler | Markalar | Özellikler)
    // =========================================================================

    private void rebuildHistoryBlock() {
        historySectionHost.removeAll();
        boolean hasQueries = !recentQueries.isEmpty();
        boolean hasViewed = !recentlyViewedProducts.isEmpty();

        if (!hasQueries && !hasViewed) {
            historySectionHost.setVisible(false);
            return;
        }
        historySectionHost.setVisible(true);

        if (hasQueries) {
            JPanel queriesRow = new JPanel(new BorderLayout(8, 0));
            queriesRow.setOpaque(false);
            queriesRow.setAlignmentX(LEFT_ALIGNMENT);

            JPanel chipsFlow = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 2));
            chipsFlow.setOpaque(false);

            for (String q : new ArrayList<>(recentQueries)) {
                chipsFlow.add(createRecentQueryChip(q));
            }

            JButton clearAllBtn = new JButton("Temizle");
            clearAllBtn.setFont(LunenTheme.FONT_SMALL);
            clearAllBtn.setForeground(LunenTheme.TEXT_MUTED);
            clearAllBtn.setContentAreaFilled(false);
            clearAllBtn.setBorderPainted(false);
            clearAllBtn.setFocusPainted(false);
            clearAllBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            clearAllBtn.addActionListener(e -> {
                recentQueries.clear();
                rebuildHistoryBlock();
                modalCard.revalidate();
                modalCard.repaint();
            });

            queriesRow.add(chipsFlow, BorderLayout.CENTER);
            queriesRow.add(clearAllBtn, BorderLayout.EAST);
            historySectionHost.add(queriesRow);
            if (hasViewed) {
                historySectionHost.add(Box.createVerticalStrut(10));
            }
        }

        if (hasViewed) {
            JLabel viewedHeading = new JLabel("Son baktıkların");
            viewedHeading.setFont(LunenTheme.FONT_SMALL_BOLD);
            viewedHeading.setForeground(LunenTheme.TEXT_MUTED);
            viewedHeading.setAlignmentX(LEFT_ALIGNMENT);

            JPanel viewedStrip = new JPanel(new GridLayout(1, 4, 10, 0));
            viewedStrip.setOpaque(false);
            viewedStrip.setAlignmentX(LEFT_ALIGNMENT);
            viewedStrip.setBorder(BorderFactory.createEmptyBorder(6, 0, 4, 0));

            for (int i = 0; i < 4; i++) {
                if (i < recentlyViewedProducts.size()) {
                    viewedStrip.add(createRecentlyViewedCard(recentlyViewedProducts.get(i)));
                } else {
                    JPanel spacer = new JPanel();
                    spacer.setOpaque(false);
                    viewedStrip.add(spacer);
                }
            }

            historySectionHost.add(viewedHeading);
            historySectionHost.add(viewedStrip);
        }

        JPanel divider = new JPanel();
        divider.setBackground(LunenTheme.BORDER);
        divider.setPreferredSize(new Dimension(100, 1));
        divider.setMaximumSize(new Dimension(Integer.MAX_VALUE, 1));
        divider.setAlignmentX(LEFT_ALIGNMENT);
        historySectionHost.add(Box.createVerticalStrut(8));
        historySectionHost.add(divider);
    }

    private JPanel createRecentQueryChip(String query) {
        LunenComponents.RoundedPanel chip = new LunenComponents.RoundedPanel(
                new FlowLayout(FlowLayout.LEFT, 6, 4), 16, LunenTheme.BG_SUBTLE, LunenTheme.BORDER
        );

        JButton textBtn = new JButton(query, LunenIcons.history(13, LunenTheme.TEXT_SECONDARY));
        textBtn.setFont(LunenTheme.FONT_SMALL_BOLD);
        textBtn.setForeground(LunenTheme.TEXT_PRIMARY);
        textBtn.setIconTextGap(5);
        textBtn.setContentAreaFilled(false);
        textBtn.setBorderPainted(false);
        textBtn.setFocusPainted(false);
        textBtn.setBorder(BorderFactory.createEmptyBorder(0, 2, 0, 0));
        textBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        textBtn.addActionListener(e -> {
            CatalogFilterPanel.FilterCriteria criteria = parseSmartCriteria(query);
            hideOverlay();
            if (onSubmitCriteria != null) onSubmitCriteria.accept(criteria);
        });

        JButton removeBtn = new JButton(LunenIcons.close(11, LunenTheme.TEXT_MUTED));
        removeBtn.setContentAreaFilled(false);
        removeBtn.setBorderPainted(false);
        removeBtn.setFocusPainted(false);
        removeBtn.setBorder(BorderFactory.createEmptyBorder(0, 2, 0, 2));
        removeBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        removeBtn.addActionListener(e -> {
            recentQueries.removeIf(q -> q.equalsIgnoreCase(query));
            rebuildHistoryBlock();
            modalCard.revalidate();
            modalCard.repaint();
        });

        chip.add(textBtn);
        chip.add(removeBtn);
        return chip;
    }

    private JPanel createRecentlyViewedCard(Product p) {
        Product fresh = productDAO.getProductById(p.getId());
        Product target = fresh != null ? fresh : p;

        LunenComponents.RoundedPanel card = new LunenComponents.RoundedPanel(
                new BorderLayout(8, 0), 10, LunenTheme.BG_PAGE, LunenTheme.BORDER
        );
        card.setBorder(BorderFactory.createEmptyBorder(6, 8, 6, 8));
        card.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

        JLabel thumb = createCompactThumb(target.getImagePath(), target.getBrand(), 38);

        JPanel info = new JPanel();
        info.setOpaque(false);
        info.setLayout(new BoxLayout(info, BoxLayout.Y_AXIS));

        JLabel nameLbl = new JLabel(target.getName());
        nameLbl.setFont(LunenTheme.FONT_SMALL_BOLD);
        nameLbl.setForeground(LunenTheme.TEXT_PRIMARY);

        JLabel priceLbl = new JLabel(LunenTheme.formatPrice(target.getMinPrice()));
        priceLbl.setFont(new Font("Segoe UI", Font.PLAIN, 11));
        priceLbl.setForeground(LunenTheme.TEXT_SECONDARY);

        info.add(nameLbl);
        info.add(Box.createVerticalStrut(2));
        info.add(priceLbl);

        card.add(thumb, BorderLayout.WEST);
        card.add(info, BorderLayout.CENTER);

        MouseAdapter clicker = new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                card.setBorderColor(LunenTheme.PRIMARY);
                card.setFillColor(LunenTheme.BG_CARD);
            }
            @Override
            public void mouseExited(MouseEvent e) {
                card.setBorderColor(LunenTheme.BORDER);
                card.setFillColor(LunenTheme.BG_PAGE);
            }
            @Override
            public void mouseClicked(MouseEvent e) {
                hideOverlay();
                if (onProductSelect != null) onProductSelect.accept(target);
            }
        };
        card.addMouseListener(clicker);
        thumb.addMouseListener(clicker);
        nameLbl.addMouseListener(clicker);
        priceLbl.addMouseListener(clicker);
        return card;
    }

    private void addDiscoveryNavButton(JPanel rail, String tabKey, String label, Icon icon) {
        JButton btn = new JButton(label, icon);
        btn.setHorizontalAlignment(SwingConstants.LEFT);
        btn.setIconTextGap(10);
        btn.setFont(LunenTheme.FONT_BODY_BOLD);
        btn.setFocusPainted(false);
        btn.setBorderPainted(false);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        btn.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
        btn.setPreferredSize(new Dimension(172, 40));
        btn.setBorder(BorderFactory.createEmptyBorder(8, 12, 8, 12));
        btn.addActionListener(e -> selectDiscoveryTab(tabKey));
        discoveryTabButtons.put(tabKey, btn);
        rail.add(btn);
    }

    private void selectDiscoveryTab(String tabKey) {
        this.activeDiscoveryTab = tabKey;
        discoveryContentCards.show(discoveryContentHost, tabKey);
        for (Map.Entry<String, JButton> entry : discoveryTabButtons.entrySet()) {
            boolean active = entry.getKey().equals(tabKey);
            JButton btn = entry.getValue();
            btn.setOpaque(active);
            btn.setContentAreaFilled(active);
            btn.setBackground(active ? LunenTheme.BG_SUBTLE : LunenTheme.BG_CARD);
            btn.setForeground(active ? LunenTheme.TEXT_PRIMARY : LunenTheme.TEXT_SECONDARY);
        }
        discoveryContentHost.revalidate();
        discoveryContentHost.repaint();
    }

    private void rebuildDiscoveryTabsContent() {
        discoveryContentHost.removeAll();
        discoveryContentHost.add(wrapCleanScroll(buildDiscoveryCategoriesTab()), TAB_CATEGORIES);
        discoveryContentHost.add(wrapCleanScroll(buildDiscoveryBrandsTab()), TAB_BRANDS);
        discoveryContentHost.add(wrapCleanScroll(buildDiscoveryFeaturesTab()), TAB_FEATURES);
    }

    private JScrollPane wrapCleanScroll(JComponent view) {
        ViewportWidthPanel wrapper = new ViewportWidthPanel(new BorderLayout());
        wrapper.add(view, BorderLayout.NORTH);
        JScrollPane sp = new JScrollPane(wrapper);
        sp.setBorder(BorderFactory.createEmptyBorder());
        sp.getViewport().setBackground(LunenTheme.BG_CARD);
        sp.getVerticalScrollBar().setUnitIncrement(18);
        sp.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        return sp;
    }

    private JPanel buildDiscoveryCategoriesTab() {
        JPanel root = new JPanel(new BorderLayout(0, 10));
        root.setOpaque(false);

        JLabel heading = new JLabel("Kategoriler");
        heading.setFont(LunenTheme.FONT_SMALL_BOLD);
        heading.setForeground(LunenTheme.TEXT_MUTED);
        root.add(heading, BorderLayout.NORTH);

        ResponsiveWrapPanel grid = new ResponsiveWrapPanel(FlowLayout.LEFT, 12, 12);
        grid.setOpaque(false);

        for (Category cat : cachedCategories) {
            int count = categoryProductCounts.getOrDefault(cat.getId(), 0);
            LunenComponents.RoundedPanel tile = new LunenComponents.RoundedPanel(
                    new BorderLayout(0, 6), 12, LunenTheme.BG_PAGE, LunenTheme.BORDER
            );
            tile.setPreferredSize(new Dimension(152, 118));
            tile.setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));
            tile.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

            JPanel topMeta = new JPanel(new BorderLayout());
            topMeta.setOpaque(false);
            JLabel nameLbl = new JLabel(cat.getName());
            nameLbl.setFont(LunenTheme.FONT_BODY_BOLD);
            nameLbl.setForeground(LunenTheme.TEXT_PRIMARY);
            JLabel cntLbl = new JLabel(String.valueOf(count));
            cntLbl.setFont(LunenTheme.FONT_SMALL);
            cntLbl.setForeground(LunenTheme.TEXT_MUTED);
            topMeta.add(nameLbl, BorderLayout.WEST);
            topMeta.add(cntLbl, BorderLayout.EAST);

            String imgPath = (cat.getImagePath() != null && getClass().getResource("/" + cat.getImagePath()) != null)
                    ? cat.getImagePath()
                    : categorySampleImages.get(cat.getId());
            JLabel imgBox = LunenComponents.createProductImageBox(imgPath, cat.getName(), 126, 68);
            imgBox.setOpaque(false);

            tile.add(topMeta, BorderLayout.NORTH);
            tile.add(imgBox, BorderLayout.CENTER);

            MouseAdapter clicker = new MouseAdapter() {
                @Override
                public void mouseEntered(MouseEvent e) {
                    tile.setBorderColor(LunenTheme.PRIMARY);
                    tile.setFillColor(LunenTheme.BG_CARD);
                }
                @Override
                public void mouseExited(MouseEvent e) {
                    tile.setBorderColor(LunenTheme.BORDER);
                    tile.setFillColor(LunenTheme.BG_PAGE);
                }
                @Override
                public void mouseClicked(MouseEvent e) {
                    hideOverlay();
                    if (onSubmitCriteria != null) {
                        onSubmitCriteria.accept(new CatalogFilterPanel.FilterCriteria().addCategoryId(cat.getId()));
                    }
                }
            };
            tile.addMouseListener(clicker);
            nameLbl.addMouseListener(clicker);
            imgBox.addMouseListener(clicker);
            grid.add(tile);
        }

        root.add(grid, BorderLayout.CENTER);
        return root;
    }

    private JPanel buildDiscoveryBrandsTab() {
        JPanel root = new JPanel(new BorderLayout(0, 10));
        root.setOpaque(false);

        JLabel heading = new JLabel("Markalar");
        heading.setFont(LunenTheme.FONT_SMALL_BOLD);
        heading.setForeground(LunenTheme.TEXT_MUTED);
        root.add(heading, BorderLayout.NORTH);

        ResponsiveWrapPanel grid = new ResponsiveWrapPanel(FlowLayout.LEFT, 10, 10);
        grid.setOpaque(false);

        Set<String> sortedBrands = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        Map<String, Integer> counts = new HashMap<>();
        for (SearchableProduct sp : cachedProducts) {
            String b = sp.product.getBrand();
            if (b != null && !b.isBlank()) {
                String clean = b.trim();
                sortedBrands.add(clean);
                counts.merge(clean.toLowerCase(TR_LOCALE), 1, Integer::sum);
            }
        }

        for (String brand : sortedBrands) {
            int cnt = counts.getOrDefault(brand.toLowerCase(TR_LOCALE), 0);
            LunenComponents.RoundedPanel tile = new LunenComponents.RoundedPanel(
                    new BorderLayout(0, 4), 12, LunenTheme.BG_CARD, LunenTheme.BORDER
            );
            tile.setPreferredSize(new Dimension(118, 76));
            tile.setBorder(BorderFactory.createEmptyBorder(10, 8, 8, 8));
            tile.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

            JLabel markLbl = new JLabel(brand.toUpperCase(Locale.ENGLISH), SwingConstants.CENTER);
            markLbl.setFont(new Font("Segoe UI", Font.BOLD, 14));
            markLbl.setForeground(LunenTheme.PRIMARY);

            JLabel subLbl = new JLabel(cnt + " ürün", SwingConstants.CENTER);
            subLbl.setFont(new Font("Segoe UI", Font.PLAIN, 11));
            subLbl.setForeground(LunenTheme.TEXT_MUTED);

            tile.add(markLbl, BorderLayout.CENTER);
            tile.add(subLbl, BorderLayout.SOUTH);

            MouseAdapter clicker = new MouseAdapter() {
                @Override
                public void mouseEntered(MouseEvent e) {
                    tile.setBorderColor(LunenTheme.PRIMARY);
                    tile.setFillColor(LunenTheme.BG_PAGE);
                }
                @Override
                public void mouseExited(MouseEvent e) {
                    tile.setBorderColor(LunenTheme.BORDER);
                    tile.setFillColor(LunenTheme.BG_CARD);
                }
                @Override
                public void mouseClicked(MouseEvent e) {
                    hideOverlay();
                    if (onSubmitCriteria != null) {
                        onSubmitCriteria.accept(new CatalogFilterPanel.FilterCriteria().addBrand(brand));
                    }
                }
            };
            tile.addMouseListener(clicker);
            markLbl.addMouseListener(clicker);
            subLbl.addMouseListener(clicker);
            grid.add(tile);
        }

        root.add(grid, BorderLayout.CENTER);
        return root;
    }

    private JPanel buildDiscoveryFeaturesTab() {
        JPanel root = new JPanel(new BorderLayout(0, 14));
        root.setOpaque(false);

        // Üst kategori/konu hapları (Tümü, özelliği olan kategoriler, Fiyat)
        ResponsiveWrapPanel topicPills = new ResponsiveWrapPanel(FlowLayout.LEFT, 8, 6);
        topicPills.setOpaque(false);

        Set<Integer> categoriesWithOptions = new LinkedHashSet<>();
        for (SearchableProduct sp : cachedProducts) {
            if (!sp.options.isEmpty()) {
                categoriesWithOptions.add(sp.product.getCategoryId());
            }
        }

        topicPills.add(createFeatureTopicPill("Tümü", null));
        for (Category cat : cachedCategories) {
            if (categoriesWithOptions.contains(cat.getId())) {
                topicPills.add(createFeatureTopicPill(cat.getName(), cat.getId()));
            }
        }
        topicPills.add(createFeatureTopicPill("Fiyat", -1));

        // Özellik Grupları Satırları
        JPanel groupsStack = new JPanel(new GridBagLayout());
        groupsStack.setOpaque(false);
        int row = 0;

        if (selectedFeatureCategoryId == null || selectedFeatureCategoryId > 0) {
            Map<String, Map<String, Integer>> optCounts = new LinkedHashMap<>();
            for (SearchableProduct sp : cachedProducts) {
                if (selectedFeatureCategoryId != null && sp.product.getCategoryId() != selectedFeatureCategoryId) {
                    continue;
                }
                for (Map.Entry<String, Set<String>> e : sp.options.entrySet()) {
                    Map<String, Integer> vc = optCounts.computeIfAbsent(e.getKey(), k -> new LinkedHashMap<>());
                    for (String val : e.getValue()) {
                        vc.merge(val, 1, Integer::sum);
                    }
                }
            }

            for (Map.Entry<String, Map<String, Integer>> group : optCounts.entrySet()) {
                String optName = group.getKey();
                ResponsiveWrapPanel pillsWrap = new ResponsiveWrapPanel(FlowLayout.LEFT, 8, 8);
                pillsWrap.setOpaque(false);
                for (Map.Entry<String, Integer> valEntry : group.getValue().entrySet()) {
                    String valName = valEntry.getKey();
                    int cnt = valEntry.getValue();
                    pillsWrap.add(createFeatureValuePill(valName, cnt, () -> {
                        CatalogFilterPanel.FilterCriteria c = new CatalogFilterPanel.FilterCriteria()
                                .addOptionValue(optName, valName);
                        if (selectedFeatureCategoryId != null && selectedFeatureCategoryId > 0) {
                            c.addCategoryId(selectedFeatureCategoryId);
                        }
                        hideOverlay();
                        if (onSubmitCriteria != null) onSubmitCriteria.accept(c);
                    }));
                }
                addFeatureGroupRow(groupsStack, optName, pillsWrap, row++);
            }
        }

        // Fiyat Aralığı satırı (Tümü veya Fiyat seçiliyken)
        if (selectedFeatureCategoryId == null || selectedFeatureCategoryId == -1) {
            ResponsiveWrapPanel pricePills = new ResponsiveWrapPanel(FlowLayout.LEFT, 8, 8);
            pricePills.setOpaque(false);
            pricePills.add(createFeatureValuePill("1.500 TL altı", countInPrice(null, 1500.0), () -> openPriceCriteria(null, 1500.0)));
            pricePills.add(createFeatureValuePill("1.500 – 5.000 TL", countInPrice(1500.0, 5000.0), () -> openPriceCriteria(1500.0, 5000.0)));
            pricePills.add(createFeatureValuePill("5.000 – 15.000 TL", countInPrice(5000.0, 15000.0), () -> openPriceCriteria(5000.0, 15000.0)));
            pricePills.add(createFeatureValuePill("15.000 TL üzeri", countInPrice(15000.0, null), () -> openPriceCriteria(15000.0, null)));
            addFeatureGroupRow(groupsStack, "Fiyat Aralığı", pricePills, row);
        }

        JPanel northAligned = new JPanel(new BorderLayout());
        northAligned.setOpaque(false);
        northAligned.add(groupsStack, BorderLayout.NORTH);

        root.add(topicPills, BorderLayout.NORTH);
        root.add(northAligned, BorderLayout.CENTER);
        return root;
    }

    private int countInPrice(Double min, Double max) {
        int c = 0;
        for (SearchableProduct sp : cachedProducts) {
            double p = sp.product.getMinPrice();
            if ((min == null || p >= min) && (max == null || p <= max)) c++;
        }
        return c;
    }

    private void openPriceCriteria(Double min, Double max) {
        hideOverlay();
        if (onSubmitCriteria != null) {
            onSubmitCriteria.accept(new CatalogFilterPanel.FilterCriteria().setPriceRange(min, max));
        }
    }

    private JButton createFeatureTopicPill(String label, Integer catId) {
        boolean selected = java.util.Objects.equals(selectedFeatureCategoryId, catId);
        JButton btn = new JButton(label);
        btn.setFont(LunenTheme.FONT_SMALL_BOLD);
        btn.setFocusPainted(false);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        btn.setBackground(selected ? LunenTheme.PRIMARY : LunenTheme.BG_CARD);
        btn.setForeground(selected ? Color.WHITE : LunenTheme.TEXT_PRIMARY);
        btn.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(selected ? LunenTheme.PRIMARY : LunenTheme.BORDER_STRONG, 1, true),
                BorderFactory.createEmptyBorder(6, 14, 6, 14)
        ));
        btn.addActionListener(e -> {
            selectedFeatureCategoryId = catId;
            rebuildDiscoveryTabsContent();
            selectDiscoveryTab(TAB_FEATURES);
        });
        return btn;
    }

    private JButton createFeatureValuePill(String label, int count, Runnable action) {
        JButton btn = new JButton("<html>" + escapeHtml(label)
                + " <span style='color:#9CA3AF;font-weight:normal;'>" + count + "</span></html>");
        btn.setFont(LunenTheme.FONT_SMALL_BOLD);
        btn.setFocusPainted(false);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        btn.setBackground(LunenTheme.BG_SUBTLE);
        btn.setForeground(LunenTheme.TEXT_PRIMARY);
        btn.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(LunenTheme.BORDER, 1, true),
                BorderFactory.createEmptyBorder(7, 13, 7, 13)
        ));
        btn.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                btn.setBackground(LunenTheme.BG_HOVER);
            }
            @Override
            public void mouseExited(MouseEvent e) {
                btn.setBackground(LunenTheme.BG_SUBTLE);
            }
        });
        btn.addActionListener(e -> action.run());
        return btn;
    }

    private void addFeatureGroupRow(JPanel stack, String groupTitle, JComponent pillsPanel, int row) {
        JPanel line = new JPanel(new BorderLayout(14, 0)) {
            @Override
            public Dimension getPreferredSize() {
                int availW = getWidth();
                Container p = getParent();
                while (availW <= 0 && p != null) {
                    availW = p.getWidth();
                    p = p.getParent();
                }
                if (availW > 150) {
                    int pillsW = Math.max(160, availW - 110 - 14 - 8);
                    if (pillsPanel.getWidth() != pillsW) {
                        pillsPanel.setSize(pillsW, Math.max(1, pillsPanel.getHeight()));
                    }
                }
                return super.getPreferredSize();
            }
        };
        line.setOpaque(false);
        line.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, LunenTheme.BORDER),
                BorderFactory.createEmptyBorder(10, 0, 10, 0)
        ));

        JLabel lbl = new JLabel(groupTitle);
        lbl.setFont(LunenTheme.FONT_SMALL_BOLD);
        lbl.setForeground(LunenTheme.TEXT_MUTED);
        lbl.setPreferredSize(new Dimension(110, 26));
        lbl.setVerticalAlignment(SwingConstants.TOP);

        line.add(lbl, BorderLayout.WEST);
        line.add(pillsPanel, BorderLayout.CENTER);

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridx = 0;
        gbc.gridy = row;
        gbc.weightx = 1.0;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        stack.add(line, gbc);
    }

    // =========================================================================
    // DURUM B: CANLI FİLTRELEME + OLASI KATEGORİLER + SAĞ HOVER ÖNİZLEME
    // =========================================================================

    private void renderLivePredictions(String rawQuery) {
        searchAllPromptLbl.setText("<html><b>“" + escapeHtml(rawQuery) + "” için ara</b> "
                + "<span style='color:#6B7280;'>Tüm ürünlerde</span></html>");

        CatalogFilterPanel.FilterCriteria parsed = parseSmartCriteria(rawQuery);
        String cleanKeyword = parsed.getKeyword();
        String[] tokens = cleanKeyword.isEmpty()
                ? new String[0]
                : cleanKeyword.toLowerCase(TR_LOCALE).split("\\s+");

        // 1. Eşleşen ürünler (alaka düzeyine göre sıralı)
        String qLower = cleanKeyword.toLowerCase(TR_LOCALE);
        List<SearchableProduct> matchedProds = new ArrayList<>();

        for (SearchableProduct sp : cachedProducts) {
            if (parsed.getMinPrice() != null && sp.product.getMinPrice() < parsed.getMinPrice()) continue;
            if (parsed.getMaxPrice() != null && sp.product.getMinPrice() > parsed.getMaxPrice()) continue;

            boolean ok = true;
            for (String t : tokens) {
                if (!sp.searchHaystackLower.contains(t)) {
                    ok = false;
                    break;
                }
            }
            if (ok) {
                matchedProds.add(sp);
            }
        }

        if (!qLower.isEmpty()) {
            matchedProds.sort((a, b) -> Integer.compare(
                    scoreProductRelevance(b, qLower, tokens),
                    scoreProductRelevance(a, qLower, tokens)
            ));
        }

        // 2. Olası Kategoriler (önce doğrudan kategori eşleşmesi, ardından en alakalı ürünlerin kategorisi — en fazla 3 kart, Koleksiyonlar yok)
        List<Category> matchedCats = new ArrayList<>();
        Set<Integer> addedCatIds = new LinkedHashSet<>();
        Map<Integer, Category> catById = new HashMap<>();
        for (Category c : cachedCategories) {
            catById.put(c.getId(), c);
            boolean directMatch = !qLower.isEmpty() && (
                    c.getName().toLowerCase(TR_LOCALE).contains(qLower)
                            || (c.getDescription() != null && c.getDescription().toLowerCase(TR_LOCALE).contains(qLower))
            );
            if (directMatch && addedCatIds.add(c.getId())) {
                matchedCats.add(c);
                if (matchedCats.size() == 3) break;
            }
        }
        if (matchedCats.size() < 3) {
            for (SearchableProduct sp : matchedProds) {
                Category c = catById.get(sp.product.getCategoryId());
                if (c != null && addedCatIds.add(c.getId())) {
                    matchedCats.add(c);
                    if (matchedCats.size() == 3) break;
                }
            }
        }

        matchedCategoriesRow.removeAll();
        if (matchedCats.isEmpty()) {
            matchedCategoriesRow.setVisible(false);
        } else {
            matchedCategoriesRow.setVisible(true);
            for (Category cat : matchedCats) {
                matchedCategoriesRow.add(createPredictedCategoryCard(cat, rawQuery));
            }
        }

        // 3. Sol Ürün Listesi + Sağ Hover Önizleme
        matchedProductsListPanel.removeAll();
        if (matchedProds.isEmpty()) {
            JLabel noneLbl = new JLabel("Aramanızla eşleşen ürün bulunamadı.");
            noneLbl.setFont(LunenTheme.FONT_BODY);
            noneLbl.setForeground(LunenTheme.TEXT_SECONDARY);
            noneLbl.setBorder(BorderFactory.createEmptyBorder(24, 8, 24, 8));
            matchedProductsListPanel.add(noneLbl);
            updateHoverPreview(null, rawQuery);
        } else {
            int limit = Math.min(8, matchedProds.size());
            for (int i = 0; i < limit; i++) {
                SearchableProduct sp = matchedProds.get(i);
                matchedProductsListPanel.add(createLiveProductRow(sp, rawQuery));
                if (i < limit - 1) {
                    matchedProductsListPanel.add(Box.createVerticalStrut(8));
                }
            }
            updateHoverPreview(matchedProds.get(0), rawQuery);
        }

        matchedCategoriesRow.revalidate();
        matchedProductsListPanel.revalidate();
        bodyModeHost.revalidate();
        bodyModeHost.repaint();
    }

    private JPanel createPredictedCategoryCard(Category cat, String queryToRecord) {
        int count = categoryProductCounts.getOrDefault(cat.getId(), 0);
        LunenComponents.RoundedPanel card = new LunenComponents.RoundedPanel(
                new BorderLayout(10, 0), 12, LunenTheme.BG_CARD, LunenTheme.BORDER
        );
        card.setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));
        card.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

        String imgPath = (cat.getImagePath() != null && getClass().getResource("/" + cat.getImagePath()) != null)
                ? cat.getImagePath()
                : categorySampleImages.get(cat.getId());
        JLabel thumb = createCompactThumb(imgPath, cat.getName(), 36);

        JPanel texts = new JPanel();
        texts.setOpaque(false);
        texts.setLayout(new BoxLayout(texts, BoxLayout.Y_AXIS));

        JLabel title = new JLabel(cat.getName());
        title.setFont(LunenTheme.FONT_BODY_BOLD);
        title.setForeground(LunenTheme.TEXT_PRIMARY);

        JLabel sub = new JLabel("Kategori · " + count + " ürün");
        sub.setFont(new Font("Segoe UI", Font.PLAIN, 11));
        sub.setForeground(LunenTheme.TEXT_MUTED);

        texts.add(title);
        texts.add(sub);

        JLabel arrow = new JLabel(LunenIcons.chevronRight(13, LunenTheme.TEXT_SECONDARY));

        card.add(thumb, BorderLayout.WEST);
        card.add(texts, BorderLayout.CENTER);
        card.add(arrow, BorderLayout.EAST);

        MouseAdapter clicker = new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                card.setBorderColor(LunenTheme.PRIMARY);
                card.setFillColor(LunenTheme.BG_PAGE);
            }
            @Override
            public void mouseExited(MouseEvent e) {
                card.setBorderColor(LunenTheme.BORDER);
                card.setFillColor(LunenTheme.BG_CARD);
            }
            @Override
            public void mouseClicked(MouseEvent e) {
                recordSearchQuery(queryToRecord);
                hideOverlay();
                if (onSubmitCriteria != null) {
                    onSubmitCriteria.accept(new CatalogFilterPanel.FilterCriteria().addCategoryId(cat.getId()));
                }
            }
        };
        card.addMouseListener(clicker);
        thumb.addMouseListener(clicker);
        title.addMouseListener(clicker);
        sub.addMouseListener(clicker);
        return card;
    }

    private JPanel createLiveProductRow(SearchableProduct sp, String queryToRecord) {
        Product p = sp.product;
        LunenComponents.RoundedPanel row = new LunenComponents.RoundedPanel(
                new BorderLayout(12, 0), 10, LunenTheme.BG_CARD, LunenTheme.BORDER
        );
        row.setBorder(BorderFactory.createEmptyBorder(8, 10, 8, 10));
        row.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        row.setAlignmentX(LEFT_ALIGNMENT);
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 76));

        JLabel thumb = createCompactThumb(p.getImagePath(), p.getBrand(), 48);

        JPanel info = new JPanel();
        info.setOpaque(false);
        info.setLayout(new BoxLayout(info, BoxLayout.Y_AXIS));

        JLabel brandLbl = new JLabel(p.getBrand() != null ? p.getBrand() : "LUNEN");
        brandLbl.setFont(new Font("Segoe UI", Font.PLAIN, 11));
        brandLbl.setForeground(LunenTheme.TEXT_MUTED);
        brandLbl.setAlignmentX(LEFT_ALIGNMENT);

        JLabel nameLbl = new JLabel(p.getName());
        nameLbl.setFont(LunenTheme.FONT_BODY_BOLD);
        nameLbl.setForeground(LunenTheme.TEXT_PRIMARY);
        nameLbl.setAlignmentX(LEFT_ALIGNMENT);

        JPanel bottomMeta = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        bottomMeta.setOpaque(false);
        bottomMeta.setAlignmentX(LEFT_ALIGNMENT);

        String priceText = LunenTheme.formatPrice(p.getMinPrice()) + (sp.hasPriceSpread ? "'den başlayan" : "");
        JLabel priceLbl = new JLabel(priceText);
        priceLbl.setFont(LunenTheme.FONT_SMALL_BOLD);
        priceLbl.setForeground(LunenTheme.ACCENT);
        bottomMeta.add(priceLbl);

        if (sp.totalStock == 0) {
            bottomMeta.add(Box.createHorizontalStrut(8));
            bottomMeta.add(createInlineStockBadge("Tükendi", LunenTheme.TEXT_MUTED, LunenTheme.BG_SUBTLE));
        } else if (sp.lowStock != null) {
            bottomMeta.add(Box.createHorizontalStrut(8));
            bottomMeta.add(createInlineStockBadge("Son " + sp.lowStock, LunenTheme.DANGER, LunenTheme.DANGER_SOFT));
        }

        info.add(brandLbl);
        info.add(nameLbl);
        info.add(Box.createVerticalStrut(2));
        info.add(bottomMeta);

        row.add(thumb, BorderLayout.WEST);
        row.add(info, BorderLayout.CENTER);

        MouseAdapter hoverAndClick = new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                row.setFillColor(LunenTheme.BG_PAGE);
                row.setBorderColor(LunenTheme.PRIMARY);
                updateHoverPreview(sp, queryToRecord);
            }
            @Override
            public void mouseExited(MouseEvent e) {
                row.setFillColor(LunenTheme.BG_CARD);
                row.setBorderColor(LunenTheme.BORDER);
            }
            @Override
            public void mouseClicked(MouseEvent e) {
                recordSearchQuery(queryToRecord);
                hideOverlay();
                if (onProductSelect != null) onProductSelect.accept(p);
            }
        };
        row.addMouseListener(hoverAndClick);
        thumb.addMouseListener(hoverAndClick);
        brandLbl.addMouseListener(hoverAndClick);
        nameLbl.addMouseListener(hoverAndClick);
        priceLbl.addMouseListener(hoverAndClick);
        return row;
    }

    private void updateHoverPreview(SearchableProduct sp, String queryToRecord) {
        if (sp != null && currentPreviewProduct != null && currentPreviewProduct.getId() == sp.product.getId()
                && hoverPreviewHost.getComponentCount() > 0) {
            return;
        }
        currentPreviewProduct = sp != null ? sp.product : null;
        hoverPreviewHost.removeAll();

        if (sp == null) {
            LunenComponents.RoundedPanel emptyBox = new LunenComponents.RoundedPanel(
                    new BorderLayout(), 14, LunenTheme.BG_PAGE, LunenTheme.BORDER
            );
            JLabel hint = new JLabel("Önizleme için ürün arayın", SwingConstants.CENTER);
            hint.setFont(LunenTheme.FONT_BODY);
            hint.setForeground(LunenTheme.TEXT_MUTED);
            emptyBox.add(hint, BorderLayout.CENTER);
            hoverPreviewHost.add(emptyBox, BorderLayout.CENTER);
        } else {
            Product p = sp.product;
            LunenComponents.RoundedPanel previewCard = new LunenComponents.RoundedPanel(
                    new BorderLayout(0, 12), 14, LunenTheme.BG_CARD, LunenTheme.BORDER
            );
            previewCard.setBorder(BorderFactory.createEmptyBorder(14, 16, 14, 16));
            previewCard.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

            LunenComponents.RoundedPanel imageStage = new LunenComponents.RoundedPanel(
                    new BorderLayout(), 12, LunenTheme.BG_SUBTLE, null
            );
            imageStage.setPreferredSize(new Dimension(240, 185));
            JLabel bigImage = new JLabel("", SwingConstants.CENTER);
            bigImage.setFont(LunenTheme.FONT_BODY_BOLD);
            bigImage.setForeground(LunenTheme.TEXT_MUTED);
            LunenComponents.setScaledImage(bigImage, p.getImagePath(), p.getName(), 260, 165);
            imageStage.add(bigImage, BorderLayout.CENTER);

            JPanel details = new JPanel();
            details.setOpaque(false);
            details.setLayout(new BoxLayout(details, BoxLayout.Y_AXIS));

            JPanel brandAndRating = new JPanel(new BorderLayout());
            brandAndRating.setOpaque(false);
            brandAndRating.setAlignmentX(LEFT_ALIGNMENT);
            JLabel brandLbl = new JLabel(p.getBrand() != null ? p.getBrand() : "LUNEN");
            brandLbl.setFont(LunenTheme.FONT_SMALL_BOLD);
            brandLbl.setForeground(LunenTheme.TEXT_MUTED);
            brandAndRating.add(brandLbl, BorderLayout.WEST);
            brandAndRating.add(
                    LunenComponents.createStarRatingLabel(p.getAverageRating(), p.getReviewCount()),
                    BorderLayout.EAST
            );

            JLabel titleLbl = new JLabel("<html><body style='width:310px'>" + escapeHtml(p.getName()) + "</body></html>");
            titleLbl.setFont(LunenTheme.FONT_H3);
            titleLbl.setForeground(LunenTheme.TEXT_PRIMARY);
            titleLbl.setAlignmentX(LEFT_ALIGNMENT);

            String priceText = LunenTheme.formatPrice(p.getMinPrice()) + (sp.hasPriceSpread ? "'den başlayan" : "");
            JLabel priceLbl = new JLabel(priceText);
            priceLbl.setFont(LunenTheme.FONT_PRICE);
            priceLbl.setForeground(LunenTheme.ACCENT);
            priceLbl.setAlignmentX(LEFT_ALIGNMENT);

            JPanel ctaRow = new JPanel(new BorderLayout());
            ctaRow.setOpaque(false);
            ctaRow.setAlignmentX(LEFT_ALIGNMENT);

            JLabel stockInfo = sp.totalStock == 0
                    ? createInlineStockBadge("Tükendi", LunenTheme.TEXT_MUTED, LunenTheme.BG_SUBTLE)
                    : (sp.lowStock != null
                    ? createInlineStockBadge("Son " + sp.lowStock + " adet", LunenTheme.DANGER, LunenTheme.DANGER_SOFT)
                    : createInlineStockBadge("Stokta", LunenTheme.SUCCESS, LunenTheme.SUCCESS_SOFT));

            JLabel goDetailHint = new JLabel("Ürüne Git", LunenIcons.chevronRight(12, LunenTheme.PRIMARY), SwingConstants.RIGHT);
            goDetailHint.setHorizontalTextPosition(SwingConstants.LEFT);
            goDetailHint.setIconTextGap(4);
            goDetailHint.setFont(LunenTheme.FONT_SMALL_BOLD);
            goDetailHint.setForeground(LunenTheme.PRIMARY);

            ctaRow.add(stockInfo, BorderLayout.WEST);
            ctaRow.add(goDetailHint, BorderLayout.EAST);

            details.add(brandAndRating);
            details.add(Box.createVerticalStrut(4));
            details.add(titleLbl);
            details.add(Box.createVerticalStrut(6));
            details.add(priceLbl);
            details.add(Box.createVerticalStrut(8));
            details.add(ctaRow);

            previewCard.add(imageStage, BorderLayout.CENTER);
            previewCard.add(details, BorderLayout.SOUTH);

            MouseAdapter clickPreview = new MouseAdapter() {
                @Override
                public void mouseEntered(MouseEvent e) {
                    previewCard.setBorderColor(LunenTheme.PRIMARY);
                }
                @Override
                public void mouseExited(MouseEvent e) {
                    previewCard.setBorderColor(LunenTheme.BORDER);
                }
                @Override
                public void mouseClicked(MouseEvent e) {
                    recordSearchQuery(queryToRecord);
                    hideOverlay();
                    if (onProductSelect != null) onProductSelect.accept(p);
                }
            };
            previewCard.addMouseListener(clickPreview);
            imageStage.addMouseListener(clickPreview);
            bigImage.addMouseListener(clickPreview);
            titleLbl.addMouseListener(clickPreview);
            priceLbl.addMouseListener(clickPreview);

            hoverPreviewHost.add(previewCard, BorderLayout.CENTER);
        }

        hoverPreviewHost.revalidate();
        hoverPreviewHost.repaint();
    }

    private static int scoreProductRelevance(SearchableProduct sp, String qLower, String[] tokens) {
        int score = 0;
        String nameLower = sp.product.getName() != null ? sp.product.getName().toLowerCase(TR_LOCALE) : "";
        String brandLower = sp.product.getBrand() != null ? sp.product.getBrand().toLowerCase(TR_LOCALE) : "";
        String catLower = sp.product.getCategoryName() != null ? sp.product.getCategoryName().toLowerCase(TR_LOCALE) : "";

        if (nameLower.equals(qLower)) {
            score += 1000;
        } else if (nameLower.startsWith(qLower)) {
            score += 700;
        } else if (nameLower.contains(qLower)) {
            score += 450;
        }

        if (brandLower.equals(qLower)) {
            score += 350;
        } else if (brandLower.startsWith(qLower)) {
            score += 220;
        }

        if (catLower.equals(qLower)) {
            score += 300;
        } else if (catLower.startsWith(qLower)) {
            score += 180;
        }

        for (String t : tokens) {
            if (nameLower.startsWith(t) || nameLower.contains(" " + t)) {
                score += 120;
            } else if (nameLower.contains(t)) {
                score += 50;
            }
            if (brandLower.startsWith(t)) {
                score += 60;
            }
            if (catLower.startsWith(t)) {
                score += 55;
            }
        }

        if (sp.totalStock > 0) {
            score += 15;
        }
        return score;
    }

    private static JLabel createCompactThumb(String resourcePath, String fallbackSource, int size) {
        String code = monogram(fallbackSource);
        JLabel box = LunenComponents.createProductImageBox(resourcePath, code, size, size);
        box.setPreferredSize(new Dimension(size, size));
        if (box.getIcon() == null) {
            box.setText(code);
        }
        return box;
    }

    private static String monogram(String text) {
        if (text == null || text.isBlank()) return "LN";
        String clean = text.trim().toUpperCase(TR_LOCALE);
        return clean.length() <= 2 ? clean : clean.substring(0, 2);
    }

    private static JLabel createInlineStockBadge(String text, Color fg, Color bg) {
        JLabel badge = new JLabel(text);
        badge.setFont(new Font("Segoe UI", Font.BOLD, 10));
        badge.setForeground(fg);
        badge.setBackground(bg);
        badge.setOpaque(true);
        badge.setBorder(BorderFactory.createEmptyBorder(2, 7, 2, 7));
        return badge;
    }

    private static JButton createCircleCloseButton() {
        JButton btn = new JButton(LunenIcons.close(13, LunenTheme.TEXT_PRIMARY)) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(getModel().isRollover() ? LunenTheme.BG_HOVER : LunenTheme.BG_SUBTLE);
                g2.fillOval(0, 0, getWidth(), getHeight());
                g2.dispose();
                super.paintComponent(g);
            }
        };
        btn.setPreferredSize(new Dimension(32, 32));
        btn.setContentAreaFilled(false);
        btn.setBorderPainted(false);
        btn.setFocusPainted(false);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return btn;
    }

    private static String escapeHtml(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    private static class ViewportWidthPanel extends JPanel implements Scrollable {
        ViewportWidthPanel(LayoutManager layout) {
            super(layout);
            setOpaque(false);
        }

        @Override
        public Dimension getPreferredScrollableViewportSize() {
            return getPreferredSize();
        }

        @Override
        public int getScrollableUnitIncrement(Rectangle visibleRect, int orientation, int direction) {
            return 18;
        }

        @Override
        public int getScrollableBlockIncrement(Rectangle visibleRect, int orientation, int direction) {
            return 90;
        }

        @Override
        public boolean getScrollableTracksViewportWidth() {
            return true;
        }

        @Override
        public boolean getScrollableTracksViewportHeight() {
            return false;
        }
    }

    public void setOnProductSelect(Consumer<Product> onProductSelect) {
        this.onProductSelect = onProductSelect;
    }

    public void setOnSubmitCriteria(Consumer<CatalogFilterPanel.FilterCriteria> onSubmitCriteria) {
        this.onSubmitCriteria = onSubmitCriteria;
    }
}
