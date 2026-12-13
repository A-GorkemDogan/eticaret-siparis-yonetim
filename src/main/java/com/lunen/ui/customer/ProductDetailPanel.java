package com.lunen.ui.customer;

import com.lunen.dao.CartDAO;
import com.lunen.dao.FavoriteDAO;
import com.lunen.dao.ReviewDAO;
import com.lunen.model.Product;
import com.lunen.model.ProductDescriptionBlock;
import com.lunen.model.ProductImage;
import com.lunen.model.ProductOption;
import com.lunen.model.ProductOptionValue;
import com.lunen.model.ProductReview;
import com.lunen.model.ProductSpec;
import com.lunen.model.ProductVariant;
import com.lunen.model.User;
import com.lunen.security.Permission;
import com.lunen.security.SessionManager;
import com.lunen.ui.theme.LunenComponents;
import com.lunen.ui.theme.LunenFooter;
import com.lunen.ui.theme.LunenIcons;
import com.lunen.ui.theme.LunenImageScaler;
import com.lunen.ui.theme.LunenSplitCapsule;
import com.lunen.ui.theme.LunenTheme;
import com.lunen.ui.theme.ResponsiveSplitPanel;
import com.lunen.ui.theme.ResponsiveWrapPanel;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollBar;
import javax.swing.JScrollPane;
import javax.swing.JSeparator;
import javax.swing.JTextArea;
import javax.swing.JViewport;
import javax.swing.Scrollable;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

/**
 * Geniş ekranlı responsive LUNEN Ürün Detay sayfası:
 * - Kesişim kırpma (g2.clip) ile üst başlığa taşma yapmayan görsel tuvaller
 * - Varyant başına çoklu görsel (M:N) destekli çift yönlü galeri <-> seçenek senkronizasyonu
 * - Kademeli seçenek filtreleme ve tükenen varyantların fotoğraf/fiyat incelenebilmesi
 * - Oran korumalı tam banner / ikili kart içerik blokları ve iki sütunlu Ürün Özellikleri tablosu
 */
public class ProductDetailPanel extends JPanel {

    private final CartDAO cartDAO;
    private final FavoriteDAO favoriteDAO;
    private final ReviewDAO reviewDAO;

    private final LunenComponents.ResponsivePageContainer page;
    private final JScrollPane pageScroll;

    // Sol sütun (Dikey küçük önizleme şeridi + Büyük ana görsel)
    private final VerticalThumbsPanel thumbsColumn;
    private final JScrollPane thumbScroll;
    private final MainGalleryCanvas mainImageCanvas;
    private final JButton prevImageBtn;
    private final JButton nextImageBtn;
    private final List<LunenComponents.RoundedPanel> thumbnailCards = new ArrayList<>();
    private final List<String> galleryPaths = new ArrayList<>();
    private final Map<String, Set<Integer>> variantIdsByImagePath = new LinkedHashMap<>();
    private final Map<Integer, List<String>> imagePathsByVariantId = new HashMap<>();
    private int activeGalleryIndex = 0;

    // Sağ sütun
    private final JButton backBtn;
    private final JLabel brandLabel;
    private final JTextArea productNameArea;
    private final JLabel priceHighlightLabel;
    private final JLabel stockBadgePill;
    private final JLabel starBadgeLabel;
    private final JButton favoriteBtn;
    private final JLabel selectedVariantLabel;
    private final JPanel optionsHostPanel;
    private final JLabel stockStatusLabel;
    private final LunenSplitCapsule addToCartCapsule;
    private final JLabel feedbackLabel;

    // Alt bölümler
    private final JPanel descriptionSectionHost;
    private final JPanel specsSectionHost;
    private final JLabel reviewsHeadingLabel;
    private final JPanel reviewFormHost;
    private final JPanel reviewsListHost;
    private final LunenFooter footer;

    // Aktif ürün durumu
    private Product currentProduct;
    private List<ProductOption> currentOptions = new ArrayList<>();
    private List<ProductVariant> currentVariants = new ArrayList<>();
    private List<ProductImage> currentProductImages = new ArrayList<>();
    private List<ProductDescriptionBlock> currentDescriptionBlocks = new ArrayList<>();
    private List<ProductSpec> currentSpecs = new ArrayList<>();

    private final Map<String, String> selectedValues = new LinkedHashMap<>();
    private ProductVariant activeVariant;
    private boolean isFavorited = false;
    private int selectedReviewStars = 5;

    private Runnable onBack;
    private IntConsumer onCartCountChanged;
    private Runnable onFavoriteChanged;
    private Consumer<String> onAuthRequired;

    public ProductDetailPanel(CartDAO cartDAO, FavoriteDAO favoriteDAO, ReviewDAO reviewDAO) {
        super(new BorderLayout());
        this.cartDAO = cartDAO;
        this.favoriteDAO = favoriteDAO;
        this.reviewDAO = reviewDAO;
        setBackground(LunenTheme.BG_PAGE);

        page = new LunenComponents.ResponsivePageContainer(1480);

        // 1. Üst Geri Tuşu
        this.backBtn = LunenComponents.createBackButton("Geri");
        backBtn.addActionListener(e -> {
            if (onBack != null) onBack.run();
        });
        JPanel backWrap = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        backWrap.setOpaque(false);
        backWrap.add(backBtn);
        page.addSection(backWrap, 14);

        // 2. Sol Galeri Sütunu
        JPanel leftGalleryCol = new JPanel(new BorderLayout(14, 0));
        leftGalleryCol.setOpaque(false);

        thumbsColumn = new VerticalThumbsPanel();
        thumbScroll = new JScrollPane(thumbsColumn);
        thumbScroll.setBorder(BorderFactory.createEmptyBorder());
        thumbScroll.setOpaque(false);
        thumbScroll.getViewport().setOpaque(false);
        thumbScroll.getViewport().setScrollMode(JViewport.SIMPLE_SCROLL_MODE);
        thumbScroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        thumbScroll.setVerticalScrollBarPolicy(JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED);
        thumbScroll.getVerticalScrollBar().setPreferredSize(new Dimension(5, 0));
        thumbScroll.getVerticalScrollBar().setUnitIncrement(28);
        thumbScroll.setWheelScrollingEnabled(false);
        thumbScroll.setPreferredSize(new Dimension(92, 520));
        thumbScroll.setMinimumSize(new Dimension(88, 380));

        JPanel mainImageCard = LunenComponents.createCardPanel(new BorderLayout(), 12);
        mainImageCard.setPreferredSize(new Dimension(580, 520));
        mainImageCard.setMinimumSize(new Dimension(320, 400));

        mainImageCanvas = new MainGalleryCanvas();
        mainImageCanvas.setLayout(new BorderLayout());
        mainImageCanvas.setBorder(BorderFactory.createEmptyBorder(0, 12, 0, 12));

        prevImageBtn = createGalleryArrowButton("<");
        prevImageBtn.addActionListener(e -> stepGallery(-1));
        nextImageBtn = createGalleryArrowButton(">");
        nextImageBtn.addActionListener(e -> stepGallery(1));

        JPanel leftArrowWrap = new JPanel(new GridBagLayout());
        leftArrowWrap.setOpaque(false);
        leftArrowWrap.add(prevImageBtn);

        JPanel rightArrowWrap = new JPanel(new GridBagLayout());
        rightArrowWrap.setOpaque(false);
        rightArrowWrap.add(nextImageBtn);

        mainImageCanvas.add(leftArrowWrap, BorderLayout.WEST);
        mainImageCanvas.add(rightArrowWrap, BorderLayout.EAST);
        mainImageCard.add(mainImageCanvas, BorderLayout.CENTER);

        leftGalleryCol.add(thumbScroll, BorderLayout.WEST);
        leftGalleryCol.add(mainImageCard, BorderLayout.CENTER);

        // 3. Sağ Bilgi Sütunu
        JPanel rightInfoCard = LunenComponents.createCardPanel(new GridBagLayout(), 28);
        int r = 0;

        JPanel brandAndFavRow = new JPanel(new BorderLayout(10, 0));
        brandAndFavRow.setOpaque(false);

        brandLabel = new JLabel("LUNEN");
        brandLabel.setFont(new Font("Segoe UI", Font.BOLD, 12));
        brandLabel.setForeground(LunenTheme.TEXT_MUTED);

        JPanel topRightMeta = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        topRightMeta.setOpaque(false);

        starBadgeLabel = LunenComponents.createStarRatingLabel(0, 0);

        favoriteBtn = new JButton(LunenIcons.heart(20, LunenTheme.TEXT_SECONDARY, false));
        favoriteBtn.setToolTipText("Favorilere Ekle / Çıkar");
        favoriteBtn.setContentAreaFilled(false);
        favoriteBtn.setBorderPainted(false);
        favoriteBtn.setFocusPainted(false);
        favoriteBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        favoriteBtn.addActionListener(e -> handleFavoriteToggle());

        topRightMeta.add(starBadgeLabel);
        topRightMeta.add(favoriteBtn);

        brandAndFavRow.add(brandLabel, BorderLayout.WEST);
        brandAndFavRow.add(topRightMeta, BorderLayout.EAST);
        addRow(rightInfoCard, brandAndFavRow, r++, 0, 6);

        productNameArea = createWrappedReadOnlyText("Ürün Adı", new Font("Segoe UI", Font.BOLD, 28), LunenTheme.TEXT_PRIMARY);
        addRow(rightInfoCard, productNameArea, r++, 0, 10);

        JPanel priceMetaRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 12, 0));
        priceMetaRow.setOpaque(false);

        priceHighlightLabel = new JLabel("0,00 TL");
        priceHighlightLabel.setFont(new Font("Segoe UI", Font.BOLD, 24));
        priceHighlightLabel.setForeground(LunenTheme.TEXT_PRIMARY);

        stockBadgePill = new JLabel("Stokta");
        stockBadgePill.setFont(LunenTheme.FONT_SMALL_BOLD);
        stockBadgePill.setOpaque(true);
        stockBadgePill.setBorder(BorderFactory.createEmptyBorder(4, 10, 4, 10));

        priceMetaRow.add(priceHighlightLabel);
        priceMetaRow.add(stockBadgePill);
        addRow(rightInfoCard, priceMetaRow, r++, 0, 6);

        selectedVariantLabel = new JLabel("Standart");
        selectedVariantLabel.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        selectedVariantLabel.setForeground(LunenTheme.TEXT_SECONDARY);
        addRow(rightInfoCard, selectedVariantLabel, r++, 0, 18);

        JSeparator infoSep = new JSeparator();
        infoSep.setForeground(LunenTheme.BORDER);
        addRow(rightInfoCard, infoSep, r++, 0, 18);

        optionsHostPanel = new JPanel(new GridBagLayout());
        optionsHostPanel.setOpaque(false);
        addRow(rightInfoCard, optionsHostPanel, r++, 0, 14);

        stockStatusLabel = new JLabel(" ");
        stockStatusLabel.setFont(new Font("Segoe UI", Font.BOLD, 13));
        stockStatusLabel.setPreferredSize(new Dimension(10, 24));
        addRow(rightInfoCard, stockStatusLabel, r++, 4, 12);

        addToCartCapsule = new LunenSplitCapsule("0,00 TL", "Sepete Ekle", 0.38, 380, 640, 54, 16);
        addToCartCapsule.setOnClick(this::handleAddToCart);
        addRow(rightInfoCard, addToCartCapsule, r++, 0, 10);

        feedbackLabel = new JLabel(" ");
        feedbackLabel.setFont(LunenTheme.FONT_SMALL_BOLD);
        feedbackLabel.setPreferredSize(new Dimension(10, 22));
        addRow(rightInfoCard, feedbackLabel, r++, 0, 0);

        ResponsiveSplitPanel topSplit = new ResponsiveSplitPanel(leftGalleryCol, rightInfoCard, 0.56, 0.44, 900, 28);
        page.addSection(topSplit, 34);

        // 4. Dinamik Açıklama / İçerik Blokları
        descriptionSectionHost = new JPanel(new GridBagLayout());
        descriptionSectionHost.setOpaque(false);
        page.addSection(descriptionSectionHost, 34);

        // 5. Ürün Özellikleri
        specsSectionHost = new JPanel(new BorderLayout());
        specsSectionHost.setOpaque(false);
        page.addSection(specsSectionHost, 34);

        // 6. Değerlendirmeler ve Yorumlar
        reviewsHeadingLabel = new JLabel("Değerlendirmeler ve Yorumlar");
        reviewsHeadingLabel.setFont(LunenTheme.FONT_H2);
        reviewsHeadingLabel.setForeground(LunenTheme.TEXT_PRIMARY);
        page.addSection(reviewsHeadingLabel, 12);

        reviewFormHost = new JPanel(new BorderLayout());
        reviewFormHost.setOpaque(false);
        page.addSection(reviewFormHost, 14);

        reviewsListHost = new JPanel(new GridBagLayout());
        reviewsListHost.setOpaque(false);
        page.addSection(reviewsListHost, 24);

        footer = new LunenFooter();
        page.setFooter(footer);

        pageScroll = LunenComponents.createCleanScrollPane(page);
        add(pageScroll, BorderLayout.CENTER);

        // Sol önizleme şeridinde tekerlek: şerit kayabiliyorsa şeridi, sınırına ulaştıysa ana sayfayı kaydırır
        thumbScroll.addMouseWheelListener(e -> {
            JScrollBar bar = thumbScroll.getVerticalScrollBar();
            int max = Math.max(0, bar.getMaximum() - bar.getVisibleAmount());
            int rot = e.getWheelRotation();
            boolean canScrollThumb = max > 0
                    && ((rot < 0 && bar.getValue() > 0) || (rot > 0 && bar.getValue() < max));
            if (canScrollThumb) {
                int next = Math.max(0, Math.min(max, bar.getValue() + rot * 42));
                bar.setValue(next);
                e.consume();
            } else {
                MouseEvent converted = SwingUtilities.convertMouseEvent(thumbScroll, e, pageScroll);
                pageScroll.dispatchEvent(converted);
            }
        });
    }

    public void loadProduct(Product product, List<ProductOption> options, List<ProductVariant> variants) {
        loadProduct(product, options, variants, Collections.emptyList(), Collections.emptyList(), Collections.emptyList());
    }

    public void loadProduct(Product product,
                            List<ProductOption> options,
                            List<ProductVariant> variants,
                            List<ProductImage> productImages,
                            List<ProductDescriptionBlock> descriptionBlocks,
                            List<ProductSpec> specs) {
        this.currentProduct = product;
        this.currentOptions = options != null ? new ArrayList<>(options) : new ArrayList<>();
        this.currentVariants = variants != null ? new ArrayList<>(variants) : new ArrayList<>();
        this.currentProductImages = productImages != null ? new ArrayList<>(productImages) : new ArrayList<>();
        this.currentDescriptionBlocks = descriptionBlocks != null ? new ArrayList<>(descriptionBlocks) : new ArrayList<>();
        this.currentSpecs = specs != null ? new ArrayList<>(specs) : new ArrayList<>();
        this.selectedValues.clear();
        this.feedbackLabel.setText(" ");

        brandLabel.setText(product.getBrand() != null ? product.getBrand().toUpperCase(Locale.of("tr", "TR")) : "LUNEN");
        productNameArea.setText(product.getName() != null ? product.getName() : "");

        ProductVariant initial = currentVariants.stream()
                .filter(v -> v.isActive() && !v.isOutOfStock())
                .findFirst()
                .orElse(currentVariants.isEmpty() ? null : currentVariants.get(0));

        if (initial != null && initial.getOptions() != null) {
            selectedValues.putAll(initial.getOptions());
        }
        for (ProductOption opt : currentOptions) {
            if (!selectedValues.containsKey(opt.getOptionName()) && !opt.getValues().isEmpty()) {
                selectedValues.put(opt.getOptionName(), opt.getValues().get(0).getValueName());
            }
        }

        buildGalleryModelAndThumbnails();
        syncFavoriteState();
        refreshOptionsAndActiveVariant(true);
        rebuildDescriptionSection();
        rebuildSpecsSection();
        refreshReviewsSection();

        page.revalidate();
        page.repaint();
        SwingUtilities.invokeLater(() -> pageScroll.getVerticalScrollBar().setValue(0));
    }

    // =========================================================================
    // ÇOKLU GÖRSEL (M:N) GALERİ <-> VARYANT SENKRONİZASYONU
    // =========================================================================

    private String findOptionIgnoreCase(Map<String, String> map, String key) {
        if (map == null || key == null) return null;
        for (Map.Entry<String, String> e : map.entrySet()) {
            if (e.getKey() != null && e.getKey().equalsIgnoreCase(key)) {
                return e.getValue();
            }
        }
        return null;
    }

    private void linkVariantAndImage(int variantId, String path) {
        if (variantId <= 0 || path == null || path.isBlank()) return;
        variantIdsByImagePath.computeIfAbsent(path, k -> new LinkedHashSet<>()).add(variantId);
        List<String> list = imagePathsByVariantId.computeIfAbsent(variantId, k -> new ArrayList<>());
        if (!list.contains(path)) {
            list.add(path);
        }
    }

    private void buildGalleryModelAndThumbnails() {
        galleryPaths.clear();
        variantIdsByImagePath.clear();
        imagePathsByVariantId.clear();
        thumbsColumn.removeAll();
        thumbnailCards.clear();

        Map<Integer, ProductVariant> activeVariantById = new HashMap<>();
        for (ProductVariant v : currentVariants) {
            if (v.isActive()) {
                activeVariantById.put(v.getId(), v);
            }
        }

        Map<Integer, String> optValIdToValName = new HashMap<>();
        Map<Integer, String> optValIdToOptName = new HashMap<>();
        for (ProductOption opt : currentOptions) {
            for (ProductOptionValue val : opt.getValues()) {
                optValIdToValName.put(val.getId(), val.getValueName());
                optValIdToOptName.put(val.getId(), opt.getOptionName());
            }
        }

        Set<String> orderedUniquePaths = new LinkedHashSet<>();

        // 1. product_images kayıtları
        for (ProductImage pi : currentProductImages) {
            if (pi == null || pi.getImagePath() == null || pi.getImagePath().isBlank()) continue;
            String path = pi.getImagePath().trim();
            orderedUniquePaths.add(path);

            if (pi.getVariantId() != null && activeVariantById.containsKey(pi.getVariantId())) {
                linkVariantAndImage(pi.getVariantId(), path);
            } else {
                String optName = pi.getOptionName();
                String valName = pi.getOptionValueName();
                if ((valName == null || valName.isBlank()) && pi.getOptionValueId() != null) {
                    valName = optValIdToValName.get(pi.getOptionValueId());
                    optName = optValIdToOptName.get(pi.getOptionValueId());
                }
                if (valName != null && !valName.isBlank()) {
                    for (ProductVariant v : currentVariants) {
                        if (!v.isActive() || v.getOptions() == null) continue;
                        if (optName != null && !optName.isBlank()) {
                            String actual = findOptionIgnoreCase(v.getOptions(), optName);
                            if (actual != null && actual.equalsIgnoreCase(valName)) {
                                linkVariantAndImage(v.getId(), path);
                            }
                        } else {
                            for (String vv : v.getOptions().values()) {
                                if (vv != null && vv.equalsIgnoreCase(valName)) {
                                    linkVariantAndImage(v.getId(), path);
                                    break;
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2. Varyantların kapak görsellerini (eksikse veya eşleşmemişse) mutlaka bağla
        for (ProductVariant v : currentVariants) {
            if (!v.isActive() || v.getImagePath() == null || v.getImagePath().isBlank()) continue;
            String path = v.getImagePath().trim();
            orderedUniquePaths.add(path);
            List<String> assigned = imagePathsByVariantId.get(v.getId());
            if (assigned == null || assigned.isEmpty()) {
                linkVariantAndImage(v.getId(), path);
            }
        }

        // 3. Ürün kapak görseli (hiçbiri yoksa)
        if (orderedUniquePaths.isEmpty() && currentProduct.getImagePath() != null && !currentProduct.getImagePath().isBlank()) {
            orderedUniquePaths.add(currentProduct.getImagePath().trim());
        }
        if (orderedUniquePaths.isEmpty()) {
            orderedUniquePaths.add("");
        }

        galleryPaths.addAll(orderedUniquePaths);

        boolean multi = galleryPaths.size() > 1;
        prevImageBtn.setVisible(multi);
        nextImageBtn.setVisible(multi);
        thumbScroll.setVisible(multi);

        for (int i = 0; i < galleryPaths.size(); i++) {
            final int cardIndex = i;
            String path = galleryPaths.get(i);

            if (i > 0) {
                thumbsColumn.add(Box.createVerticalStrut(8));
            }

            LunenComponents.RoundedPanel thumbCard = new LunenComponents.RoundedPanel(
                    new BorderLayout(), 10, Color.WHITE, LunenTheme.BORDER
            );
            thumbCard.setBorder(BorderFactory.createEmptyBorder(4, 4, 4, 4));
            thumbCard.setPreferredSize(new Dimension(76, 76));
            thumbCard.setMinimumSize(new Dimension(76, 76));
            thumbCard.setMaximumSize(new Dimension(76, 76));
            thumbCard.setAlignmentX(CENTER_ALIGNMENT);
            thumbCard.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

            String tooltip = resolveGalleryTooltip(path, activeVariantById);
            if (tooltip != null && !tooltip.isBlank()) {
                thumbCard.setToolTipText(tooltip);
            }

            BufferedImage thumbImg = LunenComponents.loadImage(path);
            ThumbnailCanvas thumbCanvas = new ThumbnailCanvas(thumbImg, String.valueOf(cardIndex + 1));
            thumbCard.add(thumbCanvas, BorderLayout.CENTER);

            MouseAdapter clicker = new MouseAdapter() {
                @Override
                public void mouseClicked(MouseEvent e) {
                    handleGalleryThumbnailClicked(cardIndex);
                }
            };
            thumbCard.addMouseListener(clicker);
            thumbCanvas.addMouseListener(clicker);

            thumbnailCards.add(thumbCard);
            thumbsColumn.add(thumbCard);
        }

        activeGalleryIndex = 0;
        thumbsColumn.revalidate();
        thumbsColumn.repaint();
    }

    private String resolveGalleryTooltip(String path, Map<Integer, ProductVariant> activeVariantById) {
        Set<Integer> linkedIds = variantIdsByImagePath.get(path);
        if (linkedIds == null || linkedIds.isEmpty()) return null;
        List<String> names = new ArrayList<>();
        for (Integer vid : linkedIds) {
            ProductVariant v = activeVariantById.get(vid);
            if (v != null && v.getDisplayName() != null && !v.getDisplayName().isBlank()) {
                names.add(v.getDisplayName());
                if (names.size() == 2) break;
            }
        }
        return names.isEmpty() ? null : String.join(" / ", names);
    }

    private void stepGallery(int delta) {
        if (galleryPaths.size() <= 1) return;
        int nextIdx = (activeGalleryIndex + delta + galleryPaths.size()) % galleryPaths.size();
        handleGalleryThumbnailClicked(nextIdx);
    }

    private void handleGalleryThumbnailClicked(int index) {
        if (index < 0 || index >= galleryPaths.size()) return;
        String clickedPath = galleryPaths.get(index);
        showGalleryIndex(index);

        Set<Integer> linkedIds = variantIdsByImagePath.getOrDefault(clickedPath, Collections.emptySet());
        if (linkedIds.isEmpty()) {
            return;
        }

        if (activeVariant != null && linkedIds.contains(activeVariant.getId())) {
            return;
        }

        ProductVariant best = null;
        int bestScore = -1;
        for (ProductVariant cand : currentVariants) {
            if (!cand.isActive() || !linkedIds.contains(cand.getId())) continue;
            int score = cand.isOutOfStock() ? 0 : 100;
            if (cand.getOptions() != null) {
                for (Map.Entry<String, String> sel : selectedValues.entrySet()) {
                    String actual = findOptionIgnoreCase(cand.getOptions(), sel.getKey());
                    if (actual != null && actual.equalsIgnoreCase(sel.getValue())) {
                        score += 10;
                    }
                }
            }
            if (score > bestScore) {
                bestScore = score;
                best = cand;
            }
        }

        if (best != null && best.getOptions() != null && !best.getOptions().isEmpty()) {
            selectedValues.clear();
            selectedValues.putAll(best.getOptions());
            feedbackLabel.setText(" ");
            refreshOptionsAndActiveVariant(false);
        }
    }

    private void showGalleryIndex(int index) {
        if (galleryPaths.isEmpty()) return;
        int safeIdx = Math.max(0, Math.min(index, galleryPaths.size() - 1));
        this.activeGalleryIndex = safeIdx;

        String path = galleryPaths.get(safeIdx);
        BufferedImage img = LunenComponents.loadImage(path);
        String fallback = currentProduct != null ? currentProduct.getName() : "LUNEN";
        mainImageCanvas.setImage(img, fallback);

        for (int i = 0; i < thumbnailCards.size(); i++) {
            LunenComponents.RoundedPanel card = thumbnailCards.get(i);
            card.setBorderColor(i == safeIdx ? LunenTheme.PRIMARY : LunenTheme.BORDER);
            if (i == safeIdx) {
                SwingUtilities.invokeLater(() -> {
                    Rectangle bounds = card.getBounds();
                    if (bounds.height > 0) {
                        thumbsColumn.scrollRectToVisible(bounds);
                    }
                });
            }
        }
    }

    private String getCurrentDisplayedImagePath() {
        if (activeGalleryIndex >= 0 && activeGalleryIndex < galleryPaths.size()) {
            return galleryPaths.get(activeGalleryIndex);
        }
        return null;
    }

    private int findFirstGalleryIndexForVariant(ProductVariant variant) {
        if (variant == null) return 0;
        List<String> assigned = imagePathsByVariantId.get(variant.getId());
        if (assigned != null && !assigned.isEmpty()) {
            int idx = galleryPaths.indexOf(assigned.get(0));
            if (idx >= 0) return idx;
        }
        if (variant.getImagePath() != null && !variant.getImagePath().isBlank()) {
            int idx = galleryPaths.indexOf(variant.getImagePath().trim());
            if (idx >= 0) return idx;
        }
        return 0;
    }

    // =========================================================================
    // KADEMELİ SEÇENEK FİLTRELEME VE TÜKENEN VARYANT İNCELEME
    // =========================================================================

    private void refreshOptionsAndActiveVariant(boolean syncGallery) {
        optionsHostPanel.removeAll();
        activeVariant = findMatchingVariant();

        int optRow = 0;
        for (int groupIdx = 0; groupIdx < currentOptions.size(); groupIdx++) {
            ProductOption option = currentOptions.get(groupIdx);
            String optName = option.getOptionName();
            String currentSelected = selectedValues.get(optName);

            JPanel optHeader = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
            optHeader.setOpaque(false);

            JLabel optNameLbl = new JLabel(optName + ":");
            optNameLbl.setFont(new Font("Segoe UI", Font.PLAIN, 13));
            optNameLbl.setForeground(LunenTheme.TEXT_SECONDARY);

            JLabel optValLbl = new JLabel(currentSelected != null ? currentSelected : "");
            optValLbl.setFont(new Font("Segoe UI", Font.BOLD, 13));
            optValLbl.setForeground(LunenTheme.TEXT_PRIMARY);

            optHeader.add(optNameLbl);
            optHeader.add(optValLbl);
            addRow(optionsHostPanel, optHeader, optRow++, 0, 8);

            List<ProductOptionValue> visibleValues = getValidValuesForGroup(groupIdx, option);

            ResponsiveWrapPanel pillsWrap = new ResponsiveWrapPanel(FlowLayout.LEFT, 10, 8);
            for (ProductOptionValue val : visibleValues) {
                String valName = val.getValueName();
                boolean inStock = isOptionValueInStock(groupIdx, optName, valName);
                boolean isSelected = valName.equalsIgnoreCase(currentSelected);

                DetailOptionPillButton pill = new DetailOptionPillButton(valName, isSelected, !inStock);
                final int capturedGroupIdx = groupIdx;
                pill.addActionListener(e -> handleOptionSelect(capturedGroupIdx, optName, valName));
                pillsWrap.add(pill);
            }
            addRow(optionsHostPanel, pillsWrap, optRow++, 0, 14);
        }

        optionsHostPanel.revalidate();
        optionsHostPanel.repaint();
        updateActiveVariantDisplay(syncGallery);
    }

    private List<ProductOptionValue> getValidValuesForGroup(int groupIdx, ProductOption option) {
        if (currentVariants.isEmpty()) {
            return option.getValues();
        }
        String optName = option.getOptionName();
        List<ProductOptionValue> filtered = new ArrayList<>();
        for (ProductOptionValue val : option.getValues()) {
            if (existsAnyActiveVariantWith(groupIdx, optName, val.getValueName())) {
                filtered.add(val);
            }
        }
        return filtered.isEmpty() ? option.getValues() : filtered;
    }

    private boolean existsAnyActiveVariantWith(int groupIdx, String optionName, String valueName) {
        for (ProductVariant v : currentVariants) {
            if (!v.isActive() || v.getOptions() == null) continue;
            String actual = findOptionIgnoreCase(v.getOptions(), optionName);
            if (actual == null || !actual.equalsIgnoreCase(valueName)) continue;

            if (matchesPriorSelections(v.getOptions(), groupIdx)) {
                return true;
            }
        }
        return false;
    }

    private boolean isOptionValueInStock(int groupIdx, String optionName, String valueName) {
        for (ProductVariant v : currentVariants) {
            if (!v.isActive() || v.isOutOfStock() || v.getOptions() == null) continue;
            String actual = findOptionIgnoreCase(v.getOptions(), optionName);
            if (actual == null || !actual.equalsIgnoreCase(valueName)) continue;

            if (matchesPriorSelections(v.getOptions(), groupIdx)) {
                return true;
            }
        }
        return false;
    }

    private boolean matchesPriorSelections(Map<String, String> variantOpts, int upToExclusive) {
        for (int i = 0; i < upToExclusive; i++) {
            String priorName = currentOptions.get(i).getOptionName();
            String priorSel = selectedValues.get(priorName);
            if (priorSel != null) {
                String actual = findOptionIgnoreCase(variantOpts, priorName);
                if (actual == null || !actual.equalsIgnoreCase(priorSel)) {
                    return false;
                }
            }
        }
        return true;
    }

    private void handleOptionSelect(int groupIdx, String optionName, String valueName) {
        ProductVariant prevVariant = activeVariant;
        String currentShownPath = getCurrentDisplayedImagePath();

        selectedValues.put(optionName, valueName);
        feedbackLabel.setText(" ");

        ProductVariant exact = findMatchingVariant();
        if (exact == null) {
            ProductVariant bestInStock = null;
            ProductVariant bestAny = null;
            int bestInStockKeep = -1;
            int bestAnyKeep = -1;

            for (ProductVariant v : currentVariants) {
                if (!v.isActive() || v.getOptions() == null) continue;
                String actual = findOptionIgnoreCase(v.getOptions(), optionName);
                if (actual == null || !actual.equalsIgnoreCase(valueName)) continue;
                if (!matchesPriorSelections(v.getOptions(), groupIdx)) continue;

                int keptDownstream = 0;
                for (int j = groupIdx + 1; j < currentOptions.size(); j++) {
                    String downName = currentOptions.get(j).getOptionName();
                    String prevDown = selectedValues.get(downName);
                    if (prevDown != null && prevDown.equalsIgnoreCase(findOptionIgnoreCase(v.getOptions(), downName))) {
                        keptDownstream++;
                    }
                }
                if (keptDownstream > bestAnyKeep) {
                    bestAnyKeep = keptDownstream;
                    bestAny = v;
                }
                if (!v.isOutOfStock() && keptDownstream > bestInStockKeep) {
                    bestInStockKeep = keptDownstream;
                    bestInStock = v;
                }
            }

            ProductVariant target = bestInStock != null ? bestInStock : bestAny;
            if (target != null && target.getOptions() != null) {
                selectedValues.clear();
                selectedValues.putAll(target.getOptions());
            }
        }

        ProductVariant nextVariant = findMatchingVariant();
        boolean shouldJumpGallery = false;
        if (nextVariant != null && (prevVariant == null || prevVariant.getId() != nextVariant.getId())) {
            List<String> prevImages = prevVariant != null
                    ? imagePathsByVariantId.getOrDefault(prevVariant.getId(), Collections.emptyList())
                    : Collections.emptyList();
            List<String> nextImages = imagePathsByVariantId.getOrDefault(nextVariant.getId(), Collections.emptyList());

            if (!nextImages.isEmpty()) {
                boolean sameImageGroup = prevImages.equals(nextImages);
                shouldJumpGallery = !sameImageGroup
                        || currentShownPath == null
                        || !nextImages.contains(currentShownPath);
            } else if (nextVariant.getImagePath() != null && !nextVariant.getImagePath().isBlank()) {
                shouldJumpGallery = !nextVariant.getImagePath().trim().equals(currentShownPath);
            }
        }
        refreshOptionsAndActiveVariant(shouldJumpGallery);
    }

    private ProductVariant findMatchingVariant() {
        if (currentVariants.isEmpty()) return null;
        if (currentOptions.isEmpty()) return currentVariants.get(0);

        for (ProductVariant v : currentVariants) {
            if (!v.isActive() || v.getOptions() == null) continue;
            boolean allMatch = true;
            for (ProductOption opt : currentOptions) {
                String selected = selectedValues.get(opt.getOptionName());
                if (selected != null) {
                    String actual = findOptionIgnoreCase(v.getOptions(), opt.getOptionName());
                    if (actual == null || !actual.equalsIgnoreCase(selected)) {
                        allMatch = false;
                        break;
                    }
                }
            }
            if (allMatch) return v;
        }
        return null;
    }

    private void updateActiveVariantDisplay(boolean syncGallery) {
        if (activeVariant == null) {
            selectedVariantLabel.setText("Seçenek bulunamadı");
            priceHighlightLabel.setText(LunenTheme.formatPrice(currentProduct.getMinPrice()));
            stockBadgePill.setText("Tükendi");
            stockBadgePill.setBackground(LunenTheme.PRIMARY);
            stockBadgePill.setForeground(Color.WHITE);
            stockStatusLabel.setText("Bu kombinasyon şu an satışta değil.");
            stockStatusLabel.setForeground(LunenTheme.DANGER);
            addToCartCapsule.setLeftText(LunenTheme.formatPrice(currentProduct.getMinPrice()));
            addToCartCapsule.setRightText("Tükendi");
            addToCartCapsule.setEnabled(false);
            if (syncGallery) {
                showGalleryIndex(0);
            }
            return;
        }

        selectedVariantLabel.setText(activeVariant.getDisplayName());
        String formattedPrice = LunenTheme.formatPrice(activeVariant.getPrice());
        priceHighlightLabel.setText(formattedPrice);

        if (syncGallery) {
            showGalleryIndex(findFirstGalleryIndexForVariant(activeVariant));
        }

        addToCartCapsule.setLeftText(formattedPrice);
        if (activeVariant.isOutOfStock()) {
            stockBadgePill.setText("Tükendi");
            stockBadgePill.setBackground(LunenTheme.PRIMARY);
            stockBadgePill.setForeground(Color.WHITE);
            stockStatusLabel.setText("Bu varyant şu an stokta bulunmuyor.");
            stockStatusLabel.setForeground(LunenTheme.DANGER);
            addToCartCapsule.setRightText("Tükendi");
            addToCartCapsule.setEnabled(false);
        } else {
            if (activeVariant.isLowStock()) {
                stockBadgePill.setText("Son " + activeVariant.getStock() + " adet");
                stockBadgePill.setBackground(LunenTheme.DANGER_SOFT);
                stockBadgePill.setForeground(LunenTheme.DANGER);
                stockStatusLabel.setText("Son " + activeVariant.getStock() + " adet kaldı!");
                stockStatusLabel.setForeground(LunenTheme.DANGER);
            } else {
                stockBadgePill.setText("Stokta");
                stockBadgePill.setBackground(LunenTheme.SUCCESS_SOFT);
                stockBadgePill.setForeground(LunenTheme.SUCCESS);
                stockStatusLabel.setText("Stokta mevcut (" + activeVariant.getStock() + " adet)");
                stockStatusLabel.setForeground(LunenTheme.SUCCESS);
            }
            addToCartCapsule.setRightText("Sepete Ekle");
            addToCartCapsule.setEnabled(true);
        }
    }

    // =========================================================================
    // ZENGİN İÇERİK BLOKLARI VEYA SADE AÇIKLAMA
    // =========================================================================

    private void rebuildDescriptionSection() {
        descriptionSectionHost.removeAll();

        if (!currentDescriptionBlocks.isEmpty()) {
            descriptionSectionHost.setVisible(true);
            int row = 0;
            int i = 0;
            while (i < currentDescriptionBlocks.size()) {
                ProductDescriptionBlock b = currentDescriptionBlocks.get(i);
                String layout = b.getLayoutType() != null
                        ? b.getLayoutType()
                        : ProductDescriptionBlock.LAYOUT_GRID_CARD;

                if (ProductDescriptionBlock.LAYOUT_FULL_BANNER.equals(layout)) {
                    addRow(descriptionSectionHost, buildFullBannerBlock(b), row++, 0, 24);
                    i++;
                } else if (ProductDescriptionBlock.LAYOUT_TEXT_ONLY.equals(layout)) {
                    addRow(descriptionSectionHost, buildTextOnlyBlock(b), row++, 0, 22);
                    i++;
                } else {
                    JPanel firstCard = buildGridFeatureCard(b);
                    if (i + 1 < currentDescriptionBlocks.size()
                            && ProductDescriptionBlock.LAYOUT_GRID_CARD.equals(currentDescriptionBlocks.get(i + 1).getLayoutType())) {
                        JPanel secondCard = buildGridFeatureCard(currentDescriptionBlocks.get(i + 1));
                        ResponsiveSplitPanel pair = new ResponsiveSplitPanel(firstCard, secondCard, 0.5, 0.5, 760, 24);
                        addRow(descriptionSectionHost, pair, row++, 0, 26);
                        i += 2;
                    } else {
                        JPanel spacer = new JPanel();
                        spacer.setOpaque(false);
                        ResponsiveSplitPanel singleHalf = new ResponsiveSplitPanel(firstCard, spacer, 0.5, 0.5, 760, 24);
                        addRow(descriptionSectionHost, singleHalf, row++, 0, 26);
                        i++;
                    }
                }
            }
        } else {
            String desc = (currentProduct != null && currentProduct.getDescription() != null
                    && !currentProduct.getDescription().isBlank())
                    ? currentProduct.getDescription().trim()
                    : "Bu ürün için detaylı açıklama yakında eklenecektir.";

            descriptionSectionHost.setVisible(true);
            JLabel descHeading = new JLabel("Ürün Açıklaması");
            descHeading.setFont(LunenTheme.FONT_H2);
            descHeading.setForeground(LunenTheme.TEXT_PRIMARY);
            addRow(descriptionSectionHost, descHeading, 0, 0, 10);

            JPanel descCard = LunenComponents.createCardPanel(new BorderLayout(), 24);
            descCard.add(createWrappedReadOnlyText(desc, LunenTheme.FONT_BODY, LunenTheme.TEXT_SECONDARY), BorderLayout.CENTER);
            addRow(descriptionSectionHost, descCard, 1, 0, 0);
        }

        descriptionSectionHost.revalidate();
        descriptionSectionHost.repaint();
    }

    private JPanel buildFullBannerBlock(ProductDescriptionBlock block) {
        BufferedImage img = LunenComponents.loadImage(block.getImagePath());
        String title = block.getTitle() != null ? block.getTitle().trim() : "";
        String body = block.getBodyText() != null ? block.getBodyText().trim() : "";

        if (img == null) {
            return buildTextOnlyBlock(block);
        }

        JPanel wrapper = new JPanel(new BorderLayout(0, 12));
        wrapper.setOpaque(false);

        BannerBlockCanvas bannerCanvas = new BannerBlockCanvas(img, title);
        wrapper.add(bannerCanvas, BorderLayout.CENTER);

        if (!body.isEmpty()) {
            JTextArea bodyArea = createWrappedReadOnlyText(body, LunenTheme.FONT_BODY, LunenTheme.TEXT_SECONDARY);
            bodyArea.setBorder(BorderFactory.createEmptyBorder(2, 4, 0, 4));
            wrapper.add(bodyArea, BorderLayout.SOUTH);
        }
        return wrapper;
    }

    private JPanel buildGridFeatureCard(ProductDescriptionBlock block) {
        JPanel card = new JPanel(new BorderLayout(0, 12));
        card.setOpaque(false);

        BufferedImage img = LunenComponents.loadImage(block.getImagePath());
        if (img != null) {
            FeatureImageCanvas canvas = new FeatureImageCanvas(img);
            card.add(canvas, BorderLayout.CENTER);
        }

        String title = block.getTitle() != null ? block.getTitle().trim() : "";
        String body = block.getBodyText() != null ? block.getBodyText().trim() : "";

        if (!title.isEmpty() || !body.isEmpty()) {
            JPanel textStack = new JPanel(new BorderLayout(0, 6));
            textStack.setOpaque(false);
            textStack.setBorder(BorderFactory.createEmptyBorder(2, 2, 4, 2));

            if (!title.isEmpty()) {
                JLabel titleLbl = new JLabel(title);
                titleLbl.setFont(new Font("Segoe UI", Font.BOLD, 17));
                titleLbl.setForeground(LunenTheme.TEXT_PRIMARY);
                textStack.add(titleLbl, BorderLayout.NORTH);
            }
            if (!body.isEmpty()) {
                textStack.add(createWrappedReadOnlyText(body, LunenTheme.FONT_BODY, LunenTheme.TEXT_SECONDARY), BorderLayout.CENTER);
            }
            card.add(textStack, img != null ? BorderLayout.SOUTH : BorderLayout.CENTER);
        }
        return card;
    }

    private JPanel buildTextOnlyBlock(ProductDescriptionBlock block) {
        JPanel card = LunenComponents.createCardPanel(new BorderLayout(0, 8), 24);
        String title = block.getTitle() != null ? block.getTitle().trim() : "";
        String body = block.getBodyText() != null ? block.getBodyText().trim() : "";

        if (!title.isEmpty()) {
            JLabel titleLbl = new JLabel(title);
            titleLbl.setFont(LunenTheme.FONT_H3);
            titleLbl.setForeground(LunenTheme.TEXT_PRIMARY);
            card.add(titleLbl, BorderLayout.NORTH);
        }
        if (!body.isEmpty()) {
            card.add(createWrappedReadOnlyText(body, LunenTheme.FONT_BODY, LunenTheme.TEXT_SECONDARY), BorderLayout.CENTER);
        }
        return card;
    }

    // =========================================================================
    // ÜRÜN ÖZELLİKLERİ
    // =========================================================================

    private void rebuildSpecsSection() {
        specsSectionHost.removeAll();
        if (currentSpecs.isEmpty()) {
            specsSectionHost.setVisible(false);
            specsSectionHost.revalidate();
            specsSectionHost.repaint();
            return;
        }

        specsSectionHost.setVisible(true);

        JPanel leftHeadingPanel = new JPanel(new BorderLayout());
        leftHeadingPanel.setOpaque(false);
        leftHeadingPanel.setBorder(BorderFactory.createEmptyBorder(8, 0, 0, 12));

        JLabel titleLbl = new JLabel("Ürün Özellikleri");
        titleLbl.setFont(new Font("Segoe UI", Font.BOLD, 30));
        titleLbl.setForeground(LunenTheme.TEXT_PRIMARY);
        leftHeadingPanel.add(titleLbl, BorderLayout.NORTH);

        LunenComponents.RoundedPanel specsCard = new LunenComponents.RoundedPanel(
                new GridBagLayout(), 16, new Color(0xF1, 0xF2, 0xF4), LunenTheme.BORDER
        );
        specsCard.setBorder(BorderFactory.createEmptyBorder(24, 28, 24, 28));

        int rowIdx = 0;
        for (int i = 0; i < currentSpecs.size(); i++) {
            ProductSpec spec = currentSpecs.get(i);
            JPanel specRow = new JPanel(new BorderLayout(24, 0));
            specRow.setOpaque(false);
            specRow.setBorder(BorderFactory.createEmptyBorder(13, 0, 13, 0));

            JLabel keyLbl = new JLabel(spec.getSpecKey() != null ? spec.getSpecKey().trim() : "");
            keyLbl.setFont(new Font("Segoe UI", Font.BOLD, 14));
            keyLbl.setForeground(LunenTheme.TEXT_PRIMARY);
            keyLbl.setVerticalAlignment(SwingConstants.TOP);
            keyLbl.setPreferredSize(new Dimension(190, 22));

            JPanel keyWrap = new JPanel(new BorderLayout());
            keyWrap.setOpaque(false);
            keyWrap.add(keyLbl, BorderLayout.NORTH);

            JTextArea valArea = createWrappedReadOnlyText(
                    spec.getSpecValue() != null ? spec.getSpecValue().trim() : "",
                    new Font("Segoe UI", Font.PLAIN, 14),
                    LunenTheme.TEXT_SECONDARY
            );

            specRow.add(keyWrap, BorderLayout.WEST);
            specRow.add(valArea, BorderLayout.CENTER);
            addRow(specsCard, specRow, rowIdx++, 0, 0);

            if (i < currentSpecs.size() - 1) {
                JSeparator sep = new JSeparator();
                sep.setForeground(new Color(0xDC, 0xDF, 0xE5));
                addRow(specsCard, sep, rowIdx++, 0, 0);
            }
        }

        ResponsiveSplitPanel specsSplit = new ResponsiveSplitPanel(
                leftHeadingPanel, specsCard, 0.30, 0.70, 760, 24
        );
        specsSectionHost.add(specsSplit, BorderLayout.CENTER);
        specsSectionHost.revalidate();
        specsSectionHost.repaint();
    }

    // =========================================================================
    // SEPET, FAVORİ VE DEĞERLENDİRMELER
    // =========================================================================

    private void handleAddToCart() {
        if (activeVariant == null || activeVariant.isOutOfStock()) return;
        if (!ensureCustomerAction("Ürünü sepete eklemek için giriş yapmanız gerekiyor.")) return;

        User current = SessionManager.getInstance().getCurrentUser();
        try {
            cartDAO.addToCart(current.getId(), activeVariant.getId(), 1, null);
            feedbackLabel.setForeground(LunenTheme.SUCCESS);
            feedbackLabel.setText("Ürün sepetinize eklendi.");
            if (onCartCountChanged != null) {
                onCartCountChanged.accept(cartDAO.getTotalItemCount(current.getId()));
            }
        } catch (IllegalStateException ex) {
            feedbackLabel.setForeground(LunenTheme.DANGER);
            feedbackLabel.setText(ex.getMessage());
        } catch (Exception ex) {
            feedbackLabel.setForeground(LunenTheme.DANGER);
            feedbackLabel.setText("Ürün sepete eklenemedi.");
        }
    }

    private void syncFavoriteState() {
        SessionManager sm = SessionManager.getInstance();
        if (sm.isLoggedIn() && currentProduct != null) {
            isFavorited = favoriteDAO.isFavorite(sm.getCurrentUser().getId(), currentProduct.getId());
        } else {
            isFavorited = false;
        }
        favoriteBtn.setIcon(LunenIcons.heart(20, isFavorited ? LunenTheme.DANGER : LunenTheme.TEXT_SECONDARY, isFavorited));
    }

    private void handleFavoriteToggle() {
        if (!ensureCustomerAction("Ürünleri favorilerinize eklemek için giriş yapmanız gerekiyor.")) return;
        User current = SessionManager.getInstance().getCurrentUser();
        if (current == null || currentProduct == null) return;
        isFavorited = favoriteDAO.toggleFavorite(current.getId(), currentProduct.getId());
        favoriteBtn.setIcon(LunenIcons.heart(20, isFavorited ? LunenTheme.DANGER : LunenTheme.TEXT_SECONDARY, isFavorited));
        if (onFavoriteChanged != null) {
            onFavoriteChanged.run();
        }
    }

    private void refreshReviewsSection() {
        if (currentProduct == null) return;
        double avg = reviewDAO.getAverageRating(currentProduct.getId());
        int count = reviewDAO.getReviewCount(currentProduct.getId());
        currentProduct.setAverageRating(avg);
        currentProduct.setReviewCount(count);

        starBadgeLabel.setText(count > 0 ? String.format("%.1f", avg) : "Yeni");
        starBadgeLabel.setIcon(LunenIcons.star(16, count > 0 ? LunenTheme.STAR_GOLD : LunenTheme.TEXT_MUTED, count > 0));
        reviewsHeadingLabel.setText("Değerlendirmeler ve Yorumlar (" + count + ")");

        reviewFormHost.removeAll();
        User current = SessionManager.getInstance().getCurrentUser();
        if (current != null && SessionManager.getInstance().isCustomer()) {
            if (reviewDAO.canUserReview(current.getId(), currentProduct.getId())) {
                reviewFormHost.add(buildWriteReviewCard(current.getId()), BorderLayout.CENTER);
            } else if (reviewDAO.hasUserReviewed(current.getId(), currentProduct.getId())) {
                reviewFormHost.add(createReviewInfoBanner(
                        "Bu ürünü daha önce değerlendirdiniz. Görüşünüz için teşekkür ederiz.", LunenTheme.SUCCESS
                ), BorderLayout.CENTER);
            } else {
                reviewFormHost.add(createReviewInfoBanner(
                        "Doğrulanmış alıcı kuralı: Bu ürüne yalnızca ürünü satın almış müşteriler yıldız ve yorum bırakabilir.",
                        LunenTheme.TEXT_SECONDARY
                ), BorderLayout.CENTER);
            }
        }
        reviewFormHost.revalidate();
        reviewFormHost.repaint();

        reviewsListHost.removeAll();
        List<ProductReview> reviews = reviewDAO.getReviewsByProductId(currentProduct.getId());
        if (reviews.isEmpty()) {
            JPanel emptyCard = LunenComponents.createCardPanel(new BorderLayout(), 20);
            JLabel emptyLbl = new JLabel("Bu ürün için henüz değerlendirme yapılmamış.");
            emptyLbl.setFont(LunenTheme.FONT_BODY);
            emptyLbl.setForeground(LunenTheme.TEXT_SECONDARY);
            emptyCard.add(emptyLbl, BorderLayout.CENTER);
            addRow(reviewsListHost, emptyCard, 0, 0, 0);
        } else {
            for (int i = 0; i < reviews.size(); i++) {
                addRow(reviewsListHost, buildSingleReviewCard(reviews.get(i)), i, 0, 12);
            }
        }
        reviewsListHost.revalidate();
        reviewsListHost.repaint();
    }

    private JPanel buildWriteReviewCard(int userId) {
        JPanel card = LunenComponents.createCardPanel(new GridBagLayout(), 20);
        int r = 0;

        JLabel title = new JLabel("Ürünü Değerlendir");
        title.setFont(LunenTheme.FONT_H3);
        title.setForeground(LunenTheme.TEXT_PRIMARY);
        addRow(card, title, r++, 0, 10);

        selectedReviewStars = 5;
        JPanel starRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        starRow.setOpaque(false);
        List<JButton> starButtons = new ArrayList<>();

        Runnable repaintStars = () -> {
            for (int i = 0; i < starButtons.size(); i++) {
                boolean filled = (i + 1) <= selectedReviewStars;
                starButtons.get(i).setIcon(LunenIcons.star(20, filled ? LunenTheme.STAR_GOLD : LunenTheme.BORDER_STRONG, filled));
            }
        };

        for (int s = 1; s <= 5; s++) {
            final int score = s;
            JButton sb = new JButton();
            sb.setContentAreaFilled(false);
            sb.setBorderPainted(false);
            sb.setFocusPainted(false);
            sb.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            sb.setBorder(BorderFactory.createEmptyBorder(2, 2, 2, 2));
            sb.addActionListener(e -> {
                selectedReviewStars = score;
                repaintStars.run();
            });
            starButtons.add(sb);
            starRow.add(sb);
        }
        repaintStars.run();
        addRow(card, starRow, r++, 0, 10);

        JTextArea commentArea = new JTextArea(3, 30);
        commentArea.setFont(LunenTheme.FONT_BODY);
        commentArea.setLineWrap(true);
        commentArea.setWrapStyleWord(true);
        JScrollPane areaScroll = new JScrollPane(commentArea);
        areaScroll.setBorder(BorderFactory.createLineBorder(LunenTheme.BORDER_STRONG, 1, true));
        addRow(card, areaScroll, r++, 0, 10);

        JLabel errLbl = new JLabel(" ");
        errLbl.setFont(LunenTheme.FONT_SMALL_BOLD);
        errLbl.setForeground(LunenTheme.DANGER);

        JButton submitBtn = LunenComponents.createPrimaryButton("Değerlendirmeyi Gönder");
        submitBtn.addActionListener(e -> {
            errLbl.setText(" ");
            try {
                if (!ensureCustomerAction("Değerlendirme yazmak için giriş yapmanız gerekiyor.")) return;
                reviewDAO.addReview(userId, currentProduct.getId(), selectedReviewStars, commentArea.getText().trim());
                refreshReviewsSection();
            } catch (IllegalArgumentException | IllegalStateException ex) {
                errLbl.setText(ex.getMessage());
            } catch (Exception ex) {
                errLbl.setText("Yorum kaydedilirken bir hata oluştu.");
            }
        });

        JPanel bottomBar = new JPanel(new BorderLayout(12, 0));
        bottomBar.setOpaque(false);
        bottomBar.add(errLbl, BorderLayout.CENTER);
        bottomBar.add(submitBtn, BorderLayout.EAST);
        addRow(card, bottomBar, r++, 0, 0);

        return card;
    }

    private JPanel createReviewInfoBanner(String message, Color textColor) {
        LunenComponents.RoundedPanel box = new LunenComponents.RoundedPanel(
                new BorderLayout(), 12, LunenTheme.BG_CARD, LunenTheme.BORDER
        );
        box.setBorder(BorderFactory.createEmptyBorder(12, 16, 12, 16));
        JLabel lbl = new JLabel(message);
        lbl.setFont(LunenTheme.FONT_SMALL_BOLD);
        lbl.setForeground(textColor);
        box.add(lbl, BorderLayout.CENTER);
        return box;
    }

    private JPanel buildSingleReviewCard(ProductReview review) {
        JPanel card = LunenComponents.createCardPanel(new BorderLayout(0, 8), 18);

        JPanel top = new JPanel(new BorderLayout(10, 0));
        top.setOpaque(false);

        JPanel authorRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        authorRow.setOpaque(false);

        JLabel nameLbl = new JLabel(review.getReviewerName() != null ? review.getReviewerName() : "Müşteri");
        nameLbl.setFont(LunenTheme.FONT_BODY_BOLD);
        nameLbl.setForeground(LunenTheme.TEXT_PRIMARY);

        JLabel verifiedTag = new JLabel("Doğrulanmış Alıcı");
        verifiedTag.setFont(new Font("Segoe UI", Font.BOLD, 10));
        verifiedTag.setForeground(LunenTheme.SUCCESS);
        verifiedTag.setBackground(LunenTheme.SUCCESS_SOFT);
        verifiedTag.setOpaque(true);
        verifiedTag.setBorder(BorderFactory.createEmptyBorder(2, 7, 2, 7));

        authorRow.add(nameLbl);
        authorRow.add(verifiedTag);

        JPanel rightMeta = new JPanel(new FlowLayout(FlowLayout.RIGHT, 4, 0));
        rightMeta.setOpaque(false);
        for (int i = 1; i <= 5; i++) {
            boolean filled = i <= review.getRating();
            rightMeta.add(new JLabel(LunenIcons.star(13, filled ? LunenTheme.STAR_GOLD : LunenTheme.BORDER_STRONG, filled)));
        }
        if (review.getCreatedAt() != null && review.getCreatedAt().length() >= 10) {
            JLabel dateLbl = new JLabel("  " + review.getCreatedAt().substring(0, 10));
            dateLbl.setFont(LunenTheme.FONT_SMALL);
            dateLbl.setForeground(LunenTheme.TEXT_MUTED);
            rightMeta.add(dateLbl);
        }

        top.add(authorRow, BorderLayout.WEST);
        top.add(rightMeta, BorderLayout.EAST);

        JTextArea commentArea = createWrappedReadOnlyText(review.getComment(), LunenTheme.FONT_BODY, LunenTheme.TEXT_SECONDARY);
        card.add(top, BorderLayout.NORTH);
        card.add(commentArea, BorderLayout.CENTER);
        return card;
    }

    // =========================================================================
    // YARDIMCI BİLEŞENLER VE KESKİN GÖRSEL TUVALLERİ (g2.clip)
    // =========================================================================

    private static JTextArea createWrappedReadOnlyText(String text, Font font, Color color) {
        JTextArea area = new JTextArea(text != null ? text : "");
        area.setFont(font);
        area.setForeground(color);
        area.setEditable(false);
        area.setFocusable(false);
        area.setOpaque(false);
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        area.setBorder(BorderFactory.createEmptyBorder());
        return area;
    }

    private static JButton createGalleryArrowButton(String symbol) {
        JButton btn = new JButton(symbol) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(getModel().isRollover()
                        ? new Color(255, 255, 255, 250)
                        : new Color(255, 255, 255, 220));
                g2.fillOval(1, 1, getWidth() - 2, getHeight() - 2);
                g2.setColor(getModel().isRollover() ? LunenTheme.PRIMARY : LunenTheme.BORDER_STRONG);
                g2.setStroke(new BasicStroke(1.2f));
                g2.drawOval(1, 1, getWidth() - 3, getHeight() - 3);
                g2.dispose();
                super.paintComponent(g);
            }
        };
        btn.setFont(LunenTheme.FONT_BODY_BOLD);
        btn.setForeground(LunenTheme.TEXT_PRIMARY);
        btn.setPreferredSize(new Dimension(40, 40));
        btn.setOpaque(false);
        btn.setContentAreaFilled(false);
        btn.setBorderPainted(false);
        btn.setFocusPainted(false);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return btn;
    }

    private void addRow(JPanel panel, JComponent comp, int row, int topGap, int bottomGap) {
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridx = 0;
        gbc.gridy = row;
        gbc.weightx = 1.0;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.anchor = GridBagConstraints.NORTHWEST;
        gbc.insets = new Insets(topGap, 0, bottomGap, 0);
        panel.add(comp, gbc);
    }

    private boolean ensureCustomerAction(String loginPrompt) {
        SessionManager sm = SessionManager.getInstance();
        if (!sm.isLoggedIn()) {
            if (onAuthRequired != null) {
                onAuthRequired.accept(loginPrompt);
            }
            return false;
        }
        if (!sm.hasPermission(Permission.SHOP_AND_INTERACT)) {
            JOptionPane.showMessageDialog(this, "Bu işlem yalnızca müşteri hesaplarıyla yapılabilir.");
            return false;
        }
        return true;
    }

    private static final class DetailOptionPillButton extends JButton {
        private final boolean selectedPill;
        private final boolean outOfStock;

        DetailOptionPillButton(String text, boolean selectedPill, boolean outOfStock) {
            super(text);
            this.selectedPill = selectedPill;
            this.outOfStock = outOfStock;
            setFont(new Font("Segoe UI", selectedPill ? Font.BOLD : Font.PLAIN, 13));
            setForeground(selectedPill && !outOfStock
                    ? Color.WHITE
                    : (outOfStock ? LunenTheme.TEXT_MUTED : LunenTheme.TEXT_PRIMARY));
            setOpaque(false);
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setBorder(BorderFactory.createEmptyBorder(9, 18, 9, 18));
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int w = getWidth();
            int h = getHeight();
            int arc = h - 2;
            RoundRectangle2D pill = new RoundRectangle2D.Float(1f, 1f, w - 2f, h - 2f, arc, arc);

            if (selectedPill && !outOfStock) {
                g2.setColor(LunenTheme.PRIMARY);
                g2.fill(pill);
                g2.setColor(LunenTheme.PRIMARY);
                g2.setStroke(new BasicStroke(1.6f));
                g2.draw(pill);
            } else {
                g2.setColor(outOfStock
                        ? new Color(0xF8, 0xF9, 0xFA)
                        : (getModel().isRollover() ? LunenTheme.BG_SUBTLE : Color.WHITE));
                g2.fill(pill);
                g2.setColor(selectedPill
                        ? LunenTheme.PRIMARY
                        : (getModel().isRollover() ? LunenTheme.TEXT_SECONDARY : LunenTheme.BORDER_STRONG));
                g2.setStroke(new BasicStroke(selectedPill ? 1.8f : 1.1f));
                g2.draw(pill);
            }

            g2.dispose();
            super.paintComponent(g);

            if (outOfStock) {
                Graphics2D gStrike = (Graphics2D) g.create();
                gStrike.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                gStrike.setColor(selectedPill ? LunenTheme.TEXT_SECONDARY : new Color(0x9C, 0xA3, 0xAF));
                gStrike.setStroke(new BasicStroke(1.2f));
                gStrike.drawLine(10, h - 8, w - 10, 8);
                gStrike.dispose();
            }
        }
    }

    private static final class VerticalThumbsPanel extends JPanel implements Scrollable {
        VerticalThumbsPanel() {
            setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
            setOpaque(false);
            setBorder(BorderFactory.createEmptyBorder(2, 2, 2, 4));
        }

        @Override public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
        @Override public int getScrollableUnitIncrement(Rectangle r, int o, int d) { return 36; }
        @Override public int getScrollableBlockIncrement(Rectangle r, int o, int d) { return 160; }
        @Override public boolean getScrollableTracksViewportWidth() { return true; }
        @Override public boolean getScrollableTracksViewportHeight() { return false; }
    }

    private static final class MainGalleryCanvas extends JPanel {
        private BufferedImage image;
        private String fallbackTitle = "Ürün Görseli";

        MainGalleryCanvas() {
            setOpaque(false);
        }

        void setImage(BufferedImage img, String fallbackTitle) {
            this.image = img;
            this.fallbackTitle = (fallbackTitle != null && !fallbackTitle.isBlank()) ? fallbackTitle : "LUNEN";
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            int w = getWidth();
            int h = getHeight();
            if (w <= 2 || h <= 2) return;

            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.clip(new RoundRectangle2D.Float(0, 0, w, h, 14, 14));

            if (image != null && image.getWidth() > 0 && image.getHeight() > 0) {
                g2.setColor(Color.WHITE);
                g2.fillRect(0, 0, w, h);
                LunenImageScaler.drawContain(g2, image, w, h, 12);
            } else {
                g2.setColor(LunenTheme.BG_SUBTLE);
                g2.fillRect(0, 0, w, h);
                g2.setColor(LunenTheme.TEXT_MUTED);
                g2.setFont(LunenTheme.FONT_BODY_BOLD);
                FontMetrics fm = g2.getFontMetrics();
                int tw = fm.stringWidth(fallbackTitle);
                g2.drawString(fallbackTitle, Math.max(12, (w - tw) / 2), (h + fm.getAscent()) / 2);
            }
            g2.dispose();
        }
    }

    private static final class ThumbnailCanvas extends JPanel {
        private final BufferedImage image;
        private final String fallback;

        ThumbnailCanvas(BufferedImage image, String fallback) {
            this.image = image;
            this.fallback = fallback;
            setOpaque(false);
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            int w = getWidth();
            int h = getHeight();
            if (w <= 2 || h <= 2) return;

            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.clip(new RoundRectangle2D.Float(0, 0, w, h, 8, 8));

            if (image != null && image.getWidth() > 0 && image.getHeight() > 0) {
                g2.setColor(Color.WHITE);
                g2.fillRect(0, 0, w, h);
                LunenImageScaler.drawContain(g2, image, w, h, 3);
            } else {
                g2.setColor(LunenTheme.BG_SUBTLE);
                g2.fillRect(0, 0, w, h);
                g2.setColor(LunenTheme.TEXT_MUTED);
                g2.setFont(LunenTheme.FONT_SMALL_BOLD);
                FontMetrics fm = g2.getFontMetrics();
                g2.drawString(fallback, (w - fm.stringWidth(fallback)) / 2, (h + fm.getAscent() - fm.getDescent()) / 2);
            }
            g2.dispose();
        }
    }

    private static final class BannerBlockCanvas extends JPanel {
        private final BufferedImage image;
        private final String overlayTitle;

        BannerBlockCanvas(BufferedImage image, String overlayTitle) {
            this.image = image;
            this.overlayTitle = overlayTitle != null ? overlayTitle.trim() : "";
            setOpaque(false);
        }

        @Override
        public Dimension getPreferredSize() {
            int w = getWidth() > 0 ? getWidth() : 1400;
            int h = 440;
            if (image != null && image.getWidth() > 0 && image.getHeight() > 0) {
                double ratio = (double) image.getHeight() / image.getWidth();
                h = (int) Math.round(w * ratio);
                h = Math.max(280, Math.min(640, h));
            }
            return new Dimension(w, h);
        }

        @Override
        public Dimension getMinimumSize() {
            return new Dimension(280, 260);
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            int w = getWidth();
            int h = getHeight();
            if (w <= 2 || h <= 2 || image == null) return;

            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g2.clip(new RoundRectangle2D.Float(0, 0, w, h, 18, 18));

            LunenImageScaler.drawCover(g2, image, w, h);

            if (!overlayTitle.isEmpty()) {
                GradientPaint scrim = new GradientPaint(
                        0, 0, new Color(0, 0, 0, 95),
                        0, h, new Color(0, 0, 0, 145)
                );
                g2.setPaint(scrim);
                g2.fillRect(0, 0, w, h);

                g2.setFont(new Font("Segoe UI", Font.BOLD, 30));
                g2.setColor(Color.WHITE);
                FontMetrics fm = g2.getFontMetrics();
                int tw = fm.stringWidth(overlayTitle);
                g2.drawString(overlayTitle, Math.max(16, (w - tw) / 2), (h + fm.getAscent() - fm.getDescent()) / 2);
            }
            g2.dispose();
        }
    }

    private static final class FeatureImageCanvas extends JPanel {
        private final BufferedImage image;

        FeatureImageCanvas(BufferedImage image) {
            this.image = image;
            setOpaque(false);
        }

        @Override
        public Dimension getPreferredSize() {
            int w = getWidth() > 0 ? getWidth() : 680;
            int h = Math.max(380, Math.min(520, (int) Math.round(w * 0.74)));
            return new Dimension(w, h);
        }

        @Override
        public Dimension getMinimumSize() {
            return new Dimension(240, 280);
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            int w = getWidth();
            int h = getHeight();
            if (w <= 2 || h <= 2 || image == null) return;

            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.clip(new RoundRectangle2D.Float(0, 0, w, h, 16, 16));

            LunenImageScaler.drawCover(g2, image, w, h);
            g2.dispose();
        }
    }

    public LunenFooter getFooter() { return footer; }
    public void setOnBack(Runnable onBack) { this.onBack = onBack; }
    public void setOnCartCountChanged(IntConsumer onCartCountChanged) { this.onCartCountChanged = onCartCountChanged; }
    public void setOnFavoriteChanged(Runnable onFavoriteChanged) { this.onFavoriteChanged = onFavoriteChanged; }
    public void setOnAuthRequired(Consumer<String> onAuthRequired) { this.onAuthRequired = onAuthRequired; }

    public void setBackButtonText(String text) {
        backBtn.setText(text != null && !text.isBlank() ? text : "Geri");
    }
}