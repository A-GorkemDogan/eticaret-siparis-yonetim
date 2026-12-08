package com.lunen.ui.customer;

import com.lunen.dao.CartDAO;
import com.lunen.dao.FavoriteDAO;
import com.lunen.dao.ReviewDAO;
import com.lunen.model.Product;
import com.lunen.model.ProductOption;
import com.lunen.model.ProductOptionValue;
import com.lunen.model.ProductReview;
import com.lunen.model.ProductVariant;
import com.lunen.model.User;
import com.lunen.security.SessionManager;
import com.lunen.ui.theme.LunenComponents;
import com.lunen.ui.theme.LunenFooter;
import com.lunen.ui.theme.LunenIcons;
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
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import java.awt.BorderLayout;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.IntConsumer;

/**
 * Çizime uygun responsive LUNEN Ürün Detay sayfası.
 */
public class ProductDetailPanel extends JPanel {

    private final CartDAO cartDAO;
    private final FavoriteDAO favoriteDAO;
    private final ReviewDAO reviewDAO;

    // Sol sütun (Galeri)
    private final JLabel mainImageLabel;
    private final JPanel thumbnailsRow;
    private final List<LunenComponents.RoundedPanel> thumbnailCards = new ArrayList<>();

    // Sağ sütun (Bilgi + Varyantlar + Kapsül)
    private final JLabel brandLabel;
    private final JLabel productNameLabel;
    private final JLabel selectedVariantLabel;
    private final JLabel starBadgeLabel;
    private final JButton favoriteBtn;
    private final JButton backBtn;
    private final JPanel optionsHostPanel;
    private final JLabel stockStatusLabel;
    private final LunenSplitCapsule addToCartCapsule;
    private final JLabel feedbackLabel;

    // Alt bölüm (Açıklama + Yorumlar)
    private final JLabel descriptionBodyLabel;
    private final JLabel reviewsHeadingLabel;
    private final JPanel reviewFormHost;
    private final JPanel reviewsListHost;
    private final LunenFooter footer;

    // Aktif ürün durumu
    private Product currentProduct;
    private List<ProductOption> currentOptions = new ArrayList<>();
    private List<ProductVariant> currentVariants = new ArrayList<>();
    private final Map<String, String> selectedValues = new LinkedHashMap<>();
    private ProductVariant activeVariant;
    private boolean isFavorited = false;
    private int selectedReviewStars = 5;

    private Runnable onBack;
    private IntConsumer onCartCountChanged;
    private Runnable onFavoriteChanged;

    private java.util.function.Consumer<String> onAuthRequired;

    public ProductDetailPanel(CartDAO cartDAO, FavoriteDAO favoriteDAO, ReviewDAO reviewDAO) {
        super(new BorderLayout());
        this.cartDAO = cartDAO;
        this.favoriteDAO = favoriteDAO;
        this.reviewDAO = reviewDAO;
        setBackground(LunenTheme.BG_PAGE);

        LunenComponents.ResponsivePageContainer page = new LunenComponents.ResponsivePageContainer(1280);

        // 1. Üst Geri Tuşu
        this.backBtn = LunenComponents.createBackButton("Geri");
        backBtn.addActionListener(e -> {
            if (onBack != null) onBack.run();
        });
        JPanel backWrap = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        backWrap.setOpaque(false);
        backWrap.add(backBtn);
        page.addSection(backWrap, 14);

        // 2. Sol Kart: Ana Görsel + Yatay Küçük Önizleme Şeridi
        JPanel leftGalleryCol = new JPanel(new BorderLayout(0, 12));
        leftGalleryCol.setOpaque(false);

        JPanel mainImageCard = LunenComponents.createCardPanel(new BorderLayout(), 16);
        mainImageCard.setPreferredSize(new Dimension(360, 360));
        mainImageCard.setMinimumSize(new Dimension(240, 340));
        mainImageLabel = LunenComponents.createProductImageBox(null, "Ürün Görseli", 420, 324);
        mainImageLabel.setPreferredSize(new Dimension(320, 324));
        mainImageLabel.setMinimumSize(new Dimension(200, 300));
        mainImageCard.add(mainImageLabel, BorderLayout.CENTER);

        thumbnailsRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 4));
        thumbnailsRow.setOpaque(false);

        JScrollPane thumbScroll = new JScrollPane(thumbnailsRow);
        thumbScroll.setBorder(BorderFactory.createEmptyBorder());
        thumbScroll.setOpaque(false);
        thumbScroll.getViewport().setOpaque(false);
        thumbScroll.setVerticalScrollBarPolicy(JScrollPane.VERTICAL_SCROLLBAR_NEVER);
        thumbScroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_AS_NEEDED);
        thumbScroll.setPreferredSize(new Dimension(100, 82));

        leftGalleryCol.add(mainImageCard, BorderLayout.CENTER);
        leftGalleryCol.add(thumbScroll, BorderLayout.SOUTH);

        // 3. Sağ Kart: Marka, Ad, Yıldız + Kalp, Dinamik Seçenek Hapları, Stok & Kapsül
        JPanel rightInfoCard = LunenComponents.createCardPanel(new GridBagLayout(), 24);
        int r = 0;

        // Üst satır: Solda Marka + Ürün Adı | Sağda Yıldız + Kalp
        JPanel headerRow = new JPanel(new BorderLayout(12, 0));
        headerRow.setOpaque(false);

        JPanel titleCol = new JPanel();
        titleCol.setOpaque(false);
        titleCol.setLayout(new BoxLayout(titleCol, BoxLayout.Y_AXIS));

        brandLabel = new JLabel("LUNEN");
        brandLabel.setFont(LunenTheme.FONT_SMALL_BOLD);
        brandLabel.setForeground(LunenTheme.TEXT_MUTED);
        brandLabel.setAlignmentX(LEFT_ALIGNMENT);

        productNameLabel = new JLabel("Ürün Adı");
        productNameLabel.setFont(LunenTheme.FONT_H1);
        productNameLabel.setForeground(LunenTheme.TEXT_PRIMARY);
        productNameLabel.setAlignmentX(LEFT_ALIGNMENT);

        selectedVariantLabel = new JLabel("Standart");
        selectedVariantLabel.setFont(LunenTheme.FONT_BODY);
        selectedVariantLabel.setForeground(LunenTheme.TEXT_SECONDARY);
        selectedVariantLabel.setAlignmentX(LEFT_ALIGNMENT);

        titleCol.add(brandLabel);
        titleCol.add(Box.createVerticalStrut(3));
        titleCol.add(productNameLabel);
        titleCol.add(Box.createVerticalStrut(4));
        titleCol.add(selectedVariantLabel);

        JPanel topRightMeta = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        topRightMeta.setOpaque(false);

        starBadgeLabel = LunenComponents.createStarRatingLabel(0, 0);

        favoriteBtn = new JButton(LunenIcons.heart(18, LunenTheme.TEXT_SECONDARY, false));
        favoriteBtn.setToolTipText("Favorilere Ekle / Çıkar");
        favoriteBtn.setContentAreaFilled(false);
        favoriteBtn.setBorderPainted(false);
        favoriteBtn.setFocusPainted(false);
        favoriteBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        favoriteBtn.addActionListener(e -> handleFavoriteToggle());

        topRightMeta.add(starBadgeLabel);
        topRightMeta.add(favoriteBtn);

        headerRow.add(titleCol, BorderLayout.CENTER);
        headerRow.add(topRightMeta, BorderLayout.EAST);
        addRow(rightInfoCard, headerRow, r++, 0, 18);

        // Dinamik Seçenek Grupları (Renk, Switch, Boyut vb.)
        optionsHostPanel = new JPanel(new GridBagLayout());
        optionsHostPanel.setOpaque(false);
        addRow(rightInfoCard, optionsHostPanel, r++, 0, 14);

        // Kritik stok uyarısı (<10) veya stok durumu
        stockStatusLabel = new JLabel(" ");
        stockStatusLabel.setFont(LunenTheme.FONT_SMALL_BOLD);
        stockStatusLabel.setPreferredSize(new Dimension(10, 22));
        addRow(rightInfoCard, stockStatusLabel, r++, 2, 10);

        // İmza Animasyonlu Bölünmüş Kapsül: [ Fiyat | Sepete Ekle ]
        addToCartCapsule = new LunenSplitCapsule("0,00 TL", "Sepete Ekle", 0.40, 380, 560, 48, 16);
        addToCartCapsule.setOnClick(this::handleAddToCart);
        addRow(rightInfoCard, addToCartCapsule, r++, 0, 8);

        feedbackLabel = new JLabel(" ");
        feedbackLabel.setFont(LunenTheme.FONT_SMALL_BOLD);
        feedbackLabel.setPreferredSize(new Dimension(10, 20));
        addRow(rightInfoCard, feedbackLabel, r++, 0, 0);

        ResponsiveSplitPanel topSplit = new ResponsiveSplitPanel(leftGalleryCol, rightInfoCard, 0.50, 0.50, 860, 24);
        page.addSection(topSplit, 24);

        // 4. Ürün Açıklaması Kartı
        JLabel descHeading = new JLabel("Ürün Açıklaması");
        descHeading.setFont(LunenTheme.FONT_H2);
        descHeading.setForeground(LunenTheme.TEXT_PRIMARY);
        page.addSection(descHeading, 10);

        JPanel descCard = LunenComponents.createCardPanel(new BorderLayout(), 22);
        descriptionBodyLabel = new JLabel(" ");
        descriptionBodyLabel.setFont(LunenTheme.FONT_BODY);
        descriptionBodyLabel.setForeground(LunenTheme.TEXT_SECONDARY);
        descCard.add(descriptionBodyLabel, BorderLayout.CENTER);
        page.addSection(descCard, 28);

        // 5. Değerlendirmeler ve Yorumlar Bölümü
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

        // 6. Alt Footer
        footer = new LunenFooter();
        page.setFooter(footer);

        add(LunenComponents.createCleanScrollPane(page), BorderLayout.CENTER);
    }

    /**
     * Ürün, dinamik seçenek grupları ve varyant listesiyle detay ekranını doldurur.
     */
    public void loadProduct(Product product, List<ProductOption> options, List<ProductVariant> variants) {
        this.currentProduct = product;
        this.currentOptions = options != null ? new ArrayList<>(options) : new ArrayList<>();
        this.currentVariants = variants != null ? new ArrayList<>(variants) : new ArrayList<>();
        this.selectedValues.clear();
        this.feedbackLabel.setText(" ");

        brandLabel.setText(product.getBrand() != null ? product.getBrand().toUpperCase() : "LUNEN");
        productNameLabel.setText(product.getName());
        String desc = (product.getDescription() != null && !product.getDescription().isBlank())
                ? product.getDescription()
                : "Bu ürün için detaylı açıklama yakında eklenecektir.";
        descriptionBodyLabel.setText("<html><body style='width:100%'>" + escapeHtml(desc) + "</body></html>");

        // Varsayılan başlangıç varyantı: stokta olan ilk aktif varyant
        ProductVariant initial = currentVariants.stream()
                .filter(v -> v.isActive() && !v.isOutOfStock())
                .findFirst()
                .orElse(currentVariants.isEmpty() ? null : currentVariants.get(0));

        if (initial != null && initial.getOptions() != null) {
            selectedValues.putAll(initial.getOptions());
        }
        // Eksik kalan seçenek grubu varsa ilk değeri ata
        for (ProductOption opt : currentOptions) {
            if (!selectedValues.containsKey(opt.getOptionName()) && !opt.getValues().isEmpty()) {
                selectedValues.put(opt.getOptionName(), opt.getValues().get(0).getValueName());
            }
        }

        buildGalleryThumbnails();
        syncFavoriteState();
        refreshOptionsAndActiveVariant();
        refreshReviewsSection();
    }

    private void buildGalleryThumbnails() {
        thumbnailsRow.removeAll();
        thumbnailCards.clear();

        Set<String> imagePaths = new LinkedHashSet<>();
        if (currentProduct.getImagePath() != null && !currentProduct.getImagePath().isBlank()) {
            imagePaths.add(currentProduct.getImagePath());
        }
        for (ProductVariant v : currentVariants) {
            if (v.getImagePath() != null && !v.getImagePath().isBlank()) {
                imagePaths.add(v.getImagePath());
            }
        }
        if (imagePaths.isEmpty()) {
            imagePaths.add("");
        }

        int idx = 0;
        for (String path : imagePaths) {
            final int cardIndex = idx++;
            final String imgPath = path;
            LunenComponents.RoundedPanel thumbCard = new LunenComponents.RoundedPanel(
                    new BorderLayout(), 10, LunenTheme.BG_CARD, LunenTheme.BORDER
            );
            thumbCard.setBorder(BorderFactory.createEmptyBorder(4, 4, 4, 4));
            thumbCard.setPreferredSize(new Dimension(68, 68));
            thumbCard.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

            JLabel lbl = LunenComponents.createProductImageBox(imgPath, "Görsel " + (cardIndex + 1), 58, 58);
            thumbCard.add(lbl, BorderLayout.CENTER);

            MouseAdapter clicker = new MouseAdapter() {
                @Override
                public void mouseClicked(MouseEvent e) {
                    setMainGalleryImage(imgPath, cardIndex);
                }
            };
            thumbCard.addMouseListener(clicker);
            lbl.addMouseListener(clicker);

            thumbnailCards.add(thumbCard);
            thumbnailsRow.add(thumbCard);
        }

        thumbnailsRow.revalidate();
        thumbnailsRow.repaint();
    }

    private void setMainGalleryImage(String path, int activeThumbIndex) {
        String title = currentProduct != null ? currentProduct.getName() : "LUNEN";
        LunenComponents.setScaledImage(mainImageLabel, path, title, 480, 324);

        for (int i = 0; i < thumbnailCards.size(); i++) {
            thumbnailCards.get(i).setBorderColor(i == activeThumbIndex ? LunenTheme.PRIMARY : LunenTheme.BORDER);
        }
    }

    private void refreshOptionsAndActiveVariant() {
        optionsHostPanel.removeAll();
        activeVariant = findMatchingVariant();

        int optRow = 0;
        for (int groupIdx = 0; groupIdx < currentOptions.size(); groupIdx++) {
            ProductOption option = currentOptions.get(groupIdx);
            String optName = option.getOptionName();
            String currentSelected = selectedValues.get(optName);

            JLabel optLbl = new JLabel(optName);
            optLbl.setFont(LunenTheme.FONT_SMALL_BOLD);
            optLbl.setForeground(LunenTheme.TEXT_PRIMARY);
            addRow(optionsHostPanel, optLbl, optRow++, 0, 6);

            ResponsiveWrapPanel pillsWrap = new ResponsiveWrapPanel(FlowLayout.LEFT, 8, 8);
            for (ProductOptionValue val : option.getValues()) {
                String valName = val.getValueName();
                LunenComponents.VariantPillButton pill = new LunenComponents.VariantPillButton(valName);

                boolean available = isOptionValueAvailableInStock(groupIdx, optName, valName);
                pill.setOutOfStock(!available);
                pill.setSelectedPill(available && valName.equals(currentSelected));

                if (available) {
                    final int capturedGroupIdx = groupIdx;
                    pill.addActionListener(e -> handleOptionSelect(capturedGroupIdx, optName, valName));
                }
                pillsWrap.add(pill);
            }
            addRow(optionsHostPanel, pillsWrap, optRow++, 0, 12);
        }

        optionsHostPanel.revalidate();
        optionsHostPanel.repaint();
        updateActiveVariantDisplay();
    }

    /**
     * İlk seçenek grubunda herhangi bir stoklu varyantı olan değerler seçilebilir;
     * alt seçenek gruplarında önceki seçili gruplarla stoklu kombinasyon oluşturan değerler aktif kalır.
     */
    private boolean isOptionValueAvailableInStock(int groupIdx, String optionName, String valueName) {
        for (ProductVariant v : currentVariants) {
            if (!v.isActive() || v.isOutOfStock()) continue;
            Map<String, String> vOpts = v.getOptions();
            if (vOpts == null || !valueName.equals(vOpts.get(optionName))) continue;

            boolean priorMatch = true;
            for (int i = 0; i < groupIdx; i++) {
                String priorName = currentOptions.get(i).getOptionName();
                String priorSelected = selectedValues.get(priorName);
                if (priorSelected != null && !priorSelected.equals(vOpts.get(priorName))) {
                    priorMatch = false;
                    break;
                }
            }
            if (priorMatch) return true;
        }
        return false;
    }

    private void handleOptionSelect(int groupIdx, String optionName, String valueName) {
        selectedValues.put(optionName, valueName);
        feedbackLabel.setText(" ");

        // Yeni seçimle oluşan kombinasyon stokta yoksa bu seçimi içeren ilk stoklu varyanta yumuşak geçiş yap
        ProductVariant matched = findMatchingVariant();
        if (matched == null || matched.isOutOfStock()) {
            for (ProductVariant v : currentVariants) {
                if (!v.isActive() || v.isOutOfStock() || v.getOptions() == null) continue;
                if (!valueName.equals(v.getOptions().get(optionName))) continue;

                boolean priorOk = true;
                for (int i = 0; i < groupIdx; i++) {
                    String pName = currentOptions.get(i).getOptionName();
                    if (!selectedValues.getOrDefault(pName, "").equals(v.getOptions().get(pName))) {
                        priorOk = false;
                        break;
                    }
                }
                if (priorOk) {
                    selectedValues.clear();
                    selectedValues.putAll(v.getOptions());
                    break;
                }
            }
        }
        refreshOptionsAndActiveVariant();
    }

    private ProductVariant findMatchingVariant() {
        if (currentVariants.isEmpty()) return null;
        if (currentOptions.isEmpty()) return currentVariants.get(0);

        for (ProductVariant v : currentVariants) {
            if (!v.isActive()) continue;
            Map<String, String> vOpts = v.getOptions();
            if (vOpts == null) continue;

            boolean allMatch = true;
            for (ProductOption opt : currentOptions) {
                String selected = selectedValues.get(opt.getOptionName());
                if (selected != null && !selected.equals(vOpts.get(opt.getOptionName()))) {
                    allMatch = false;
                    break;
                }
            }
            if (allMatch) return v;
        }
        return null;
    }

    private void updateActiveVariantDisplay() {
        if (activeVariant == null) {
            selectedVariantLabel.setText("Seçenek bulunamadı");
            stockStatusLabel.setText("Bu kombinasyon şu an satışta değil.");
            stockStatusLabel.setForeground(LunenTheme.DANGER);
            addToCartCapsule.setLeftText(LunenTheme.formatPrice(currentProduct.getMinPrice()));
            addToCartCapsule.setRightText("Tükendi");
            addToCartCapsule.setEnabled(false);
            setMainGalleryImage(currentProduct.getImagePath(), 0);
            return;
        }

        selectedVariantLabel.setText(activeVariant.getDisplayName());
        String imgPath = (activeVariant.getImagePath() != null && !activeVariant.getImagePath().isBlank())
                ? activeVariant.getImagePath()
                : currentProduct.getImagePath();
        setMainGalleryImage(imgPath, findThumbnailIndex(imgPath));

        addToCartCapsule.setLeftText(LunenTheme.formatPrice(activeVariant.getPrice()));
        if (activeVariant.isOutOfStock()) {
            stockStatusLabel.setText("Stokta yok");
            stockStatusLabel.setForeground(LunenTheme.DANGER);
            addToCartCapsule.setRightText("Tükendi");
            addToCartCapsule.setEnabled(false);
        } else {
            if (activeVariant.isLowStock()) {
                stockStatusLabel.setText("Son " + activeVariant.getStock() + " adet kaldı!");
                stockStatusLabel.setForeground(LunenTheme.DANGER);
            } else {
                stockStatusLabel.setText("Stokta mevcut (" + activeVariant.getStock() + " adet)");
                stockStatusLabel.setForeground(LunenTheme.SUCCESS);
            }
            addToCartCapsule.setRightText("Sepete Ekle");
            addToCartCapsule.setEnabled(true);
        }
    }

    private int findThumbnailIndex(String path) {
        if (path == null) return 0;
        Set<String> ordered = new LinkedHashSet<>();
        if (currentProduct.getImagePath() != null && !currentProduct.getImagePath().isBlank()) {
            ordered.add(currentProduct.getImagePath());
        }
        for (ProductVariant v : currentVariants) {
            if (v.getImagePath() != null && !v.getImagePath().isBlank()) {
                ordered.add(v.getImagePath());
            }
        }
        int idx = 0;
        for (String p : ordered) {
            if (p.equals(path)) return idx;
            idx++;
        }
        return 0;
    }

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
        favoriteBtn.setIcon(LunenIcons.heart(18, isFavorited ? LunenTheme.DANGER : LunenTheme.TEXT_SECONDARY, isFavorited));
    }

    private void handleFavoriteToggle() {
    if (!ensureCustomerAction("Ürünleri favorilerinize eklemek için giriş yapmanız gerekiyor.")) return;
    User current = SessionManager.getInstance().getCurrentUser();
    if (current == null || currentProduct == null) return;
    isFavorited = favoriteDAO.toggleFavorite(current.getId(), currentProduct.getId());
    favoriteBtn.setIcon(LunenIcons.heart(18, isFavorited ? LunenTheme.DANGER : LunenTheme.TEXT_SECONDARY, isFavorited));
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
        starBadgeLabel.setIcon(LunenIcons.star(15, count > 0 ? LunenTheme.STAR_GOLD : LunenTheme.TEXT_MUTED, count > 0));
        reviewsHeadingLabel.setText("Değerlendirmeler ve Yorumlar (" + count + ")");

        // 1. Üst Yorum Yazma / Durum Kutusu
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

        // 2. Mevcut Yorum Kartları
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

        // Etkileşimli 1-5 Yıldız Seçici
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

    private JPanel createReviewInfoBanner(String message, java.awt.Color textColor) {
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
        verifiedTag.setFont(new java.awt.Font("Segoe UI", java.awt.Font.BOLD, 10));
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

        JLabel commentLbl = new JLabel("<html><body style='width:100%'>" + escapeHtml(review.getComment()) + "</body></html>");
        commentLbl.setFont(LunenTheme.FONT_BODY);
        commentLbl.setForeground(LunenTheme.TEXT_SECONDARY);

        card.add(top, BorderLayout.NORTH);
        card.add(commentLbl, BorderLayout.CENTER);
        return card;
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

    private static String escapeHtml(String s) {
        return s == null ? "" : s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    public LunenFooter getFooter() { return footer; }
    public void setOnBack(Runnable onBack) { this.onBack = onBack; }
    public void setOnCartCountChanged(IntConsumer onCartCountChanged) { this.onCartCountChanged = onCartCountChanged; }
    public void setOnFavoriteChanged(Runnable onFavoriteChanged) { this.onFavoriteChanged = onFavoriteChanged; }

    public void setBackButtonText(String text) {
    backBtn.setText(text != null && !text.isBlank() ? text : "Geri");
    }

   private boolean ensureCustomerAction(String loginPrompt) {
    com.lunen.security.SessionManager sm = com.lunen.security.SessionManager.getInstance();
    if (!sm.isLoggedIn()) {
        if (onAuthRequired != null) {
            onAuthRequired.accept(loginPrompt);
        }
        return false;
    }
    if (!sm.hasPermission(com.lunen.security.Permission.SHOP_AND_INTERACT)) {
        javax.swing.JOptionPane.showMessageDialog(
                this,
                "Bu işlem yalnızca müşteri hesaplarıyla yapılabilir."
        );
        return false;
    }
    return true;
}

public void setOnAuthRequired(java.util.function.Consumer<String> onAuthRequired) {
    this.onAuthRequired = onAuthRequired;
}
}
