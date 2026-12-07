package com.lunen.ui.theme;

import com.lunen.model.OrderStatus;

import javax.swing.BorderFactory;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JScrollPane;
import javax.swing.JSeparator;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.Scrollable;
import javax.swing.SwingConstants;
import javax.swing.table.JTableHeader;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Image;
import java.awt.Insets;
import java.awt.LayoutManager;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;
import java.net.URL;

/**
 * Hem müşteri hem yönetici ekranlarında tutarlı LUNEN görünümü sağlayan hazır bileşen fabrikası.
 */
public final class LunenComponents {

    private LunenComponents() {
    }

    public static JPanel createCardPanel(LayoutManager layout, int padding) {
        RoundedPanel panel = new RoundedPanel(layout, LunenTheme.RADIUS_MD, LunenTheme.BG_CARD, LunenTheme.BORDER);
        if (padding > 0) {
            panel.setBorder(BorderFactory.createEmptyBorder(padding, padding, padding, padding));
        }
        return panel;
    }

    public static JPanel createCardPanel(int padding) {
        return createCardPanel(new BorderLayout(), padding);
    }

    /** Çizimdeki "——— En Yeni Ürünler ———" ortalı bölüm başlığı */
    public static JPanel createSectionDivider(String title) {
        JPanel panel = new JPanel(new GridBagLayout());
        panel.setOpaque(false);

        JSeparator leftLine = new JSeparator();
        leftLine.setForeground(LunenTheme.BORDER_STRONG);
        JSeparator rightLine = new JSeparator();
        rightLine.setForeground(LunenTheme.BORDER_STRONG);

        JLabel label = new JLabel(title);
        label.setFont(LunenTheme.FONT_H2);
        label.setForeground(LunenTheme.TEXT_PRIMARY);

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridy = 0;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;
        gbc.gridx = 0;
        panel.add(leftLine, gbc);

        gbc.gridx = 1;
        gbc.weightx = 0.0;
        gbc.fill = GridBagConstraints.NONE;
        gbc.insets = new Insets(0, 18, 0, 18);
        panel.add(label, gbc);

        gbc.gridx = 2;
        gbc.weightx = 1.0;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.insets = new Insets(0, 0, 0, 0);
        panel.add(rightLine, gbc);

        return panel;
    }

    public static JButton createPrimaryButton(String text) {
        JButton btn = new JButton(text);
        btn.setFont(LunenTheme.FONT_BODY_BOLD);
        btn.setForeground(Color.WHITE);
        btn.setBackground(LunenTheme.PRIMARY);
        btn.setFocusPainted(false);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        btn.putClientProperty("JButton.buttonType", "roundRect");
        btn.setBorder(BorderFactory.createEmptyBorder(10, 18, 10, 18));
        addHoverBackground(btn, LunenTheme.PRIMARY, LunenTheme.PRIMARY_HOVER);
        return btn;
    }

    public static JButton createSecondaryButton(String text) {
        JButton btn = new JButton(text);
        btn.setFont(LunenTheme.FONT_BODY_BOLD);
        btn.setForeground(LunenTheme.TEXT_PRIMARY);
        btn.setBackground(LunenTheme.BG_CARD);
        btn.setFocusPainted(false);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        btn.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(LunenTheme.BORDER_STRONG, 1, true),
                BorderFactory.createEmptyBorder(9, 16, 9, 16)
        ));
        addHoverBackground(btn, LunenTheme.BG_CARD, LunenTheme.BG_SUBTLE);
        return btn;
    }

    public static JButton createDangerButton(String text) {
        JButton btn = new JButton(text);
        btn.setFont(LunenTheme.FONT_BODY_BOLD);
        btn.setForeground(Color.WHITE);
        btn.setBackground(LunenTheme.DANGER);
        btn.setFocusPainted(false);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        btn.setBorder(BorderFactory.createEmptyBorder(9, 16, 9, 16));
        addHoverBackground(btn, LunenTheme.DANGER, new Color(0xB9, 0x1C, 0x1C));
        return btn;
    }

    public static JButton createBackButton(String label) {
        JButton btn = new JButton(label != null ? label : "Geri", LunenIcons.chevronLeft(14, LunenTheme.TEXT_SECONDARY));
        btn.setFont(LunenTheme.FONT_BODY_BOLD);
        btn.setForeground(LunenTheme.TEXT_SECONDARY);
        btn.setIconTextGap(6);
        btn.setContentAreaFilled(false);
        btn.setBorderPainted(false);
        btn.setFocusPainted(false);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        btn.setBorder(BorderFactory.createEmptyBorder(4, 2, 4, 8));
        btn.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                btn.setForeground(LunenTheme.TEXT_PRIMARY);
                btn.setIcon(LunenIcons.chevronLeft(14, LunenTheme.TEXT_PRIMARY));
            }
            @Override
            public void mouseExited(MouseEvent e) {
                btn.setForeground(LunenTheme.TEXT_SECONDARY);
                btn.setIcon(LunenIcons.chevronLeft(14, LunenTheme.TEXT_SECONDARY));
            }
        });
        return btn;
    }

    public static JTextField createTextField(String placeholder) {
        JTextField field = new JTextField();
        field.setFont(LunenTheme.FONT_BODY);
        field.putClientProperty("JTextField.placeholderText", placeholder);
        field.setPreferredSize(new Dimension(220, 38));
        return field;
    }

    public static JPasswordField createPasswordField(String placeholder) {
        JPasswordField field = new JPasswordField();
        field.setFont(LunenTheme.FONT_BODY);
        field.putClientProperty("JTextField.placeholderText", placeholder);
        field.setPreferredSize(new Dimension(220, 38));
        return field;
    }

    public static JLabel createLowStockLabel(int stock) {
        JLabel lbl = new JLabel("Son " + stock + " adet kaldı!");
        lbl.setFont(LunenTheme.FONT_SMALL_BOLD);
        lbl.setForeground(LunenTheme.DANGER);
        return lbl;
    }

    /** Vektör yıldızlı puan etiketi (fontta kırılma yapmaz) */
    public static JLabel createStarRatingLabel(double rating, int reviewCount) {
        String text = reviewCount > 0 ? String.format("%.1f", rating) : "Yeni";
        Color color = reviewCount > 0 ? LunenTheme.STAR_GOLD : LunenTheme.TEXT_MUTED;
        JLabel lbl = new JLabel(text, LunenIcons.star(14, color, reviewCount > 0), SwingConstants.LEFT);
        lbl.setIconTextGap(5);
        lbl.setFont(LunenTheme.FONT_SMALL_BOLD);
        lbl.setForeground(reviewCount > 0 ? LunenTheme.TEXT_PRIMARY : LunenTheme.TEXT_MUTED);
        return lbl;
    }

    public static JLabel createStatusBadge(OrderStatus status) {
        JLabel badge = new JLabel(status.getDisplayName(), SwingConstants.CENTER);
        badge.setFont(LunenTheme.FONT_SMALL_BOLD);
        badge.setOpaque(true);
        badge.setBorder(BorderFactory.createEmptyBorder(4, 10, 4, 10));

        switch (status) {
            case CREATED -> {
                badge.setBackground(LunenTheme.BG_SUBTLE);
                badge.setForeground(LunenTheme.TEXT_PRIMARY);
            }
            case APPROVED, SHIPPED -> {
                badge.setBackground(LunenTheme.INFO_SOFT);
                badge.setForeground(LunenTheme.INFO);
            }
            case PREPARING -> {
                badge.setBackground(LunenTheme.WARNING_SOFT);
                badge.setForeground(LunenTheme.WARNING);
            }
            case DELIVERED -> {
                badge.setBackground(LunenTheme.SUCCESS_SOFT);
                badge.setForeground(LunenTheme.SUCCESS);
            }
            case CANCELLED -> {
                badge.setBackground(LunenTheme.DANGER_SOFT);
                badge.setForeground(LunenTheme.DANGER);
            }
        }
        return badge;
    }

    public static void styleTable(JTable table) {
        table.setFont(LunenTheme.FONT_BODY);
        table.setRowHeight(36);
        table.setShowVerticalLines(false);
        table.setGridColor(LunenTheme.BORDER);
        table.setSelectionBackground(new Color(0xF1, 0xF5, 0xF9));
        table.setSelectionForeground(LunenTheme.TEXT_PRIMARY);

        JTableHeader header = table.getTableHeader();
        header.setFont(LunenTheme.FONT_SMALL_BOLD);
        header.setBackground(LunenTheme.BG_SUBTLE);
        header.setForeground(LunenTheme.TEXT_SECONDARY);
        header.setPreferredSize(new Dimension(header.getPreferredSize().width, 38));
    }

    public static JScrollPane createCleanScrollPane(JComponent view) {
        JScrollPane sp = new JScrollPane(view);
        sp.setBorder(BorderFactory.createEmptyBorder());
        sp.getViewport().setBackground(LunenTheme.BG_PAGE);
        sp.getVerticalScrollBar().setUnitIncrement(20);
        sp.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        return sp;
    }

    public static JLabel createProductImageBox(String resourcePath, String fallbackTitle, int width, int height) {
        JLabel box = new JLabel("", SwingConstants.CENTER);
        box.setPreferredSize(new Dimension(width, height));
        box.setOpaque(true);
        box.setBackground(LunenTheme.BG_SUBTLE);
        box.setForeground(LunenTheme.TEXT_MUTED);
        box.setFont(LunenTheme.FONT_SMALL_BOLD);
        setScaledImage(box, resourcePath, fallbackTitle, width, height);
        return box;
    }

    public static void setScaledImage(JLabel target, String resourcePath, String fallbackTitle, int width, int height) {
        if (resourcePath != null && !resourcePath.isBlank()) {
            String normalized = resourcePath.startsWith("/") ? resourcePath : "/" + resourcePath;
            URL url = LunenComponents.class.getResource(normalized);
            if (url != null) {
                ImageIcon raw = new ImageIcon(url);
                if (raw.getIconWidth() > 0 && raw.getIconHeight() > 0) {
                    double scale = Math.min((double) (width - 12) / raw.getIconWidth(),
                            (double) (height - 12) / raw.getIconHeight());
                    int sw = Math.max(1, (int) Math.round(raw.getIconWidth() * scale));
                    int sh = Math.max(1, (int) Math.round(raw.getIconHeight() * scale));
                    Image scaled = raw.getImage().getScaledInstance(sw, sh, Image.SCALE_SMOOTH);
                    target.setIcon(new ImageIcon(scaled));
                    target.setText("");
                    return;
                }
            }
        }
        target.setIcon(null);
        String label = (fallbackTitle != null && !fallbackTitle.isBlank()) ? fallbackTitle : "LUNEN";
        target.setText("<html><div style='text-align:center; padding:8px;'>" + label + "</div></html>");
    }

    private static void addHoverBackground(JButton btn, Color normal, Color hover) {
        btn.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                if (btn.isEnabled()) btn.setBackground(hover);
            }
            @Override
            public void mouseExited(MouseEvent e) {
                btn.setBackground(normal);
            }
        });
    }

    /**
     * Tüm sayfaları pencereli modda %100 akışkan, tam ekranda ise maxWidth (1280px) ortalı tutan
     * ve dikeyde gereksiz uzamayı engelleyen ana sayfa konteyneri.
     */
    public static class ResponsivePageContainer extends JPanel implements Scrollable {
        private final JPanel innerContent;
        private final int maxWidth;

        public ResponsivePageContainer(int maxWidth) {
            super(new GridBagLayout());
            this.maxWidth = maxWidth;
            setBackground(LunenTheme.BG_PAGE);

            innerContent = new JPanel(new GridBagLayout());
            innerContent.setOpaque(false);

            GridBagConstraints gbc = new GridBagConstraints();
            gbc.gridx = 0;
            gbc.gridy = 0;
            gbc.weightx = 1.0;
            gbc.weighty = 0.0;
            gbc.fill = GridBagConstraints.HORIZONTAL;
            gbc.anchor = GridBagConstraints.NORTH;
            gbc.insets = new Insets(20, 24, 28, 24);
            add(innerContent, gbc);

            // Alttaki boşluğu emen görünmez dolgu (bileşenlerin dikeyde uzamasını engeller)
            GridBagConstraints filler = new GridBagConstraints();
            filler.gridx = 0;
            filler.gridy = 1;
            filler.weightx = 1.0;
            filler.weighty = 1.0;
            filler.fill = GridBagConstraints.BOTH;
            JPanel spacer = new JPanel();
            spacer.setOpaque(false);
            add(spacer, filler);
        }

        private int rowIndex = 0;

        public void addSection(JComponent section, int bottomGap) {
            GridBagConstraints gbc = new GridBagConstraints();
            gbc.gridx = 0;
            gbc.gridy = rowIndex++;
            gbc.weightx = 1.0;
            gbc.weighty = 0.0;
            gbc.fill = GridBagConstraints.HORIZONTAL;
            gbc.anchor = GridBagConstraints.NORTH;
            gbc.insets = new Insets(0, 0, bottomGap, 0);
            innerContent.add(section, gbc);
        }

        @Override
        public void doLayout() {
            int avail = getWidth() - 48;
            int targetW = Math.max(320, Math.min(avail, maxWidth));
            int sidePad = Math.max(20, (getWidth() - targetW) / 2);
            GridBagLayout layout = (GridBagLayout) getLayout();
            GridBagConstraints gbc = layout.getConstraints(innerContent);
            if (gbc.insets.left != sidePad || gbc.insets.right != sidePad) {
                gbc.insets = new Insets(20, sidePad, 28, sidePad);
                layout.setConstraints(innerContent, gbc);
            }
            super.doLayout();
        }

        public void setFooter(JComponent footer) {
            GridBagConstraints fgbc = new GridBagConstraints();
            fgbc.gridx = 0;
            fgbc.gridy = 2;
            fgbc.weightx = 1.0;
            fgbc.weighty = 0.0;
            fgbc.fill = GridBagConstraints.HORIZONTAL;
            fgbc.anchor = GridBagConstraints.SOUTH;
            fgbc.insets = new Insets(24, 0, 0, 0);
            add(footer, fgbc);
            revalidate();
            repaint();
        }

        @Override
        public Dimension getPreferredScrollableViewportSize() {
            return getPreferredSize();
        }

        @Override
        public int getScrollableUnitIncrement(Rectangle visibleRect, int orientation, int direction) {
            return 22;
        }

        @Override
        public int getScrollableBlockIncrement(Rectangle visibleRect, int orientation, int direction) {
            return 100;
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

    public static class RoundedPanel extends JPanel {
        private final int radius;
        private Color fillColor;
        private Color borderColor;

        public RoundedPanel(LayoutManager layout, int radius, Color fillColor, Color borderColor) {
            super(layout);
            this.radius = radius;
            this.fillColor = fillColor;
            this.borderColor = borderColor;
            setOpaque(false);
        }

        public void setFillColor(Color fillColor) {
            this.fillColor = fillColor;
            repaint();
        }

        public void setBorderColor(Color borderColor) {
            this.borderColor = borderColor;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            RoundRectangle2D rect = new RoundRectangle2D.Float(0.5f, 0.5f, getWidth() - 1f, getHeight() - 1f, radius, radius);
            g2.setColor(fillColor);
            g2.fill(rect);
            if (borderColor != null) {
                g2.setColor(borderColor);
                g2.setStroke(new BasicStroke(1f));
                g2.draw(rect);
            }
            g2.dispose();
            super.paintComponent(g);
        }
    }

    public static class VariantPillButton extends JButton {
        private boolean selectedPill = false;
        private boolean outOfStock = false;

        public VariantPillButton(String text) {
            super(text);
            setFont(LunenTheme.FONT_SMALL_BOLD);
            setFocusPainted(false);
            setContentAreaFilled(false);
            setBorderPainted(false);
            setOpaque(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setBorder(BorderFactory.createEmptyBorder(8, 14, 8, 14));
        }

        public void setSelectedPill(boolean selectedPill) {
            this.selectedPill = selectedPill;
            repaint();
        }

        public boolean isSelectedPill() {
            return selectedPill;
        }

        public void setOutOfStock(boolean outOfStock) {
            this.outOfStock = outOfStock;
            setEnabled(!outOfStock);
            setCursor(outOfStock ? Cursor.getDefaultCursor() : Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            int w = getWidth();
            int h = getHeight();
            RoundRectangle2D pill = new RoundRectangle2D.Float(1, 1, w - 2, h - 2, 12, 12);

            if (outOfStock) {
                g2.setColor(LunenTheme.BG_SUBTLE);
                g2.fill(pill);
                g2.setColor(LunenTheme.BORDER);
                g2.draw(pill);
                setForeground(LunenTheme.TEXT_MUTED);
            } else if (selectedPill) {
                g2.setColor(LunenTheme.PRIMARY);
                g2.fill(pill);
                g2.setColor(LunenTheme.PRIMARY);
                g2.draw(pill);
                setForeground(Color.WHITE);
            } else {
                g2.setColor(getModel().isRollover() ? LunenTheme.BG_SUBTLE : LunenTheme.BG_CARD);
                g2.fill(pill);
                g2.setColor(getModel().isRollover() ? LunenTheme.PRIMARY : LunenTheme.BORDER_STRONG);
                g2.draw(pill);
                setForeground(LunenTheme.TEXT_PRIMARY);
            }

            g2.dispose();
            super.paintComponent(g);

            if (outOfStock) {
                Graphics2D gLine = (Graphics2D) g.create();
                gLine.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                gLine.setColor(LunenTheme.TEXT_MUTED);
                gLine.setStroke(new BasicStroke(1.3f));
                gLine.drawLine(8, h - 7, w - 8, 7);
                gLine.dispose();
            }
        }
    }
}