package com.lunen.ui.theme;

import com.lunen.model.OrderStatus;

import javax.imageio.ImageIO;
import javax.swing.BorderFactory;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JScrollBar;
import javax.swing.JScrollPane;
import javax.swing.JSeparator;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.Scrollable;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.table.JTableHeader;
import java.awt.AWTEvent;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.LayoutManager;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Toolkit;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.net.URL;

/**
 * Hem müşteri hem yönetici ekranlarında tutarlı LUNEN görünümü sağlayan hazır bileşen fabrikası.
 */
public final class LunenComponents {

    private static boolean globalWheelInstalled = false;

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

    /** "——— En Yeni Ürünler ———" ortalı bölüm başlığı */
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
        installGlobalWheelForwarder();
        JScrollPane sp = new JScrollPane(view);
        sp.setBorder(BorderFactory.createEmptyBorder());
        sp.getViewport().setBackground(LunenTheme.BG_PAGE);
        sp.getVerticalScrollBar().setUnitIncrement(24);
        sp.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        return sp;
    }

    /**
     * İmleç bir iç JScrollPane (tablo, metin alanı vb.) üzerindeyken o alan dikeyde
     * kayamıyorsa (taşma yoksa veya alt/üst sınırına ulaştıysa) tekerlek hareketini
     * en yakın kaydırılabilir üst JScrollPane'e doğrudan aktarır.
     */
    public static void installGlobalWheelForwarder() {
        if (globalWheelInstalled) {
            return;
        }
        globalWheelInstalled = true;

        Toolkit.getDefaultToolkit().addAWTEventListener(event -> {
            if (!(event instanceof MouseWheelEvent mwe)) return;
            if (mwe.isConsumed() || mwe.isShiftDown() || mwe.getWheelRotation() == 0) return;
            if (!(mwe.getSource() instanceof Component comp)) return;

            JScrollPane deepest = (comp instanceof JScrollPane sp)
                    ? sp
                    : (JScrollPane) SwingUtilities.getAncestorOfClass(JScrollPane.class, comp);
            if (deepest == null) return;

            int rot = mwe.getWheelRotation();

            if (canScrollVertically(deepest, rot)) {
                return;
            }

            if (!deepest.isWheelScrollingEnabled() && deepest.getMouseWheelListeners().length > 0) {
                return;
            }

            Container parent = deepest.getParent();
            while (parent != null) {
                if (parent instanceof JScrollPane ancestor && canScrollVertically(ancestor, rot)) {
                    JScrollBar bar = ancestor.getVerticalScrollBar();
                    int step = Math.max(40, bar.getUnitIncrement(rot) * 2);
                    int max = Math.max(0, bar.getMaximum() - bar.getVisibleAmount());
                    int next = Math.max(0, Math.min(max, bar.getValue() + rot * step));
                    bar.setValue(next);
                    mwe.consume();
                    return;
                }
                parent = parent.getParent();
            }
        }, AWTEvent.MOUSE_WHEEL_EVENT_MASK);
    }

    private static boolean canScrollVertically(JScrollPane sp, int wheelRotation) {
        if (sp == null) return false;
        if (sp.getVerticalScrollBarPolicy() == JScrollPane.VERTICAL_SCROLLBAR_NEVER) return false;
        JScrollBar bar = sp.getVerticalScrollBar();
        if (bar == null || !bar.isVisible()) return false;
        int max = bar.getMaximum() - bar.getVisibleAmount();
        if (max <= 0) return false;
        return (wheelRotation < 0 && bar.getValue() > 0)
                || (wheelRotation > 0 && bar.getValue() < max);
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

    public static BufferedImage loadImage(String resourcePath) {
        if (resourcePath == null || resourcePath.isBlank()) {
            return null;
        }
        String clean = resourcePath.trim().replace('\\', '/');
        String noLeadingSlash = clean.startsWith("/") ? clean.substring(1) : clean;
        try {
            File directFile = new File(clean);
            if (directFile.isFile()) {
                BufferedImage img = ImageIO.read(directFile);
                if (img != null) return img;
            }
            File devResource = new File("src/main/resources/" + noLeadingSlash);
            if (devResource.isFile()) {
                BufferedImage img = ImageIO.read(devResource);
                if (img != null) return img;
            }
            URL url = LunenComponents.class.getResource("/" + noLeadingSlash);
            if (url != null) {
                return ImageIO.read(url);
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    public static void setScaledImage(JLabel target, String resourcePath, String fallbackTitle, int width, int height) {
        BufferedImage raw = loadImage(resourcePath);
        if (raw != null && raw.getWidth() > 0 && raw.getHeight() > 0) {
            int maxW = Math.max(1, width - 12);
            int maxH = Math.max(1, height - 12);
            BufferedImage scaled = LunenImageScaler.scaleContain(raw, maxW, maxH);
            target.setIcon(new ImageIcon(scaled));
            target.setText("");
            return;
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
     * Tüm sayfaları pencereli modda %100 akışkan, tam ekranda ise maxWidth ortalı tutan
     * ve çocuk bileşenleri asla dikeyde ezmeden (preferredSize koruyarak) dizen sayfa konteyneri.
     */
    public static class ResponsivePageContainer extends JPanel implements Scrollable {
        private final java.util.List<JComponent> sections = new java.util.ArrayList<>();
        private final java.util.List<Integer> sectionGaps = new java.util.ArrayList<>();
        private JComponent footerComponent;
        private final int maxWidth;

        public ResponsivePageContainer(int maxWidth) {
            super(null);
            this.maxWidth = maxWidth;
            setBackground(LunenTheme.BG_PAGE);
        }

        public void addSection(JComponent section, int bottomGap) {
            sections.add(section);
            sectionGaps.add(bottomGap);
            add(section);
            revalidate();
            repaint();
        }

        public void setFooter(JComponent footer) {
            if (this.footerComponent != null) {
                remove(this.footerComponent);
            }
            this.footerComponent = footer;
            if (footer != null) {
                add(footer);
            }
            revalidate();
            repaint();
        }

        private int resolveTargetWidth(int containerWidth) {
            int w = containerWidth > 0 ? containerWidth : maxWidth;
            int avail = Math.max(320, w - 48);
            return Math.min(avail, maxWidth);
        }

        @Override
        public Dimension getPreferredSize() {
            int containerW = getWidth();
            if (containerW <= 0 && getParent() != null) {
                containerW = getParent().getWidth();
            }
            int contentW = resolveTargetWidth(containerW);
            int totalH = 20;

            for (int i = 0; i < sections.size(); i++) {
                JComponent sec = sections.get(i);
                if (!sec.isVisible()) continue;
                int h = computeSectionHeight(sec, contentW);
                totalH += h + sectionGaps.get(i);
            }

            if (footerComponent != null && footerComponent.isVisible()) {
                totalH += 24 + footerComponent.getPreferredSize().height;
            } else {
                totalH += 24;
            }

            int viewportH = (getParent() != null) ? getParent().getHeight() : 0;
            return new Dimension(Math.max(containerW, 360), Math.max(totalH, viewportH));
        }

        @Override
        public void doLayout() {
            int containerW = getWidth();
            int containerH = getHeight();
            int contentW = resolveTargetWidth(containerW);
            int sidePad = Math.max(20, (containerW - contentW) / 2);

            int y = 20;
            for (int i = 0; i < sections.size(); i++) {
                JComponent sec = sections.get(i);
                if (!sec.isVisible()) continue;
                int h = computeSectionHeight(sec, contentW);
                sec.setBounds(sidePad, y, contentW, h);
                sec.doLayout();
                y += h + sectionGaps.get(i);
            }

            if (footerComponent != null && footerComponent.isVisible()) {
                int footerH = footerComponent.getPreferredSize().height;
                int footerY = Math.max(y + 24, containerH - footerH);
                footerComponent.setBounds(0, footerY, containerW, footerH);
                footerComponent.doLayout();
            }
        }

        private int computeSectionHeight(JComponent sec, int targetWidth) {
            if (sec.getWidth() != targetWidth) {
                sec.setSize(targetWidth, Math.max(sec.getHeight(), 1));
            }
            Dimension pref = sec.getPreferredSize();
            return Math.max(pref.height, sec.getMinimumSize().height);
        }

        @Override
        public Dimension getPreferredScrollableViewportSize() {
            return getPreferredSize();
        }

        @Override
        public int getScrollableUnitIncrement(Rectangle visibleRect, int orientation, int direction) {
            return 28;
        }

        @Override
        public int getScrollableBlockIncrement(Rectangle visibleRect, int orientation, int direction) {
            return 120;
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