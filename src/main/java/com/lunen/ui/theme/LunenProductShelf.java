package com.lunen.ui.theme;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JScrollBar;
import javax.swing.JScrollPane;
import javax.swing.Scrollable;
import javax.swing.SwingConstants;
import java.awt.BorderLayout;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.List;

/**
 * "En Yeni Ürünler", "Sizin İçin Önerilenler" ve her kategori vitrini için ortak responsive raf bileşeni.
 */
public class LunenProductShelf extends JPanel {

    private final ShelfTrackPanel trackPanel;
    private final JScrollPane scrollPane;
    private final JButton leftArrow;
    private final JButton rightArrow;

    public LunenProductShelf(String title, String actionLabel, Runnable onActionClick) {
        super(new BorderLayout(0, 14));
        setOpaque(false);

        // 1. Üst Başlık: ——— Başlık ———  [Tümünü Gör >]
        JPanel headerRow = new JPanel(new BorderLayout(12, 0));
        headerRow.setOpaque(false);
        headerRow.add(LunenComponents.createSectionDivider(title), BorderLayout.CENTER);

        if (actionLabel != null && !actionLabel.isBlank() && onActionClick != null) {
            JButton actionBtn = new JButton(actionLabel, LunenIcons.chevronRight(12, LunenTheme.TEXT_SECONDARY));
            actionBtn.setHorizontalTextPosition(SwingConstants.LEFT);
            actionBtn.setIconTextGap(4);
            actionBtn.setFont(LunenTheme.FONT_SMALL_BOLD);
            actionBtn.setForeground(LunenTheme.TEXT_SECONDARY);
            actionBtn.setContentAreaFilled(false);
            actionBtn.setBorderPainted(false);
            actionBtn.setFocusPainted(false);
            actionBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            actionBtn.addActionListener(e -> onActionClick.run());
            actionBtn.addMouseListener(new MouseAdapter() {
                @Override public void mouseEntered(MouseEvent e) { actionBtn.setForeground(LunenTheme.PRIMARY); }
                @Override public void mouseExited(MouseEvent e) { actionBtn.setForeground(LunenTheme.TEXT_SECONDARY); }
            });
            headerRow.add(actionBtn, BorderLayout.EAST);
        }

        // 2. Yatay Ürün Şeridi + Otomatik Kaydırma Okları
        trackPanel = new ShelfTrackPanel();
        scrollPane = new JScrollPane(trackPanel);
        scrollPane.setBorder(BorderFactory.createEmptyBorder());
        scrollPane.setOpaque(false);
        scrollPane.getViewport().setOpaque(false);
        scrollPane.setVerticalScrollBarPolicy(JScrollPane.VERTICAL_SCROLLBAR_NEVER);
        scrollPane.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scrollPane.setPreferredSize(new Dimension(100, 342));
        scrollPane.setMinimumSize(new Dimension(100, 342));

        // Normal tekerlek dikey sayfayı kaydırsın; Shift+Tekerlek rafı yatay kaydırsın
        scrollPane.addMouseWheelListener(e -> {
            if (e.isShiftDown()) {
                JScrollBar bar = scrollPane.getHorizontalScrollBar();
                if (bar.getMaximum() > bar.getVisibleAmount()) {
                    bar.setValue(bar.getValue() + e.getWheelRotation() * 72);
                    e.consume();
                }
            } else if (getParent() != null) {
                getParent().dispatchEvent(e);
            }
        });

        leftArrow = createArrow(true);
        rightArrow = createArrow(false);
        leftArrow.addActionListener(e -> scrollBy(-260));
        rightArrow.addActionListener(e -> scrollBy(260));

        JPanel leftWrap = new JPanel(new FlowLayout(FlowLayout.CENTER, 0, 142));
        leftWrap.setOpaque(false);
        leftWrap.add(leftArrow);

        JPanel rightWrap = new JPanel(new FlowLayout(FlowLayout.CENTER, 0, 142));
        rightWrap.setOpaque(false);
        rightWrap.add(rightArrow);

        JPanel shelfBody = new JPanel(new BorderLayout(8, 0));
        shelfBody.setOpaque(false);
        shelfBody.add(leftWrap, BorderLayout.WEST);
        shelfBody.add(scrollPane, BorderLayout.CENTER);
        shelfBody.add(rightWrap, BorderLayout.EAST);

        add(headerRow, BorderLayout.NORTH);
        add(shelfBody, BorderLayout.CENTER);

        scrollPane.getViewport().addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                trackPanel.revalidate();
                updateArrowVisibility();
            }
        });
    }

    public void setCards(List<? extends JComponent> cards) {
        trackPanel.removeAll();
        if (cards != null) {
            for (JComponent card : cards) {
                trackPanel.add(card);
            }
        }
        trackPanel.revalidate();
        trackPanel.repaint();
        updateArrowVisibility();
    }

    private void scrollBy(int delta) {
        JScrollBar bar = scrollPane.getHorizontalScrollBar();
        bar.setValue(bar.getValue() + delta);
    }

    private void updateArrowVisibility() {
        int viewportW = scrollPane.getViewport().getWidth();
        int contentW = trackPanel.getNaturalContentWidth();
        boolean overflow = viewportW > 0 && contentW > viewportW + 4;
        leftArrow.setVisible(overflow);
        rightArrow.setVisible(overflow);
        revalidate();
    }

    private JButton createArrow(boolean left) {
        JButton btn = new JButton(left ? LunenIcons.chevronLeft(15, LunenTheme.PRIMARY) : LunenIcons.chevronRight(15, LunenTheme.PRIMARY)) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(getModel().isRollover() ? LunenTheme.BG_SUBTLE : LunenTheme.BG_CARD);
                g2.fillOval(1, 1, getWidth() - 2, getHeight() - 2);
                g2.setColor(LunenTheme.BORDER_STRONG);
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

    private class ShelfTrackPanel extends JPanel implements Scrollable {
        ShelfTrackPanel() {
            super(new FlowLayout(FlowLayout.LEFT, 16, 6));
            setOpaque(false);
        }

        int getNaturalContentWidth() {
            int count = getComponentCount();
            if (count == 0) return 0;
            return count * 228 + (count + 1) * 16;
        }

        @Override
        public Dimension getPreferredScrollableViewportSize() {
            return getPreferredSize();
        }

        @Override
        public int getScrollableUnitIncrement(Rectangle visibleRect, int orientation, int direction) {
            return 72;
        }

        @Override
        public int getScrollableBlockIncrement(Rectangle visibleRect, int orientation, int direction) {
            return 244;
        }

        @Override
        public boolean getScrollableTracksViewportWidth() {
            int viewportW = scrollPane != null ? scrollPane.getViewport().getWidth() : 0;
            return viewportW > 0 && getNaturalContentWidth() <= viewportW;
        }

        @Override
        public boolean getScrollableTracksViewportHeight() {
            return true;
        }
    }
}