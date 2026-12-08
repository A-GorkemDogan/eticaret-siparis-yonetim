package com.lunen.ui.customer;

import com.lunen.dao.CartDAO;
import com.lunen.model.CartItem;
import com.lunen.model.ProductVariant;
import com.lunen.model.User;
import com.lunen.patterns.builder.CustomPCBuilder;
import com.lunen.security.Permission;
import com.lunen.security.SessionManager;
import com.lunen.ui.theme.LunenComponents;
import com.lunen.ui.theme.LunenFooter;
import com.lunen.ui.theme.LunenSplitCapsule;
import com.lunen.ui.theme.LunenTheme;
import com.lunen.ui.theme.ResponsiveSplitPanel;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JSeparator;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

/**
 * Builder Tasarım Desenini (CustomPCBuilder) kullanan tek pencere içi "Kendi PC'ni Topla" ekranı (Taraf A).
 * 6 zorunlu bileşen (CPU, GPU, Anakart, RAM, SSD, Kasa & PSU) seçilir, anlık fiyat hesaplanır ve
 * tek paket (bundle_name) olarak CartDAO üzerinden sepete eklenir.
 */
public class CustomPCPanel extends JPanel {

    /**
     * Taraf B ProductDAO'yu eklediğinde PC bileşenlerini doğrudan ProductDAO'dan sağlamak için köprü arayüz.
     */
    @FunctionalInterface
    public interface PcPartsProvider {
        Map<String, List<ProductVariant>> loadPartsByType();
    }

    private static final double FREE_SHIPPING_THRESHOLD = 1500.0;

    private final CartDAO cartDAO;
    private final PcPartsProvider partsProvider;
    private final LunenComponents.ResponsivePageContainer page;
    private final LunenFooter footer = new LunenFooter();

    private CustomPCBuilder builder = new CustomPCBuilder();
    private Map<String, List<ProductVariant>> partsByType = new LinkedHashMap<>();
    private String editingBundleName; // Sepetten düzenleme için açıldıysa mevcut paket adı

    // Üst satır ve sol sütun: 6 bileşen bölümü
    private final JButton backBtn;
    private final JLabel pageTitleLabel;
    private final JPanel sectionsColumn;
    private final JLabel topProgressBadge;

    // Sağ sütun: Canlı özet
    private final JTextField bundleNameField;
    private final JLabel progressTextLabel;
    private final JProgressBar progressBar;
    private final JPanel summaryRowsPanel;
    private final JLabel missingHintLabel;
    private final JLabel shippingHintLabel;
    private final JLabel totalValueLabel;
    private final JLabel statusLabel;
    private final LunenSplitCapsule addToCartCapsule;

    private Runnable onBack;
    private Runnable onBundleSaved;
    private IntConsumer onCartCountChanged;
    private Consumer<String> onAuthRequired;

    public CustomPCPanel(CartDAO cartDAO, PcPartsProvider partsProvider) {
        super(new BorderLayout());
        this.cartDAO = cartDAO;
        this.partsProvider = partsProvider;
        setBackground(LunenTheme.BG_PAGE);

        page = new LunenComponents.ResponsivePageContainer(1280);

        // 1. Üst Geri Tuşu + Başlık + İlerleme Rozeti
        JPanel topHeader = new JPanel(new BorderLayout(12, 6));
        topHeader.setOpaque(false);

        backBtn = LunenComponents.createBackButton("Alışverişe Dön");
        backBtn.addActionListener(e -> {
            if (onBack != null) onBack.run();
        });
        JPanel backWrap = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        backWrap.setOpaque(false);
        backWrap.add(backBtn);

        JPanel titleBlock = new JPanel();
        titleBlock.setOpaque(false);
        titleBlock.setLayout(new BoxLayout(titleBlock, BoxLayout.Y_AXIS));

        pageTitleLabel = new JLabel("Kendi PC'ni Topla");
        pageTitleLabel.setFont(LunenTheme.FONT_H1);
        pageTitleLabel.setForeground(LunenTheme.TEXT_PRIMARY);
        pageTitleLabel.setAlignmentX(LEFT_ALIGNMENT);

        JLabel subtitleLbl = new JLabel("6 temel bileşeni özgürce seç, anlık fiyatla kendi oyun sistemini oluştur.");
        subtitleLbl.setFont(LunenTheme.FONT_BODY);
        subtitleLbl.setForeground(LunenTheme.TEXT_SECONDARY);
        subtitleLbl.setAlignmentX(LEFT_ALIGNMENT);

        titleBlock.add(pageTitleLabel);
        titleBlock.add(Box.createVerticalStrut(4));
        titleBlock.add(subtitleLbl);

        topProgressBadge = new JLabel("0 / 6 Bileşen Seçildi");
        topProgressBadge.setFont(LunenTheme.FONT_SMALL_BOLD);
        topProgressBadge.setForeground(LunenTheme.ACCENT);
        topProgressBadge.setBackground(new Color(0xF3, 0xF0, 0xFF));
        topProgressBadge.setOpaque(true);
        topProgressBadge.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(0xDD, 0xD6, 0xFE)),
                BorderFactory.createEmptyBorder(6, 12, 6, 12)
        ));
        JPanel badgeWrap = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 8));
        badgeWrap.setOpaque(false);
        badgeWrap.add(topProgressBadge);

        topHeader.add(backWrap, BorderLayout.NORTH);
        topHeader.add(titleBlock, BorderLayout.WEST);
        topHeader.add(badgeWrap, BorderLayout.EAST);
        page.addSection(topHeader, 18);

        // 2. Sol Sütun: 6 Adımlı Parça Seçim Alanı
        sectionsColumn = new JPanel();
        sectionsColumn.setOpaque(false);
        sectionsColumn.setLayout(new BoxLayout(sectionsColumn, BoxLayout.Y_AXIS));

        // 3. Sağ Sütun: Canlı Sistem Özeti Kartı
        JPanel summaryCard = LunenComponents.createCardPanel(new GridBagLayout(), 22);
        int r = 0;

        JLabel summaryTitle = new JLabel("Sistem Özeti");
        summaryTitle.setFont(LunenTheme.FONT_H2);
        summaryTitle.setForeground(LunenTheme.TEXT_PRIMARY);
        addSummaryRow(summaryCard, summaryTitle, r++, 0, 12);

        JLabel nameLbl = new JLabel("Sistem / Paket Adı");
        nameLbl.setFont(LunenTheme.FONT_SMALL_BOLD);
        nameLbl.setForeground(LunenTheme.TEXT_PRIMARY);
        addSummaryRow(summaryCard, nameLbl, r++, 0, 5);

        bundleNameField = LunenComponents.createTextField("Ör. Özel PC — Oyun Sistemi");
        bundleNameField.setText("Özel PC");
        bundleNameField.setPreferredSize(new Dimension(120, 36));
        bundleNameField.setMinimumSize(new Dimension(100, 36));
        addSummaryRow(summaryCard, bundleNameField, r++, 0, 14);

        progressTextLabel = new JLabel("Seçim İlerlemesi: 0 / 6");
        progressTextLabel.setFont(LunenTheme.FONT_SMALL_BOLD);
        progressTextLabel.setForeground(LunenTheme.TEXT_SECONDARY);
        addSummaryRow(summaryCard, progressTextLabel, r++, 0, 6);

        progressBar = new JProgressBar(0, CustomPCBuilder.REQUIRED_PARTS.size());
        progressBar.setValue(0);
        progressBar.setPreferredSize(new Dimension(100, 8));
        progressBar.setMinimumSize(new Dimension(100, 8));
        progressBar.setForeground(LunenTheme.ACCENT);
        progressBar.setBackground(LunenTheme.BG_SUBTLE);
        progressBar.setBorderPainted(false);
        addSummaryRow(summaryCard, progressBar, r++, 0, 14);

        summaryRowsPanel = new JPanel();
        summaryRowsPanel.setOpaque(false);
        summaryRowsPanel.setLayout(new BoxLayout(summaryRowsPanel, BoxLayout.Y_AXIS));
        addSummaryRow(summaryCard, summaryRowsPanel, r++, 0, 12);

        missingHintLabel = new JLabel(" ");
        missingHintLabel.setFont(LunenTheme.FONT_SMALL);
        missingHintLabel.setForeground(LunenTheme.WARNING);
        addSummaryRow(summaryCard, missingHintLabel, r++, 0, 10);

        JSeparator sep = new JSeparator();
        sep.setForeground(LunenTheme.BORDER);
        addSummaryRow(summaryCard, sep, r++, 0, 12);

        shippingHintLabel = new JLabel("1.500 TL üzeri sistemlerde kargo ücretsizdir.");
        shippingHintLabel.setFont(LunenTheme.FONT_SMALL_BOLD);
        shippingHintLabel.setForeground(LunenTheme.TEXT_MUTED);
        addSummaryRow(summaryCard, shippingHintLabel, r++, 0, 8);

        JPanel totalRow = new JPanel(new BorderLayout());
        totalRow.setOpaque(false);
        JLabel totalCaption = new JLabel("Toplam Sistem Tutarı");
        totalCaption.setFont(LunenTheme.FONT_H3);
        totalCaption.setForeground(LunenTheme.TEXT_PRIMARY);
        totalValueLabel = new JLabel("0,00 TL", SwingConstants.RIGHT);
        totalValueLabel.setFont(LunenTheme.FONT_H2);
        totalValueLabel.setForeground(LunenTheme.PRIMARY);
        totalRow.add(totalCaption, BorderLayout.WEST);
        totalRow.add(totalValueLabel, BorderLayout.EAST);
        addSummaryRow(summaryCard, totalRow, r++, 0, 12);

        statusLabel = new JLabel(" ");
        statusLabel.setFont(LunenTheme.FONT_SMALL_BOLD);
        statusLabel.setForeground(LunenTheme.DANGER);
        addSummaryRow(summaryCard, statusLabel, r++, 0, 10);

        addToCartCapsule = new LunenSplitCapsule("0,00 TL", "Sistemi Sepete Ekle", 0.42, 320, 500, 46, 16);
        addToCartCapsule.setOnClick(this::handleAddBuildToCart);
        addSummaryRow(summaryCard, addToCartCapsule, r++, 0, 10);

        JButton resetBtn = LunenComponents.createSecondaryButton("Seçimleri Sıfırla");
        resetBtn.setPreferredSize(new Dimension(120, 38));
        resetBtn.setMinimumSize(new Dimension(100, 38));
        resetBtn.addActionListener(e -> resetSelections());
        addSummaryRow(summaryCard, resetBtn, r, 0, 0);

        // Sağ kartı üste yasla ki sol sütun uzun olsa bile özet kartı gereksiz dikey esnemesin
        JPanel rightAlignWrap = new JPanel(new BorderLayout());
        rightAlignWrap.setOpaque(false);
        rightAlignWrap.add(summaryCard, BorderLayout.NORTH);

        ResponsiveSplitPanel split = new ResponsiveSplitPanel(sectionsColumn, rightAlignWrap, 0.64, 0.36, 900, 22);
        page.addSection(split, 28);

        page.setFooter(footer);
        add(LunenComponents.createCleanScrollPane(page), BorderLayout.CENTER);
    }

    /**
     * Ekran açıldığında PC bileşenlerini sağlayıcıdan tazeler; mevcut seçimleri korur (ör. misafir giriş yapıp dönünce).
     */
    public void refreshData() {
        partsByType = partsProvider != null ? partsProvider.loadPartsByType() : Collections.emptyMap();
        rebuildComponentSections();
        updateSummary();
    }

    /** Yeni bir toplama PC oluşturmak için (üst menü / banner'dan açıldığında) hazırlık yapar. */
    public void prepareForCreate() {
        if (editingBundleName != null) {
            editingBundleName = null;
            builder = new CustomPCBuilder();
            bundleNameField.setText("Özel PC");
        }
        backBtn.setText("Alışverişe Dön");
        pageTitleLabel.setText("Kendi PC'ni Topla");
        addToCartCapsule.setRightText("Sistemi Sepete Ekle");
        showStatus(" ", false);
        refreshData();
    }

    /**
     * Sepetteki mevcut bir toplama PC'yi tüm seçili parçaları ve adetleriyle düzenleme modunda açar.
     */
    public void loadBundleForEdit(String bundleName, List<CartItem> bundleItems) {
        this.editingBundleName = bundleName;
        this.partsByType = partsProvider != null ? partsProvider.loadPartsByType() : Collections.emptyMap();
        this.builder = new CustomPCBuilder();
        this.builder.setBundleName(bundleName);
        bundleNameField.setText(bundleName != null && !bundleName.isBlank() ? bundleName : "Özel PC");

        if (bundleItems != null) {
            for (CartItem item : bundleItems) {
                ProductVariant matched = findVariantById(item.getPcPartType(), item.getVariantId());
                if (matched == null) continue;
                String partType = item.getPcPartType() != null ? item.getPcPartType() : findPartTypeForVariant(matched.getId());
                if (partType == null) continue;
                switch (partType) {
                    case CustomPCBuilder.PART_CPU -> builder.setCpu(matched);
                    case CustomPCBuilder.PART_GPU -> builder.setGpu(matched);
                    case CustomPCBuilder.PART_MOTHERBOARD -> builder.setMotherboard(matched);
                    case CustomPCBuilder.PART_RAM -> builder.setRam(matched, Math.max(1, item.getQuantity()));
                    case CustomPCBuilder.PART_SSD -> builder.setSsd(matched, Math.max(1, item.getQuantity()));
                    case CustomPCBuilder.PART_CASE_PSU -> builder.setCasePsu(matched);
                    default -> {
                    }
                }
            }
        }

        backBtn.setText("Sepete Dön");
        pageTitleLabel.setText("Toplama PC Düzenle");
        addToCartCapsule.setRightText("Sistemi Güncelle");
        showStatus(" ", false);
        rebuildComponentSections();
        updateSummary();
    }

    private ProductVariant findVariantById(String hintedPartType, int variantId) {
        if (hintedPartType != null && partsByType.containsKey(hintedPartType)) {
            for (ProductVariant v : partsByType.get(hintedPartType)) {
                if (v.getId() == variantId) return v;
            }
        }
        for (List<ProductVariant> list : partsByType.values()) {
            for (ProductVariant v : list) {
                if (v.getId() == variantId) return v;
            }
        }
        return null;
    }

    private String findPartTypeForVariant(int variantId) {
        for (Map.Entry<String, List<ProductVariant>> entry : partsByType.entrySet()) {
            for (ProductVariant v : entry.getValue()) {
                if (v.getId() == variantId) return entry.getKey();
            }
        }
        return null;
    }

    private void resetSelections() {
        builder = new CustomPCBuilder();
        if (editingBundleName == null) {
            bundleNameField.setText("Özel PC");
        }
        showStatus(" ", false);
        rebuildComponentSections();
        updateSummary();
    }

    private void rebuildComponentSections() {
        sectionsColumn.removeAll();

        addPartSection(1, CustomPCBuilder.PART_CPU, "İşlemci (CPU)",
                "Sistemin çekirdek performansı için işlemci seçin.", false);
        addPartSection(2, CustomPCBuilder.PART_GPU, "Ekran Kartı (GPU)",
                "Yüksek FPS ve akıcı görüntü için grafik kartı seçin.", false);
        addPartSection(3, CustomPCBuilder.PART_MOTHERBOARD, "Anakart",
                "AM5 platformuyla tam uyumlu anakart seçin.", false);
        addPartSection(4, CustomPCBuilder.PART_RAM, "Bellek (RAM)",
                "DDR5 bellek modülünü ve adedini (1x / 2x / 4x) seçin.", true);
        addPartSection(5, CustomPCBuilder.PART_SSD, "Depolama (SSD)",
                "Yüksek hızlı NVMe M.2 depolama ve adedini (1x / 2x) seçin.", true);
        addPartSection(6, CustomPCBuilder.PART_CASE_PSU, "Kasa & Güç Kaynağı (PSU)",
                "Yüksek hava akışlı kasa ve 80+ Gold güç kaynağını seçin.", false);

        sectionsColumn.revalidate();
        sectionsColumn.repaint();
        page.revalidate();
        page.repaint();
    }

    private void addPartSection(int stepNumber, String partType, String title, String subtitle, boolean allowQuantity) {
        JPanel card = LunenComponents.createCardPanel(new BorderLayout(0, 12), 18);
        card.setAlignmentX(LEFT_ALIGNMENT);

        ProductVariant selected = getSelectedVariant(partType);

        // Kart Üst Satırı: Adım Rozeti + Başlık + Adet Seçici (RAM/SSD) + Durum Rozeti
        JPanel header = new JPanel(new BorderLayout(10, 4));
        header.setOpaque(false);

        JPanel leftTitle = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        leftTitle.setOpaque(false);

        JLabel stepBadge = new JLabel(String.valueOf(stepNumber), SwingConstants.CENTER);
        stepBadge.setFont(LunenTheme.FONT_SMALL_BOLD);
        stepBadge.setForeground(Color.WHITE);
        stepBadge.setBackground(selected != null ? LunenTheme.SUCCESS : LunenTheme.PRIMARY);
        stepBadge.setOpaque(true);
        stepBadge.setPreferredSize(new Dimension(24, 24));

        JPanel titleTexts = new JPanel();
        titleTexts.setOpaque(false);
        titleTexts.setLayout(new BoxLayout(titleTexts, BoxLayout.Y_AXIS));

        JLabel titleLbl = new JLabel(title);
        titleLbl.setFont(LunenTheme.FONT_H3);
        titleLbl.setForeground(LunenTheme.TEXT_PRIMARY);
        titleLbl.setAlignmentX(LEFT_ALIGNMENT);

        JLabel subLbl = new JLabel(subtitle);
        subLbl.setFont(LunenTheme.FONT_SMALL);
        subLbl.setForeground(LunenTheme.TEXT_SECONDARY);
        subLbl.setAlignmentX(LEFT_ALIGNMENT);

        titleTexts.add(titleLbl);
        titleTexts.add(subLbl);

        leftTitle.add(stepBadge);
        leftTitle.add(titleTexts);

        JPanel rightControls = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 2));
        rightControls.setOpaque(false);

        if (allowQuantity) {
            JLabel qtyLbl = new JLabel("Adet:");
            qtyLbl.setFont(LunenTheme.FONT_SMALL_BOLD);
            qtyLbl.setForeground(LunenTheme.TEXT_SECONDARY);

            Integer[] options = CustomPCBuilder.PART_RAM.equals(partType)
                    ? new Integer[]{1, 2, 4}
                    : new Integer[]{1, 2};
            JComboBox<Integer> qtyCombo = new JComboBox<>(options);
            qtyCombo.setFont(LunenTheme.FONT_SMALL_BOLD);
            qtyCombo.setPreferredSize(new Dimension(62, 28));
            int currentQty = CustomPCBuilder.PART_RAM.equals(partType)
                    ? builder.getRamQuantity()
                    : builder.getSsdQuantity();
            qtyCombo.setSelectedItem(currentQty);
            qtyCombo.addActionListener(e -> {
                Integer chosen = (Integer) qtyCombo.getSelectedItem();
                if (chosen == null) return;
                if (CustomPCBuilder.PART_RAM.equals(partType)) {
                    builder.setRam(builder.getRam(), chosen);
                } else {
                    builder.setSsd(builder.getSsd(), chosen);
                }
                showStatus(" ", false);
                updateSummary();
            });
            rightControls.add(qtyLbl);
            rightControls.add(qtyCombo);
        }

        JLabel stateBadge = new JLabel(selected != null ? "Seçildi" : "Zorunlu");
        stateBadge.setFont(LunenTheme.FONT_SMALL_BOLD);
        stateBadge.setOpaque(true);
        stateBadge.setBorder(BorderFactory.createEmptyBorder(4, 10, 4, 10));
        if (selected != null) {
            stateBadge.setBackground(LunenTheme.SUCCESS_SOFT);
            stateBadge.setForeground(LunenTheme.SUCCESS);
        } else {
            stateBadge.setBackground(LunenTheme.BG_SUBTLE);
            stateBadge.setForeground(LunenTheme.TEXT_MUTED);
        }
        rightControls.add(stateBadge);

        header.add(leftTitle, BorderLayout.WEST);
        header.add(rightControls, BorderLayout.EAST);

        // Parça Seçenek Kartları (2 sütunlu temiz ızgara)
        List<ProductVariant> variants = partsByType.getOrDefault(partType, Collections.emptyList());
        JPanel optionsGrid;
        if (variants.isEmpty()) {
            optionsGrid = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 8));
            optionsGrid.setOpaque(false);
            JLabel emptyLbl = new JLabel("Bu kategori için aktif bileşen bulunamadı.");
            emptyLbl.setFont(LunenTheme.FONT_BODY);
            emptyLbl.setForeground(LunenTheme.TEXT_MUTED);
            optionsGrid.add(emptyLbl);
        } else {
            optionsGrid = new JPanel(new GridLayout(0, 2, 12, 12));
            optionsGrid.setOpaque(false);
            for (ProductVariant variant : variants) {
                boolean isSelected = selected != null && selected.getId() == variant.getId();
                optionsGrid.add(createOptionTile(partType, variant, isSelected));
            }
        }

        card.add(header, BorderLayout.NORTH);
        card.add(optionsGrid, BorderLayout.CENTER);

        sectionsColumn.add(card);
        sectionsColumn.add(Box.createVerticalStrut(14));
    }

    private JPanel createOptionTile(String partType, ProductVariant variant, boolean selected) {
        boolean outOfStock = !variant.isActive() || variant.isOutOfStock();

        Color fillColor = outOfStock
                ? LunenTheme.BG_SUBTLE
                : (selected ? new Color(0xF5, 0xF3, 0xFF) : LunenTheme.BG_CARD);
        Color borderColor = outOfStock
                ? LunenTheme.BORDER
                : (selected ? LunenTheme.ACCENT : LunenTheme.BORDER_STRONG);

        LunenComponents.RoundedPanel tile = new LunenComponents.RoundedPanel(
                new BorderLayout(10, 6), 12, fillColor, borderColor
        );
        tile.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
        tile.setPreferredSize(new Dimension(240, 96));

        JLabel thumb = LunenComponents.createProductImageBox(
                variant.getImagePath(),
                shortPartCode(partType),
                56, 56
        );
        thumb.setPreferredSize(new Dimension(56, 56));

        JPanel infoCol = new JPanel(new BorderLayout(0, 4));
        infoCol.setOpaque(false);

        String displayTitle = (variant.getProductName() != null && !variant.getProductName().isBlank())
                ? variant.getProductName()
                : variant.getDisplayName();
        JLabel nameLbl = new JLabel("<html><body style='width:185px'>" + escapeHtml(displayTitle) + "</body></html>");
        nameLbl.setFont(LunenTheme.FONT_SMALL_BOLD);
        nameLbl.setForeground(outOfStock ? LunenTheme.TEXT_MUTED : LunenTheme.TEXT_PRIMARY);

        JPanel bottomMeta = new JPanel(new BorderLayout(6, 0));
        bottomMeta.setOpaque(false);

        JLabel priceLbl = new JLabel(LunenTheme.formatPrice(variant.getPrice()));
        priceLbl.setFont(LunenTheme.FONT_BODY_BOLD);
        priceLbl.setForeground(selected ? LunenTheme.ACCENT : LunenTheme.PRIMARY);

        JLabel stockLbl = new JLabel();
        stockLbl.setFont(new Font("Segoe UI", Font.BOLD, 11));
        if (outOfStock) {
            stockLbl.setText("Stokta Yok");
            stockLbl.setForeground(LunenTheme.TEXT_MUTED);
        } else if (variant.isLowStock()) {
            stockLbl.setText("Son " + variant.getStock() + " adet");
            stockLbl.setForeground(LunenTheme.DANGER);
        } else {
            stockLbl.setText("Stokta (" + variant.getStock() + ")");
            stockLbl.setForeground(LunenTheme.SUCCESS);
        }

        bottomMeta.add(priceLbl, BorderLayout.WEST);
        bottomMeta.add(stockLbl, BorderLayout.EAST);

        infoCol.add(nameLbl, BorderLayout.CENTER);
        infoCol.add(bottomMeta, BorderLayout.SOUTH);

        tile.add(thumb, BorderLayout.WEST);
        tile.add(infoCol, BorderLayout.CENTER);

        if (!outOfStock) {
            tile.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            MouseAdapter clicker = new MouseAdapter() {
                @Override
                public void mouseEntered(MouseEvent e) {
                    if (!selected) {
                        tile.setBorderColor(LunenTheme.PRIMARY);
                        tile.setFillColor(LunenTheme.BG_PAGE);
                    }
                }

                @Override
                public void mouseExited(MouseEvent e) {
                    if (!selected) {
                        tile.setBorderColor(LunenTheme.BORDER_STRONG);
                        tile.setFillColor(LunenTheme.BG_CARD);
                    }
                }

                @Override
                public void mouseClicked(MouseEvent e) {
                    // Zaten seçiliyse seçimi kaldır, değilse seç
                    ProductVariant next = selected ? null : variant;
                    applySelection(partType, next);
                    showStatus(" ", false);
                    rebuildComponentSections();
                    updateSummary();
                }
            };
            tile.addMouseListener(clicker);
            thumb.addMouseListener(clicker);
            nameLbl.addMouseListener(clicker);
            priceLbl.addMouseListener(clicker);
            stockLbl.addMouseListener(clicker);
        }

        return tile;
    }

    private void applySelection(String partType, ProductVariant variant) {
        switch (partType) {
            case CustomPCBuilder.PART_CPU -> builder.setCpu(variant);
            case CustomPCBuilder.PART_GPU -> builder.setGpu(variant);
            case CustomPCBuilder.PART_MOTHERBOARD -> builder.setMotherboard(variant);
            case CustomPCBuilder.PART_RAM -> builder.setRam(variant, builder.getRamQuantity());
            case CustomPCBuilder.PART_SSD -> builder.setSsd(variant, builder.getSsdQuantity());
            case CustomPCBuilder.PART_CASE_PSU -> builder.setCasePsu(variant);
            default -> {
            }
        }
    }

    private ProductVariant getSelectedVariant(String partType) {
        return switch (partType) {
            case CustomPCBuilder.PART_CPU -> builder.getCpu();
            case CustomPCBuilder.PART_GPU -> builder.getGpu();
            case CustomPCBuilder.PART_MOTHERBOARD -> builder.getMotherboard();
            case CustomPCBuilder.PART_RAM -> builder.getRam();
            case CustomPCBuilder.PART_SSD -> builder.getSsd();
            case CustomPCBuilder.PART_CASE_PSU -> builder.getCasePsu();
            default -> null;
        };
    }

    private void updateSummary() {
        int count = builder.getSelectedCategoryCount();
        int required = CustomPCBuilder.REQUIRED_PARTS.size();
        boolean complete = builder.isComplete();

        topProgressBadge.setText(complete ? "6 / 6 Sistem Hazır!" : count + " / " + required + " Bileşen Seçildi");
        if (complete) {
            topProgressBadge.setForeground(LunenTheme.SUCCESS);
            topProgressBadge.setBackground(LunenTheme.SUCCESS_SOFT);
            topProgressBadge.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(new Color(0xA7, 0xF3, 0xD0)),
                    BorderFactory.createEmptyBorder(6, 12, 6, 12)
            ));
        } else {
            topProgressBadge.setForeground(LunenTheme.ACCENT);
            topProgressBadge.setBackground(new Color(0xF3, 0xF0, 0xFF));
            topProgressBadge.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(new Color(0xDD, 0xD6, 0xFE)),
                    BorderFactory.createEmptyBorder(6, 12, 6, 12)
            ));
        }

        progressTextLabel.setText("Seçim İlerlemesi: " + count + " / " + required);
        progressBar.setValue(count);
        progressBar.setForeground(complete ? LunenTheme.SUCCESS : LunenTheme.ACCENT);

        summaryRowsPanel.removeAll();
        addSummaryLine("İşlemci", builder.getCpu(), 1);
        addSummaryLine("Ekran Kartı", builder.getGpu(), 1);
        addSummaryLine("Anakart", builder.getMotherboard(), 1);
        addSummaryLine("RAM", builder.getRam(), builder.getRamQuantity());
        addSummaryLine("SSD", builder.getSsd(), builder.getSsdQuantity());
        addSummaryLine("Kasa & PSU", builder.getCasePsu(), 1);
        summaryRowsPanel.revalidate();
        summaryRowsPanel.repaint();

        List<String> missing = builder.getMissingPartLabels();
        if (missing.isEmpty()) {
            missingHintLabel.setText("<html><body style='width:290px'>Tüm zorunlu bileşenler seçildi. Sepete eklemeye hazır!</body></html>");
            missingHintLabel.setForeground(LunenTheme.SUCCESS);
        } else {
            missingHintLabel.setText("<html><body style='width:290px'>Eksik bileşenler: " + escapeHtml(String.join(", ", missing)) + "</body></html>");
            missingHintLabel.setForeground(LunenTheme.WARNING);
        }

        double total = builder.calculateCurrentTotal();
        String formattedTotal = LunenTheme.formatPrice(total);
        totalValueLabel.setText(formattedTotal);
        addToCartCapsule.setLeftText(formattedTotal);

        if (total >= FREE_SHIPPING_THRESHOLD) {
            shippingHintLabel.setText("Ücretsiz Kargo avantajı bu sistemde geçerlidir.");
            shippingHintLabel.setForeground(LunenTheme.SUCCESS);
        } else {
            shippingHintLabel.setText("1.500 TL üzeri sistemlerde kargo ücretsizdir.");
            shippingHintLabel.setForeground(LunenTheme.TEXT_MUTED);
        }
    }

    private void addSummaryLine(String slotLabel, ProductVariant variant, int qty) {
        JPanel row = new JPanel(new BorderLayout(8, 0));
        row.setOpaque(false);
        row.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, LunenTheme.BORDER),
                BorderFactory.createEmptyBorder(7, 0, 7, 0)
        ));
        row.setAlignmentX(LEFT_ALIGNMENT);

        JPanel left = new JPanel();
        left.setOpaque(false);
        left.setLayout(new BoxLayout(left, BoxLayout.Y_AXIS));

        JLabel slotLbl = new JLabel(slotLabel);
        slotLbl.setFont(new Font("Segoe UI", Font.BOLD, 11));
        slotLbl.setForeground(LunenTheme.TEXT_MUTED);
        slotLbl.setAlignmentX(LEFT_ALIGNMENT);

        JLabel valLbl = new JLabel();
        valLbl.setFont(LunenTheme.FONT_SMALL_BOLD);
        valLbl.setAlignmentX(LEFT_ALIGNMENT);

        JLabel priceLbl = new JLabel("", SwingConstants.RIGHT);
        priceLbl.setFont(LunenTheme.FONT_SMALL_BOLD);

        if (variant != null) {
            String name = variant.getProductName() != null ? variant.getProductName() : variant.getDisplayName();
            String prefix = qty > 1 ? qty + "x " : "";
            valLbl.setText(prefix + name);
            valLbl.setForeground(LunenTheme.TEXT_PRIMARY);
            priceLbl.setText(LunenTheme.formatPrice(variant.getPrice() * qty));
            priceLbl.setForeground(LunenTheme.PRIMARY);
        } else {
            valLbl.setText("Seçilmedi");
            valLbl.setForeground(LunenTheme.TEXT_MUTED);
            priceLbl.setText("—");
            priceLbl.setForeground(LunenTheme.TEXT_MUTED);
        }

        left.add(slotLbl);
        left.add(valLbl);

        row.add(left, BorderLayout.CENTER);
        row.add(priceLbl, BorderLayout.EAST);
        summaryRowsPanel.add(row);
    }

    private void handleAddBuildToCart() {
        showStatus(" ", false);
        builder.setBundleName(bundleNameField.getText());

        // 1. Önce CustomPCBuilder ile 6 bileşen ve stok doğrulamasını çalıştır
        CustomPCBuilder.CustomPCBuild build;
        try {
            build = builder.build();
        } catch (IllegalStateException ex) {
            showStatus(ex.getMessage(), true);
            return;
        }

        // 2. Misafir oturumuysa güvenli yönlendirme akışı (seçimler korunur)
        SessionManager sm = SessionManager.getInstance();
        if (!sm.isLoggedIn()) {
            if (onAuthRequired != null) {
                onAuthRequired.accept("Topladığınız özel PC sistemini sepete eklemek için giriş yapmanız gerekiyor.");
            }
            return;
        }
        if (!sm.hasPermission(Permission.SHOP_AND_INTERACT)) {
            showStatus("Sepet işlemleri yalnızca müşteri hesaplarına açıktır.", true);
            return;
        }

        User user = sm.getCurrentUser();
        try {
            if (editingBundleName != null) {
                cartDAO.saveBundle(user.getId(), editingBundleName, build.getBundleName(), build.getPartList());
            } else {
                String uniqueName = cartDAO.resolveUniqueBundleName(user.getId(), build.getBundleName());
                cartDAO.saveBundle(user.getId(), null, uniqueName, build.getPartList());
            }

            if (onCartCountChanged != null) {
                onCartCountChanged.accept(cartDAO.getTotalItemCount(user.getId()));
            }

            // Bir sonraki toplama için formu temizle ve doğrudan sepete yönlendir
            editingBundleName = null;
            builder = new CustomPCBuilder();
            bundleNameField.setText("Özel PC");
            backBtn.setText("Alışverişe Dön");
            pageTitleLabel.setText("Kendi PC'ni Topla");
            addToCartCapsule.setRightText("Sistemi Sepete Ekle");
            showStatus(" ", false);

            if (onBundleSaved != null) {
                onBundleSaved.run();
            }
        } catch (Exception ex) {
            showStatus(ex.getMessage() != null ? ex.getMessage() : "Sistem sepete eklenemedi.", true);
        }
    }

    private void showStatus(String msg, boolean error) {
        statusLabel.setForeground(error ? LunenTheme.DANGER : LunenTheme.SUCCESS);
        statusLabel.setText(msg != null && !msg.isBlank()
                ? "<html><body style='width:290px'>" + escapeHtml(msg) + "</body></html>"
                : " ");
    }

    private static String shortPartCode(String partType) {
        if (partType == null) return "PC";
        return switch (partType) {
            case CustomPCBuilder.PART_MOTHERBOARD -> "MB";
            case CustomPCBuilder.PART_CASE_PSU -> "KASA";
            default -> partType;
        };
    }

    private void addSummaryRow(JPanel parent, java.awt.Component comp, int row, int topGap, int bottomGap) {
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridx = 0;
        gbc.gridy = row;
        gbc.weightx = 1.0;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.anchor = GridBagConstraints.NORTHWEST;
        gbc.insets = new Insets(topGap, 0, bottomGap, 0);
        parent.add(comp, gbc);
    }

    private static String escapeHtml(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    public LunenFooter getFooter() {
        return footer;
    }

    public void setOnBack(Runnable onBack) {
        this.onBack = onBack;
    }

    public void setOnBundleSaved(Runnable onBundleSaved) {
        this.onBundleSaved = onBundleSaved;
    }

    public void setOnCartCountChanged(IntConsumer onCartCountChanged) {
        this.onCartCountChanged = onCartCountChanged;
    }

    public void setOnAuthRequired(Consumer<String> onAuthRequired) {
        this.onAuthRequired = onAuthRequired;
    }
}
