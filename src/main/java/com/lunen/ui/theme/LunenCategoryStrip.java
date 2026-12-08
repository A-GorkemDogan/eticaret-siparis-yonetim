package com.lunen.ui.theme;

import com.lunen.model.Category;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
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
import java.util.function.Consumer;

/**
 * Dinamik kategori şeridi:
 * Kartlar ekrana sığıyorsa tam ortada simetrik dizilir; kategori sayısı artarsa veya pencere daralırsa
 * yatay kaydırma ve yan oklar otomatik aktif olur.
 */
public class LunenCategoryStrip extends JPanel {

    private final CenteringTrackPanel trackPanel;
    private final JScrollPane scrollPane;
    private final JButton leftArrow;
    private final JButton rightArrow;
    private Consumer<Category> onCategorySelect;

    public LunenCategoryStrip() {
        super(new BorderLayout(8, 0));
        setOpaque(false);
        setPreferredSize(new Dimension(100, 148));
        setMinimumSize(new Dimension(100, 148));

        trackPanel = new CenteringTrackPanel();
        scrollPane = new JScrollPane(trackPanel);
        scrollPane.setBorder(BorderFactory.createEmptyBorder());
        scrollPane.setOpaque(false);
        scrollPane.getViewport().setOpaque(false);
        scrollPane.setVerticalScrollBarPolicy(JScrollPane.VERTICAL_SCROLLBAR_NEVER);
        scrollPane.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);

        // Fare tekerleği ile yatay kaydırma
        scrollPane.addMouseWheelListener(e -> {
            JScrollBar bar = scrollPane.getHorizontalScrollBar();
            if (bar.getMaximum() > bar.getVisibleAmount()) {
                bar.setValue(bar.getValue() + e.getWheelRotation() * 48);
                e.consume();
            }
        });

        leftArrow = createArrow(true);
        rightArrow = createArrow(false);
        leftArrow.addActionListener(e -> scrollBy(-280));
        rightArrow.addActionListener(e -> scrollBy(280));

        JPanel leftWrap = new JPanel(new FlowLayout(FlowLayout.CENTER, 0, 48));
        leftWrap.setOpaque(false);
        leftWrap.add(leftArrow);

        JPanel rightWrap = new JPanel(new FlowLayout(FlowLayout.CENTER, 0, 48));
        rightWrap.setOpaque(false);
        rightWrap.add(rightArrow);

        add(leftWrap, BorderLayout.WEST);
        add(scrollPane, BorderLayout.CENTER);
        add(rightWrap, BorderLayout.EAST);

        scrollPane.getViewport().addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                trackPanel.revalidate();
                updateArrowVisibility();
            }
        });
    }

    public void setCategories(List<Category> categories) {
        trackPanel.removeAll();
        if (categories != null) {
            for (Category cat : categories) {
                trackPanel.add(createCategoryCard(cat));
            }
        }
        trackPanel.revalidate();
        trackPanel.repaint();
        updateArrowVisibility();
    }

    public void setOnCategorySelect(Consumer<Category> onCategorySelect) {
        this.onCategorySelect = onCategorySelect;
    }

    private void scrollBy(int delta) {
        JScrollBar bar = scrollPane.getHorizontalScrollBar();
        bar.setValue(bar.getValue() + delta);
    }

    private void updateArrowVisibility() {
        int viewportW = scrollPane.getViewport().getWidth();
        int contentW = trackPanel.getNaturalContentWidth();
        boolean overflow = viewportW > 0 && contentW > viewportW + 2;
        leftArrow.setVisible(overflow);
        rightArrow.setVisible(overflow);
        revalidate();
    }

    private JPanel createCategoryCard(Category cat) {
        LunenComponents.RoundedPanel card = new LunenComponents.RoundedPanel(
                new BorderLayout(0, 6), LunenTheme.RADIUS_MD, LunenTheme.BG_CARD, LunenTheme.BORDER
        );
        card.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        card.setPreferredSize(new Dimension(136, 124));
        card.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

        JLabel name = new JLabel(cat.getName(), SwingConstants.CENTER);
        name.setFont(LunenTheme.FONT_SMALL_BOLD);
        name.setForeground(LunenTheme.TEXT_PRIMARY);

        JLabel imgBox = LunenComponents.createProductImageBox(cat.getImagePath(), cat.getName(), 114, 74);

        card.add(name, BorderLayout.NORTH);
        card.add(imgBox, BorderLayout.CENTER);

        MouseAdapter interaction = new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                card.setBorderColor(LunenTheme.PRIMARY);
            }
            @Override
            public void mouseExited(MouseEvent e) {
                card.setBorderColor(LunenTheme.BORDER);
            }
            @Override
            public void mouseClicked(MouseEvent e) {
                if (onCategorySelect != null) onCategorySelect.accept(cat);
            }
        };
        card.addMouseListener(interaction);
        imgBox.addMouseListener(interaction);
        name.addMouseListener(interaction);
        return card;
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
        btn.setPreferredSize(new Dimension(32, 32));
        btn.setContentAreaFilled(false);
        btn.setBorderPainted(false);
        btn.setFocusPainted(false);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        btn.setVisible(false);
        return btn;
    }

    private class CenteringTrackPanel extends JPanel implements Scrollable {
        CenteringTrackPanel() {
            super(new FlowLayout(FlowLayout.CENTER, 12, 6));
            setOpaque(false);
        }

        int getNaturalContentWidth() {
            int count = getComponentCount();
            if (count == 0) return 0;
            return count * 136 + (count + 1) * 12;
        }

        @Override
        public Dimension getPreferredScrollableViewportSize() {
            return getPreferredSize();
        }

        @Override
        public int getScrollableUnitIncrement(Rectangle visibleRect, int orientation, int direction) {
            return 48;
        }

        @Override
        public int getScrollableBlockIncrement(Rectangle visibleRect, int orientation, int direction) {
            return 160;
        }

        @Override
        public boolean getScrollableTracksViewportWidth() {
            int viewportW = scrollPane != null ? scrollPane.getViewport().getWidth() : 0;
            // Sığıyorsa viewport genişliğini kilitle -> FlowLayout.CENTER kartları tam ortalar
            return viewportW > 0 && getNaturalContentWidth() <= viewportW;
        }

        @Override
        public boolean getScrollableTracksViewportHeight() {
            return true;
        }
    }
}