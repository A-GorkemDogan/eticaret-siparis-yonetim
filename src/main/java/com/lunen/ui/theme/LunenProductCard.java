package com.lunen.ui.theme;

import com.lunen.model.Product;

import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import java.awt.BorderLayout;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/**
 * Çizime uygun ortak LUNEN ürün kartı:
 * - Sağ üstte favori kalbi, sol üstte opsiyonel kritik stok rozeti (<10)
 * - Görsel sol altta yıldız puanı
 * - İnce ayraç altında marka, ürün adı ve fiyat
 */
public class LunenProductCard extends LunenComponents.RoundedPanel {

    private boolean favorited;

    public LunenProductCard(Product product, boolean initialFav, Integer lowStockCount,
                            Consumer<Product> onCardClick, BiConsumer<Product, Boolean> onFavToggle) {
        super(new BorderLayout(), LunenTheme.RADIUS_MD, LunenTheme.BG_CARD, LunenTheme.BORDER);
        this.favorited = initialFav;

        setPreferredSize(new Dimension(228, 314));
        setMinimumSize(new Dimension(228, 314));
        setMaximumSize(new Dimension(228, 314));
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

        // 1. Üst Görsel Alanı
        JPanel imageArea = new JPanel(new BorderLayout());
        imageArea.setBackground(LunenTheme.BG_SUBTLE);
        imageArea.setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));
        imageArea.setPreferredSize(new Dimension(226, 202));

        // Sol üst: Kritik stok etiketi (varsa) | Sağ üst: Kalp ikonu
        JPanel topOverlay = new JPanel(new BorderLayout());
        topOverlay.setOpaque(false);

        if (lowStockCount != null && lowStockCount == 0) {
            JLabel soldOutPill = new JLabel("Tükendi");
            soldOutPill.setFont(LunenTheme.FONT_SMALL_BOLD);
            soldOutPill.setForeground(java.awt.Color.WHITE);
            soldOutPill.setBackground(LunenTheme.PRIMARY);
            soldOutPill.setOpaque(true);
            soldOutPill.setBorder(BorderFactory.createEmptyBorder(2, 8, 2, 8));
            topOverlay.add(soldOutPill, BorderLayout.WEST);
        } else if (lowStockCount != null && lowStockCount > 0 && lowStockCount < 10) {
            JLabel stockPill = new JLabel("Son " + lowStockCount);
            stockPill.setFont(LunenTheme.FONT_SMALL_BOLD);
            stockPill.setForeground(LunenTheme.DANGER);
            stockPill.setBackground(LunenTheme.DANGER_SOFT);
            stockPill.setOpaque(true);
            stockPill.setBorder(BorderFactory.createEmptyBorder(2, 8, 2, 8));
            topOverlay.add(stockPill, BorderLayout.WEST);
        }

        JButton heartBtn = new JButton(heartIcon(favorited));
        heartBtn.setContentAreaFilled(false);
        heartBtn.setBorderPainted(false);
        heartBtn.setFocusPainted(false);
        heartBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        heartBtn.addActionListener(e -> {
            favorited = !favorited;
            heartBtn.setIcon(heartIcon(favorited));
            if (onFavToggle != null) {
                onFavToggle.accept(product, favorited);
            }
        });
        topOverlay.add(heartBtn, BorderLayout.EAST);

        // Orta görsel (varsa yükler, yoksa sade yer tutucu)
        JLabel imgLabel = new JLabel("", SwingConstants.CENTER);
        imgLabel.setFont(LunenTheme.FONT_SMALL);
        imgLabel.setForeground(LunenTheme.TEXT_MUTED);
        LunenComponents.setScaledImage(imgLabel, product.getImagePath(), product.getName(), 196, 134);

        // Sol alt: Yıldız puanı
        JPanel bottomOverlay = new JPanel(new BorderLayout());
        bottomOverlay.setOpaque(false);
        bottomOverlay.add(
                LunenComponents.createStarRatingLabel(product.getAverageRating(), product.getReviewCount()),
                BorderLayout.WEST
        );

        imageArea.add(topOverlay, BorderLayout.NORTH);
        imageArea.add(imgLabel, BorderLayout.CENTER);
        imageArea.add(bottomOverlay, BorderLayout.SOUTH);

        // 2. Alt Bilgi Alanı (Ayraç + Marka + Ad + Fiyat)
        JPanel infoPanel = new JPanel();
        infoPanel.setOpaque(false);
        infoPanel.setLayout(new BoxLayout(infoPanel, BoxLayout.Y_AXIS));
        infoPanel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, LunenTheme.BORDER),
                BorderFactory.createEmptyBorder(10, 14, 12, 14)
        ));

        JLabel brandLbl = new JLabel(product.getBrand() != null ? product.getBrand().toUpperCase() : "LUNEN");
        brandLbl.setFont(new java.awt.Font("Segoe UI", java.awt.Font.BOLD, 10));
        brandLbl.setForeground(LunenTheme.TEXT_MUTED);
        brandLbl.setAlignmentX(LEFT_ALIGNMENT);

        JLabel nameLbl = new JLabel(product.getName());
        nameLbl.setFont(LunenTheme.FONT_BODY_BOLD);
        nameLbl.setForeground(LunenTheme.TEXT_PRIMARY);
        nameLbl.setBorder(BorderFactory.createEmptyBorder(2, 0, 6, 0));
        nameLbl.setAlignmentX(LEFT_ALIGNMENT);

        JLabel priceLbl = new JLabel(LunenTheme.formatPrice(product.getMinPrice()));
        priceLbl.setFont(LunenTheme.FONT_PRICE);
        priceLbl.setForeground(LunenTheme.PRIMARY);
        priceLbl.setAlignmentX(LEFT_ALIGNMENT);

        infoPanel.add(brandLbl);
        infoPanel.add(nameLbl);
        infoPanel.add(priceLbl);

        add(imageArea, BorderLayout.CENTER);
        add(infoPanel, BorderLayout.SOUTH);

        // Hover kenarlık vurgusu + karta tıklama olayı
        MouseAdapter cardListener = new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                setBorderColor(LunenTheme.PRIMARY);
            }
            @Override
            public void mouseExited(MouseEvent e) {
                setBorderColor(LunenTheme.BORDER);
            }
            @Override
            public void mouseClicked(MouseEvent e) {
                if (onCardClick != null) {
                    onCardClick.accept(product);
                }
            }
        };
        addMouseListener(cardListener);
        imageArea.addMouseListener(cardListener);
        imgLabel.addMouseListener(cardListener);
        infoPanel.addMouseListener(cardListener);
        nameLbl.addMouseListener(cardListener);
        priceLbl.addMouseListener(cardListener);
    }

    private static javax.swing.Icon heartIcon(boolean active) {
        return LunenIcons.heart(16, active ? LunenTheme.DANGER : LunenTheme.TEXT_SECONDARY, active);
    }
}