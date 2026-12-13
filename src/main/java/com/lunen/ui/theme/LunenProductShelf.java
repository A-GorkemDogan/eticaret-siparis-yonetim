package com.lunen.ui.theme;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JScrollBar;
import javax.swing.JScrollPane;
import javax.swing.JViewport;
import javax.swing.Scrollable;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.Container;
import java.awt.Cursor;
import java.awt.Dimension;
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
import java.util.List;

/**
 * Tek satırlı, kırpılma yapmayan ve üst sayfaya fare tekerleğini kesintisiz ileten LUNEN ürün rafı.
 */
public class LunenProductShelf extends JPanel {

    private static final int CARD_GAP = 16;

    private final ShelfTrackPanel trackPanel;
    private final JScrollPane scrollPane;
    private final JButton leftArrow;
    private final JButton rightArrow;

    public LunenProductShelf(String title, String actionLabel, Runnable onActionClick) {
        super(new BorderLayout(0, 14));
        setOpaque(false);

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

        trackPanel = new ShelfTrackPanel();
        scrollPane = new JScrollPane(trackPanel);
        scrollPane.setBorder(BorderFactory.createEmptyBorder());
        scrollPane.setOpaque(false);
        scrollPane.getViewport().setOpaque(false);
        scrollPane.getViewport().setScrollMode(JViewport.SIMPLE_SCROLL_MODE);
        scrollPane.setVerticalScrollBarPolicy(JScrollPane.VERTICAL_SCROLLBAR_NEVER);
        scrollPane.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scrollPane.setWheelScrollingEnabled(false);
        scrollPane.setPreferredSize(new Dimension(100, LunenProductCard.CARD_HEIGHT + 16));
        scrollPane.setMinimumSize(new Dimension(100, LunenProductCard.CARD_HEIGHT + 16));

        scrollPane.addMouseWheelListener(e -> {
            if (e.isShiftDown()) {
                JScrollBar bar = scrollPane.getHorizontalScrollBar();
                if (bar.getMaximum() > bar.getVisibleAmount()) {
                    bar.setValue(bar.getValue() + e.getWheelRotation() * 80);
                    e.consume();
                }
            } else {
                forwardWheelToParentScrollPane(e);
            }
        });

        scrollPane.getHorizontalScrollBar().addAdjustmentListener(e -> updateArrowState());

        leftArrow = createArrow(true);
        rightArrow = createArrow(false);
        int stride = LunenProductCard.CARD_WIDTH + CARD_GAP;
        leftArrow.addActionListener(e -> scrollBy(-stride));
        rightArrow.addActionListener(e -> scrollBy(stride));

        JPanel leftWrap = new JPanel(new GridBagLayout());
        leftWrap.setOpaque(false);
        leftWrap.setPreferredSize(new Dimension(40, 40));
        leftWrap.add(leftArrow);

        JPanel rightWrap = new JPanel(new GridBagLayout());
        rightWrap.setOpaque(false);
        rightWrap.setPreferredSize(new Dimension(40, 40));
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

    public void setCards(List<? extends JComponent> cards) {
        trackPanel.removeAll();
        if (cards != null && !cards.isEmpty()) {
            for (int i = 0; i < cards.size(); i++) {
                if (i > 0) {
                    trackPanel.add(Box.createHorizontalStrut(CARD_GAP));
                }
                JComponent card = cards.get(i);
                card.setAlignmentY(CENTER_ALIGNMENT);
                trackPanel.add(card);
            }
        }
        scrollPane.getHorizontalScrollBar().setValue(0);
        trackPanel.revalidate();
        trackPanel.repaint();
        updateArrowState();
    }

    private void scrollBy(int delta) {
        JScrollBar bar = scrollPane.getHorizontalScrollBar();
        int maxVal = Math.max(0, bar.getMaximum() - bar.getVisibleAmount());
        int next = Math.max(0, Math.min(maxVal, bar.getValue() + delta));
        bar.setValue(next);
        scrollPane.repaint();
    }

    private void updateArrowState() {
        JScrollBar bar = scrollPane.getHorizontalScrollBar();
        int viewportW = scrollPane.getViewport().getWidth();
        int contentW = trackPanel.getPreferredSize().width;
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
        btn.setPreferredSize(new Dimension(36, 36));
        btn.setContentAreaFilled(false);
        btn.setBorderPainted(false);
        btn.setFocusPainted(false);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        btn.setVisible(false);
        return btn;
    }

    private final class ShelfTrackPanel extends JPanel implements Scrollable {
        ShelfTrackPanel() {
            setLayout(new BoxLayout(this, BoxLayout.X_AXIS));
            setOpaque(false);
            setBorder(BorderFactory.createEmptyBorder(6, 4, 6, 4));
        }

        @Override public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
        @Override public int getScrollableUnitIncrement(Rectangle r, int o, int d) { return 80; }
        @Override public int getScrollableBlockIncrement(Rectangle r, int o, int d) {
            return LunenProductCard.CARD_WIDTH + CARD_GAP;
        }
        @Override public boolean getScrollableTracksViewportWidth() { return false; }
        @Override public boolean getScrollableTracksViewportHeight() { return true; }
    }
}