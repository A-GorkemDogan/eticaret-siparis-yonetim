package com.lunen.ui.theme;

import com.lunen.model.Product;

import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/**
 * Ortak LUNEN ürün kartı (264x362):
 * - Beyaz zeminle pürüzsüz bütünleşen geniş üst görsel tuvali
 * - Şeffaf stok, favori ve puan rozetleri
 * - Marka, ürün adı ve fiyat alanı
 */
public class LunenProductCard extends LunenComponents.RoundedPanel {

    public static final int CARD_WIDTH = 264;
    public static final int CARD_HEIGHT = 362;

    private boolean favorited;

    public LunenProductCard(Product product, boolean initialFav, Integer lowStockCount,
                            Consumer<Product> onCardClick, BiConsumer<Product, Boolean> onFavToggle) {
        super(new BorderLayout(), LunenTheme.RADIUS_MD, LunenTheme.BG_CARD, LunenTheme.BORDER);
        this.favorited = initialFav;

        setPreferredSize(new Dimension(CARD_WIDTH, CARD_HEIGHT));
        setMinimumSize(new Dimension(CARD_WIDTH, CARD_HEIGHT));
        setMaximumSize(new Dimension(CARD_WIDTH, CARD_HEIGHT));
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

        BufferedImage loadedImage = LunenComponents.loadImage(product.getImagePath());
        CardImageCanvas imageArea = new CardImageCanvas(loadedImage, product.getName());
        imageArea.setLayout(new BorderLayout());
        imageArea.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        imageArea.setPreferredSize(new Dimension(CARD_WIDTH - 2, 244));

        JPanel topOverlay = new JPanel(new BorderLayout());
        topOverlay.setOpaque(false);

        if (lowStockCount != null && lowStockCount == 0) {
            JLabel soldOutPill = new JLabel("Tükendi");
            soldOutPill.setFont(LunenTheme.FONT_SMALL_BOLD);
            soldOutPill.setForeground(Color.WHITE);
            soldOutPill.setBackground(LunenTheme.PRIMARY);
            soldOutPill.setOpaque(true);
            soldOutPill.setBorder(BorderFactory.createEmptyBorder(3, 9, 3, 9));
            topOverlay.add(soldOutPill, BorderLayout.WEST);
        } else if (lowStockCount != null && lowStockCount > 0 && lowStockCount < 10) {
            JLabel stockPill = new JLabel("Son " + lowStockCount);
            stockPill.setFont(LunenTheme.FONT_SMALL_BOLD);
            stockPill.setForeground(LunenTheme.DANGER);
            stockPill.setBackground(LunenTheme.DANGER_SOFT);
            stockPill.setOpaque(true);
            stockPill.setBorder(BorderFactory.createEmptyBorder(3, 9, 3, 9));
            topOverlay.add(stockPill, BorderLayout.WEST);
        }

        JButton heartBtn = new JButton(heartIcon(favorited));
        heartBtn.setContentAreaFilled(false);
        heartBtn.setBorderPainted(false);
        heartBtn.setFocusPainted(false);
        heartBtn.setBorder(BorderFactory.createEmptyBorder(4, 4, 4, 4));
        heartBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        heartBtn.addActionListener(e -> {
            favorited = !favorited;
            heartBtn.setIcon(heartIcon(favorited));
            if (onFavToggle != null) {
                onFavToggle.accept(product, favorited);
            }
        });

        LunenComponents.RoundedPanel heartWrap = new LunenComponents.RoundedPanel(
                new BorderLayout(), 16, new Color(255, 255, 255, 230), LunenTheme.BORDER
        );
        heartWrap.add(heartBtn, BorderLayout.CENTER);
        topOverlay.add(heartWrap, BorderLayout.EAST);

        JPanel bottomOverlay = new JPanel(new BorderLayout());
        bottomOverlay.setOpaque(false);

        LunenComponents.RoundedPanel ratingPill = new LunenComponents.RoundedPanel(
                new BorderLayout(), 10, new Color(255, 255, 255, 235), LunenTheme.BORDER
        );
        ratingPill.setBorder(BorderFactory.createEmptyBorder(3, 8, 3, 8));
        ratingPill.add(
                LunenComponents.createStarRatingLabel(product.getAverageRating(), product.getReviewCount()),
                BorderLayout.CENTER
        );
        bottomOverlay.add(ratingPill, BorderLayout.WEST);

        imageArea.add(topOverlay, BorderLayout.NORTH);
        imageArea.add(bottomOverlay, BorderLayout.SOUTH);

        JPanel infoPanel = new JPanel();
        infoPanel.setOpaque(false);
        infoPanel.setLayout(new BoxLayout(infoPanel, BoxLayout.Y_AXIS));
        infoPanel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, LunenTheme.BORDER),
                BorderFactory.createEmptyBorder(12, 16, 14, 16)
        ));

        JLabel brandLbl = new JLabel(product.getBrand() != null ? product.getBrand().toUpperCase() : "LUNEN");
        brandLbl.setFont(new Font("Segoe UI", Font.BOLD, 11));
        brandLbl.setForeground(LunenTheme.TEXT_MUTED);
        brandLbl.setAlignmentX(LEFT_ALIGNMENT);

        JLabel nameLbl = new JLabel(product.getName());
        nameLbl.setFont(new Font("Segoe UI", Font.BOLD, 14));
        nameLbl.setForeground(LunenTheme.TEXT_PRIMARY);
        nameLbl.setBorder(BorderFactory.createEmptyBorder(3, 0, 7, 0));
        nameLbl.setAlignmentX(LEFT_ALIGNMENT);

        JLabel priceLbl = new JLabel(LunenTheme.formatPrice(product.getMinPrice()));
        priceLbl.setFont(new Font("Segoe UI", Font.BOLD, 17));
        priceLbl.setForeground(LunenTheme.PRIMARY);
        priceLbl.setAlignmentX(LEFT_ALIGNMENT);

        infoPanel.add(brandLbl);
        infoPanel.add(nameLbl);
        infoPanel.add(priceLbl);

        add(imageArea, BorderLayout.CENTER);
        add(infoPanel, BorderLayout.SOUTH);

        MouseAdapter cardListener = new MouseAdapter() {
            @Override public void mouseEntered(MouseEvent e) { setBorderColor(LunenTheme.PRIMARY); }
            @Override public void mouseExited(MouseEvent e) { setBorderColor(LunenTheme.BORDER); }
            @Override public void mouseClicked(MouseEvent e) {
                if (onCardClick != null) onCardClick.accept(product);
            }
        };
        addMouseListener(cardListener);
        imageArea.addMouseListener(cardListener);
        infoPanel.addMouseListener(cardListener);
        nameLbl.addMouseListener(cardListener);
        priceLbl.addMouseListener(cardListener);
    }

    private static Icon heartIcon(boolean active) {
        return LunenIcons.heart(16, active ? LunenTheme.DANGER : LunenTheme.TEXT_SECONDARY, active);
    }

    private static final class CardImageCanvas extends JPanel {
        private final BufferedImage image;
        private final String fallbackTitle;

        CardImageCanvas(BufferedImage image, String fallbackTitle) {
            this.image = image;
            this.fallbackTitle = (fallbackTitle != null && !fallbackTitle.isBlank()) ? fallbackTitle : "LUNEN";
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
            g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            g2.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);

            Shape topRoundedClip = createTopRoundedShape(1, 1, w - 2, h - 1, LunenTheme.RADIUS_MD);
            g2.clip(topRoundedClip);

            if (image != null && image.getWidth() > 0 && image.getHeight() > 0) {
                g2.setColor(Color.WHITE);
                g2.fillRect(0, 0, w, h);
                LunenImageScaler.drawContain(g2, image, w, h, 6);
            } else {
                g2.setColor(LunenTheme.BG_SUBTLE);
                g2.fillRect(0, 0, w, h);
                g2.setColor(LunenTheme.TEXT_MUTED);
                g2.setFont(LunenTheme.FONT_SMALL_BOLD);
                FontMetrics fm = g2.getFontMetrics();
                String text = fallbackTitle.length() > 28 ? fallbackTitle.substring(0, 26) + "..." : fallbackTitle;
                g2.drawString(text, Math.max(10, (w - fm.stringWidth(text)) / 2), (h + fm.getAscent() - fm.getDescent()) / 2);
            }
            g2.dispose();
        }

        private static Shape createTopRoundedShape(float x, float y, float w, float h, float r) {
            Path2D p = new Path2D.Float();
            p.moveTo(x, y + h);
            p.lineTo(x, y + r);
            p.quadTo(x, y, x + r, y);
            p.lineTo(x + w - r, y);
            p.quadTo(x + w, y, x + w, y + r);
            p.lineTo(x + w, y + h);
            p.closePath();
            return p;
        }
    }
}