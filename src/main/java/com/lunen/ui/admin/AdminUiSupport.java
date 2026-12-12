package com.lunen.ui.admin;

import com.lunen.ui.theme.LunenTheme;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.SwingConstants;
import javax.swing.table.DefaultTableCellRenderer;
import java.awt.BasicStroke;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.RenderingHints;
import java.awt.geom.RoundRectangle2D;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Yönetim panelleri (Ürün, Sipariş, Kategori, Banner) arasında tutarlı kart bölünmesi,
 * modern alt sekme kapsülleri ve rozet tablo hücreleri sağlayan yardımcı bileşenler.
 */
final class AdminUiSupport {

    private AdminUiSupport() {
    }

    /**
     * Geniş ekranda sol ve sağ kartları 20px boşlukla yan yana ve eşit tam yükseklikte hizalayan,
     * dar ekranda (< breakpointWidth) ise doğal yükseklikleriyle alt alta dizen bölünmüş düzen.
     */
    static final class AdminWorkspaceSplit extends JPanel {
        private final JComponent leftComponent;
        private final JComponent rightComponent;
        private final double leftRatio;
        private final int breakpointWidth;
        private final int gap;
        private final int minSideBySideHeight;

        AdminWorkspaceSplit(JComponent leftComponent, JComponent rightComponent,
                            double leftWeight, double rightWeight,
                            int breakpointWidth, int gap, int minSideBySideHeight) {
            super(null);
            this.leftComponent = leftComponent;
            this.rightComponent = rightComponent;
            double sum = leftWeight + rightWeight;
            this.leftRatio = sum > 0 ? (leftWeight / sum) : 0.5;
            this.breakpointWidth = breakpointWidth;
            this.gap = gap;
            this.minSideBySideHeight = minSideBySideHeight;

            setOpaque(false);
            add(leftComponent);
            add(rightComponent);
        }

        @Override
        public Dimension getPreferredSize() {
            int w = getWidth();
            if (w <= 0 && getParent() != null) {
                w = getParent().getWidth();
            }
            if (w <= 0) {
                w = breakpointWidth + 120;
            }

            if (w < breakpointWidth) {
                leftComponent.setSize(w, Math.max(1, leftComponent.getHeight()));
                rightComponent.setSize(w, Math.max(1, rightComponent.getHeight()));
                int lh = Math.max(420, leftComponent.getPreferredSize().height);
                int rh = Math.max(440, rightComponent.getPreferredSize().height);
                return new Dimension(w, lh + gap + rh);
            }

            int leftW = (int) Math.round((w - gap) * leftRatio);
            int rightW = Math.max(220, w - gap - leftW);
            leftComponent.setSize(leftW, Math.max(1, leftComponent.getHeight()));
            rightComponent.setSize(rightW, Math.max(1, rightComponent.getHeight()));
            int h = Math.max(minSideBySideHeight,
                    Math.max(leftComponent.getPreferredSize().height, rightComponent.getPreferredSize().height));
            return new Dimension(w, h);
        }

        @Override
        public Dimension getMinimumSize() {
            return new Dimension(320, minSideBySideHeight);
        }

        @Override
        public void doLayout() {
            int w = getWidth();
            int h = getHeight();
            if (w <= 0) return;

            if (w < breakpointWidth) {
                leftComponent.setSize(w, Math.max(1, leftComponent.getHeight()));
                int lh = Math.max(420, leftComponent.getPreferredSize().height);
                leftComponent.setBounds(0, 0, w, lh);
                leftComponent.doLayout();

                rightComponent.setSize(w, Math.max(1, rightComponent.getHeight()));
                int rh = Math.max(440, rightComponent.getPreferredSize().height);
                rightComponent.setBounds(0, lh + gap, w, rh);
                rightComponent.doLayout();
            } else {
                int leftW = (int) Math.round((w - gap) * leftRatio);
                int rightW = Math.max(220, w - gap - leftW);
                int targetH = Math.max(h, minSideBySideHeight);

                leftComponent.setBounds(0, 0, leftW, targetH);
                leftComponent.doLayout();

                rightComponent.setBounds(leftW + gap, 0, rightW, targetH);
                rightComponent.doLayout();
            }
        }
    }

    /**
     * Sağ detay kartlarında kaba JTabbedPane yerine kullanılan LUNEN segmentli kapsül sekme çubuğu.
     */
    static final class SegmentedSubTabs extends JPanel {
        private final JPanel barTrack;
        private final CardLayout cardLayout = new CardLayout();
        private final JPanel cardHost = new JPanel(cardLayout);
        private final Map<String, SegmentButton> buttons = new LinkedHashMap<>();
        private String selectedKey;

        SegmentedSubTabs() {
            super(new java.awt.BorderLayout(0, 12));
            setOpaque(false);

            barTrack = new JPanel(new GridLayout(1, 0, 4, 0)) {
                @Override
                protected void paintComponent(Graphics g) {
                    Graphics2D g2 = (Graphics2D) g.create();
                    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    RoundRectangle2D rect = new RoundRectangle2D.Float(0.5f, 0.5f, getWidth() - 1f, getHeight() - 1f, 12, 12);
                    g2.setColor(LunenTheme.BG_SUBTLE);
                    g2.fill(rect);
                    g2.setColor(LunenTheme.BORDER);
                    g2.setStroke(new BasicStroke(1f));
                    g2.draw(rect);
                    g2.dispose();
                    super.paintComponent(g);
                }
            };
            barTrack.setOpaque(false);
            barTrack.setBorder(BorderFactory.createEmptyBorder(4, 4, 4, 4));

            cardHost.setOpaque(false);

            add(barTrack, java.awt.BorderLayout.NORTH);
            add(cardHost, java.awt.BorderLayout.CENTER);
        }

        void addSubTab(String key, String title, JComponent content) {
            SegmentButton btn = new SegmentButton(title);
            btn.addActionListener(e -> selectSubTab(key));
            buttons.put(key, btn);
            barTrack.add(btn);
            cardHost.add(content, key);
            if (selectedKey == null) {
                selectSubTab(key);
            }
        }

        void selectSubTab(String key) {
            if (!buttons.containsKey(key)) return;
            this.selectedKey = key;
            cardLayout.show(cardHost, key);
            for (Map.Entry<String, SegmentButton> entry : buttons.entrySet()) {
                entry.getValue().setActive(entry.getKey().equals(key));
            }
            barTrack.repaint();
        }

        void setSubTabTitle(String key, String newTitle) {
            SegmentButton btn = buttons.get(key);
            if (btn != null) {
                btn.setText(newTitle);
            }
        }

        private static final class SegmentButton extends JButton {
            private boolean active = false;

            SegmentButton(String text) {
                super(text);
                setFont(LunenTheme.FONT_SMALL_BOLD);
                setForeground(LunenTheme.TEXT_SECONDARY);
                setOpaque(false);
                setContentAreaFilled(false);
                setBorderPainted(false);
                setFocusPainted(false);
                setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
                setBorder(BorderFactory.createEmptyBorder(7, 8, 7, 8));
            }

            void setActive(boolean active) {
                this.active = active;
                setForeground(active ? Color.WHITE : LunenTheme.TEXT_SECONDARY);
                repaint();
            }

            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                RoundRectangle2D pill = new RoundRectangle2D.Float(0.5f, 0.5f, getWidth() - 1f, getHeight() - 1f, 9, 9);
                if (active) {
                    g2.setColor(LunenTheme.PRIMARY);
                    g2.fill(pill);
                    setForeground(Color.WHITE);
                } else if (getModel().isRollover()) {
                    g2.setColor(LunenTheme.BG_CARD);
                    g2.fill(pill);
                    setForeground(LunenTheme.TEXT_PRIMARY);
                } else {
                    setForeground(LunenTheme.TEXT_SECONDARY);
                }
                g2.dispose();
                super.paintComponent(g);
            }
        }
    }

    /**
     * Tablo hücresinin arka planını boyamadan ortada zarif yuvarlatılmış durum rozeti çizen hücre yorumlayıcısı.
     */
    abstract static class PillBadgeCellRenderer extends DefaultTableCellRenderer {
        private Color pillBg = LunenTheme.BG_SUBTLE;
        private Color pillFg = LunenTheme.TEXT_PRIMARY;
        private String pillText = "";

        protected abstract BadgeStyle resolveStyle(Object value);

        record BadgeStyle(String text, Color bg, Color fg) {
        }

        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected,
                                                       boolean hasFocus, int row, int column) {
            JLabel lbl = (JLabel) super.getTableCellRendererComponent(table, "", isSelected, hasFocus, row, column);
            lbl.setHorizontalAlignment(SwingConstants.CENTER);
            BadgeStyle style = resolveStyle(value);
            this.pillText = style.text();
            this.pillBg = style.bg();
            this.pillFg = style.fg();
            if (!isSelected) {
                lbl.setBackground(LunenTheme.BG_CARD);
            }
            return lbl;
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            if (pillText == null || pillText.isEmpty()) return;

            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setFont(LunenTheme.FONT_SMALL_BOLD);
            FontMetrics fm = g2.getFontMetrics();
            int textW = fm.stringWidth(pillText);
            int pillW = Math.min(getWidth() - 8, textW + 18);
            int pillH = 22;
            int x = (getWidth() - pillW) / 2;
            int y = (getHeight() - pillH) / 2;

            g2.setColor(pillBg);
            g2.fill(new RoundRectangle2D.Float(x, y, pillW, pillH, 11, 11));

            g2.setColor(pillFg);
            int tx = x + Math.max(4, (pillW - textW) / 2);
            int ty = y + ((pillH - fm.getHeight()) / 2) + fm.getAscent();
            g2.drawString(pillText, tx, ty);
            g2.dispose();
        }
    }

    static DefaultTableCellRenderer centeredCellRenderer() {
        DefaultTableCellRenderer r = new DefaultTableCellRenderer();
        r.setHorizontalAlignment(SwingConstants.CENTER);
        return r;
    }
}
