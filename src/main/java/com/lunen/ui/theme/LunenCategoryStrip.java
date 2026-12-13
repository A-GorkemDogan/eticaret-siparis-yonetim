package com.lunen.ui.theme;

import com.lunen.model.Category;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollBar;
import javax.swing.JScrollPane;
import javax.swing.JViewport;
import javax.swing.Scrollable;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Container;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagLayout;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.List;
import java.util.function.Consumer;

/**
 * Büyük, beyaz stüdyo tuvallı, taşma yapmayan ve üst sayfaya fare tekerleğini ileten dinamik LUNEN kategori şeridi.
 */
public class LunenCategoryStrip extends JPanel {

    private static final int CARD_W = 160;
    private static final int CARD_H = 152;
    private static final int CARD_GAP = 14;

    private final CategoryTrackPanel trackPanel;
    private final JScrollPane scrollPane;
    private final JButton leftArrow;
    private final JButton rightArrow;
    private Consumer<Category> onCategorySelect;

    public LunenCategoryStrip() {
        super(new BorderLayout(8, 0));
        setOpaque(false);
        setPreferredSize(new Dimension(100, CARD_H + 18));
        setMinimumSize(new Dimension(100, CARD_H + 18));

        trackPanel = new CategoryTrackPanel();
        scrollPane = new JScrollPane(trackPanel);
        scrollPane.setBorder(BorderFactory.createEmptyBorder());
        scrollPane.setOpaque(false);
        scrollPane.getViewport().setOpaque(false);
        scrollPane.getViewport().setScrollMode(JViewport.SIMPLE_SCROLL_MODE);
        scrollPane.setVerticalScrollBarPolicy(JScrollPane.VERTICAL_SCROLLBAR_NEVER);
        scrollPane.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scrollPane.setWheelScrollingEnabled(false);

        scrollPane.addMouseWheelListener(e -> {
            if (e.isShiftDown()) {
                JScrollBar bar = scrollPane.getHorizontalScrollBar();
                if (bar.getMaximum() > bar.getVisibleAmount()) {
                    bar.setValue(bar.getValue() + e.getWheelRotation() * 64);
                    e.consume();
                }
            } else {
                forwardWheelToParentScrollPane(e);
            }
        });
        scrollPane.getHorizontalScrollBar().addAdjustmentListener(e -> updateArrowState());

        leftArrow = createArrow(true);
        rightArrow = createArrow(false);
        int stride = (CARD_W + CARD_GAP) * 2;
        leftArrow.addActionListener(e -> scrollBy(-stride));
        rightArrow.addActionListener(e -> scrollBy(stride));

        JPanel leftWrap = new JPanel(new GridBagLayout());
        leftWrap.setOpaque(false);
        leftWrap.setPreferredSize(new Dimension(38, 38));
        leftWrap.add(leftArrow);

        JPanel rightWrap = new JPanel(new GridBagLayout());
        rightWrap.setOpaque(false);
        rightWrap.setPreferredSize(new Dimension(38, 38));
        rightWrap.add(rightArrow);

        add(leftWrap, BorderLayout.WEST);
        add(scrollPane, BorderLayout.CENTER);
        add(rightWrap, BorderLayout.EAST);

        scrollPane.getViewport().addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                trackPanel.revalidate();
                updateArrowState();
            }
        });
    }

    private void forwardWheelToParentScrollPane(MouseWheelEvent e) {
        Container parentScroll = SwingUtilities.getAncestorOfClass(JScrollPane.class, this);
        if (parentScroll != null) {
            MouseEvent converted = SwingUtilities.convertMouseEvent(scrollPane, e, parentScroll);
            parentScroll.dispatchEvent(converted);
        }
    }

    public void setCategories(List<Category> categories) {
        trackPanel.removeAll();
        if (categories != null && !categories.isEmpty()) {
            trackPanel.add(Box.createHorizontalGlue());
            for (int i = 0; i < categories.size(); i++) {
                if (i > 0) {
                    trackPanel.add(Box.createHorizontalStrut(CARD_GAP));
                }
                JPanel card = createCategoryCard(categories.get(i));
                card.setAlignmentY(CENTER_ALIGNMENT);
                trackPanel.add(card);
            }
            trackPanel.add(Box.createHorizontalGlue());
        }
        scrollPane.getHorizontalScrollBar().setValue(0);
        trackPanel.revalidate();
        trackPanel.repaint();
        updateArrowState();
    }

    public void setOnCategorySelect(Consumer<Category> onCategorySelect) {
        this.onCategorySelect = onCategorySelect;
    }

    private void scrollBy(int delta) {
        JScrollBar bar = scrollPane.getHorizontalScrollBar();
        int maxVal = Math.max(0, bar.getMaximum() - bar.getVisibleAmount());
        bar.setValue(Math.max(0, Math.min(maxVal, bar.getValue() + delta)));
        scrollPane.repaint();
    }

    private void updateArrowState() {
        JScrollBar bar = scrollPane.getHorizontalScrollBar();
        int viewportW = scrollPane.getViewport().getWidth();
        int contentW = trackPanel.getNaturalContentWidth();
        boolean overflow = viewportW > 0 && contentW > viewportW + 2;

        leftArrow.setVisible(overflow);
        rightArrow.setVisible(overflow);
        if (overflow) {
            leftArrow.setEnabled(bar.getValue() > 0);
            rightArrow.setEnabled(bar.getValue() + bar.getVisibleAmount() < bar.getMaximum() - 2);
        }
        revalidate();
        repaint();
    }

    private JPanel createCategoryCard(Category cat) {
        LunenComponents.RoundedPanel card = new LunenComponents.RoundedPanel(
                new BorderLayout(0, 4), LunenTheme.RADIUS_MD, Color.WHITE, LunenTheme.BORDER
        );
        card.setBorder(BorderFactory.createEmptyBorder(10, 10, 8, 10));
        card.setPreferredSize(new Dimension(CARD_W, CARD_H));
        card.setMinimumSize(new Dimension(CARD_W, CARD_H));
        card.setMaximumSize(new Dimension(CARD_W, CARD_H));
        card.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

        JLabel name = new JLabel(cat.getName(), SwingConstants.CENTER);
        name.setFont(new Font("Segoe UI", Font.BOLD, 13));
        name.setForeground(LunenTheme.TEXT_PRIMARY);

        BufferedImage img = LunenComponents.loadImage(cat.getImagePath());
        CategoryImageCanvas imgCanvas = new CategoryImageCanvas(img, cat.getName());

        card.add(name, BorderLayout.NORTH);
        card.add(imgCanvas, BorderLayout.CENTER);

        MouseAdapter interaction = new MouseAdapter() {
            @Override public void mouseEntered(MouseEvent e) { card.setBorderColor(LunenTheme.PRIMARY); }
            @Override public void mouseExited(MouseEvent e) { card.setBorderColor(LunenTheme.BORDER); }
            @Override public void mouseClicked(MouseEvent e) {
                if (onCategorySelect != null) onCategorySelect.accept(cat);
            }
        };
        card.addMouseListener(interaction);
        imgCanvas.addMouseListener(interaction);
        name.addMouseListener(interaction);
        return card;
    }

    private JButton createArrow(boolean left) {
        JButton btn = new JButton(left ? LunenIcons.chevronLeft(15, LunenTheme.PRIMARY) : LunenIcons.chevronRight(15, LunenTheme.PRIMARY)) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(!isEnabled()
                        ? LunenTheme.BG_SUBTLE
                        : (getModel().isRollover() ? LunenTheme.BG_SUBTLE : LunenTheme.BG_CARD));
                g2.fillOval(1, 1, getWidth() - 2, getHeight() - 2);
                g2.setColor(isEnabled() ? LunenTheme.BORDER_STRONG : LunenTheme.BORDER);
                g2.drawOval(1, 1, getWidth() - 2, getHeight() - 2);
                g2.dispose();
                super.paintComponent(g);
            }
        };
        btn.setPreferredSize(new Dimension(34, 34));
        btn.setContentAreaFilled(false);
        btn.setBorderPainted(false);
        btn.setFocusPainted(false);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        btn.setVisible(false);
        return btn;
    }

    private static final class CategoryImageCanvas extends JPanel {
        private final BufferedImage image;
        private final String fallback;

        CategoryImageCanvas(BufferedImage image, String fallback) {
            this.image = image;
            this.fallback = fallback != null ? fallback : "";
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
                LunenImageScaler.drawContain(g2, image, w, h, 4);
            } else {
                g2.setColor(LunenTheme.BG_SUBTLE);
                g2.fillRect(0, 0, w, h);
                g2.setColor(LunenTheme.TEXT_MUTED);
                g2.setFont(LunenTheme.FONT_SMALL_BOLD);
                FontMetrics fm = g2.getFontMetrics();
                g2.drawString(fallback, Math.max(4, (w - fm.stringWidth(fallback)) / 2), (h + fm.getAscent() - fm.getDescent()) / 2);
            }
            g2.dispose();
        }
    }

    private final class CategoryTrackPanel extends JPanel implements Scrollable {
        CategoryTrackPanel() {
            setLayout(new BoxLayout(this, BoxLayout.X_AXIS));
            setOpaque(false);
            setBorder(BorderFactory.createEmptyBorder(6, 4, 6, 4));
        }

        int getNaturalContentWidth() {
            int cardCount = 0;
            for (int i = 0; i < getComponentCount(); i++) {
                if (getComponent(i) instanceof LunenComponents.RoundedPanel) {
                    cardCount++;
                }
            }
            if (cardCount == 0) return 0;
            return cardCount * CARD_W + Math.max(0, cardCount - 1) * CARD_GAP + 8;
        }

        @Override public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
        @Override public int getScrollableUnitIncrement(Rectangle r, int o, int d) { return 64; }
        @Override public int getScrollableBlockIncrement(Rectangle r, int o, int d) { return CARD_W + CARD_GAP; }

        @Override
        public boolean getScrollableTracksViewportWidth() {
            int viewportW = scrollPane != null ? scrollPane.getViewport().getWidth() : 0;
            return viewportW > 0 && getNaturalContentWidth() <= viewportW;
        }

        @Override public boolean getScrollableTracksViewportHeight() { return true; }
    }
}