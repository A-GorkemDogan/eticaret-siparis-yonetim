package com.lunen.ui.theme;

import javax.swing.Icon;
import javax.swing.JComponent;
import javax.swing.Timer;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;

/**
 * Sabit yükseklikli, animasyonlu bölünmüş kapsül bileşeni.
 * Örn: [ 3.699,00 TL | Sepete Ekle ] veya [ Sepetim | (çanta) 2 ]
 */
public class LunenSplitCapsule extends JComponent {

    private String leftText;
    private String rightText;
    private Icon rightIcon;
    private final double leftRatio;
    private final int fixedHeight;
    private final int maxWidth;
    private final int cornerRadius;

    private final Font leftFont;
    private final Font rightFont;
    private Color leftBg = LunenTheme.BG_CARD;
    private Color rightBg = LunenTheme.PRIMARY;
    private Color rightHoverBg = new Color(0x3F, 0x3F, 0x46); // Minimal koyu slate hover

    private boolean hovered = false;
    private boolean pressed = false;
    private float animProgress = 0.0f;
    private final Timer animTimer;
    private Runnable onClick;

    public LunenSplitCapsule(String leftText, String rightText, double leftRatio, int height, int cornerRadius) {
        this(leftText, rightText, leftRatio, height >= 42 ? 360 : 128, height >= 42 ? 440 : 140, height, cornerRadius);
    }

    public LunenSplitCapsule(String leftText, String rightText, double leftRatio,
                             int preferredWidth, int maxWidth, int height, int cornerRadius) {
        this.leftText = leftText;
        this.rightText = rightText;
        this.leftRatio = leftRatio;
        this.fixedHeight = height;
        this.maxWidth = maxWidth;
        this.cornerRadius = cornerRadius;
        this.leftFont = height >= 42 ? LunenTheme.FONT_PRICE : LunenTheme.FONT_SMALL_BOLD;
        this.rightFont = height >= 42 ? LunenTheme.FONT_H3 : LunenTheme.FONT_SMALL_BOLD;

        setOpaque(false);
        setAlignmentX(LEFT_ALIGNMENT);
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        setMinimumSize(new Dimension(Math.min(preferredWidth, 112), fixedHeight));
        setPreferredSize(new Dimension(preferredWidth, fixedHeight));
        setMaximumSize(new Dimension(maxWidth, fixedHeight));

        animTimer = new Timer(16, e -> stepAnimation());

        addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                if (isEnabled()) {
                    hovered = true;
                    animTimer.start();
                }
            }

            @Override
            public void mouseExited(MouseEvent e) {
                hovered = false;
                pressed = false;
                animTimer.start();
            }

            @Override
            public void mousePressed(MouseEvent e) {
                if (isEnabled()) {
                    pressed = true;
                    repaint();
                }
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                boolean wasPressed = pressed;
                pressed = false;
                repaint();
                if (isEnabled() && wasPressed && contains(e.getPoint()) && onClick != null) {
                    onClick.run();
                }
            }
        });
    }

    @Override
    public Dimension getMaximumSize() {
        return new Dimension(maxWidth, fixedHeight);
    }

    @Override
    public Dimension getPreferredSize() {
        Dimension d = super.getPreferredSize();
        return new Dimension(Math.min(d.width, maxWidth), fixedHeight);
    }

    private void stepAnimation() {
        float target = hovered ? 1.0f : 0.0f;
        float speed = 0.16f;
        if (Math.abs(animProgress - target) <= speed) {
            animProgress = target;
            animTimer.stop();
        } else {
            animProgress += (target > animProgress) ? speed : -speed;
        }
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        int w = getWidth();
        int h = getHeight();
        int arc = Math.min(cornerRadius, h - 2);

        RoundRectangle2D outerShape = new RoundRectangle2D.Float(1, 1, w - 2, h - 2, arc, arc);
        g2.setClip(outerShape);

        // Sol arka plan
        g2.setColor(isEnabled() ? leftBg : LunenTheme.BG_SUBTLE);
        g2.fillRect(0, 0, w, h);

        // Hover sırasında yumuşak ayraç kayması
        int maxShift = Math.min(10, Math.max(3, w / 32));
        int splitX = (int) Math.round(w * leftRatio) - Math.round(animProgress * maxShift);
        splitX = Math.max(52, Math.min(w - 42, splitX));

        Color activeRightColor;
        if (!isEnabled()) {
            activeRightColor = LunenTheme.TEXT_MUTED;
        } else if (pressed) {
            activeRightColor = LunenTheme.PRIMARY;
        } else {
            activeRightColor = blend(rightBg, rightHoverBg, animProgress);
        }

        g2.setColor(activeRightColor);
        g2.fillRoundRect(splitX, 1, w - splitX + arc / 2, h - 2, arc, arc);

        // Sol metin
        g2.setFont(leftFont);
        g2.setColor(isEnabled() ? LunenTheme.TEXT_PRIMARY : LunenTheme.TEXT_MUTED);
        drawCenteredText(g2, leftText, 4, splitX - 4, h);

        // Sağ içerik (ikon + metin veya sadece metin)
        g2.setFont(rightFont);
        g2.setColor(Color.WHITE);
        drawRightContent(g2, splitX + 2, w - splitX - 4, h);

        // Dış kenarlık
        g2.setClip(null);
        g2.setColor(isEnabled() ? blend(LunenTheme.BORDER_STRONG, activeRightColor, animProgress) : LunenTheme.BORDER);
        g2.setStroke(new BasicStroke(1.2f));
        g2.draw(outerShape);

        g2.dispose();
    }

    private void drawRightContent(Graphics2D g2, int startX, int boxWidth, int boxHeight) {
        FontMetrics fm = g2.getFontMetrics();
        int textW = (rightText != null) ? fm.stringWidth(rightText) : 0;
        int iconW = (rightIcon != null) ? rightIcon.getIconWidth() : 0;
        int gap = (rightIcon != null && rightText != null && !rightText.isEmpty()) ? 5 : 0;
        int totalW = iconW + gap + textW;

        int x = startX + Math.max(3, (boxWidth - totalW) / 2);
        if (rightIcon != null) {
            int iy = (boxHeight - rightIcon.getIconHeight()) / 2;
            rightIcon.paintIcon(this, g2, x, iy);
            x += iconW + gap;
        }
        if (rightText != null && !rightText.isEmpty()) {
            int y = (boxHeight - fm.getHeight()) / 2 + fm.getAscent();
            g2.drawString(rightText, x, y);
        }
    }

    private void drawCenteredText(Graphics2D g2, String text, int startX, int boxWidth, int boxHeight) {
        if (text == null || text.isEmpty()) {
            return;
        }
        FontMetrics fm = g2.getFontMetrics();
        int textWidth = fm.stringWidth(text);
        int x = startX + Math.max(4, (boxWidth - textWidth) / 2);
        int y = (boxHeight - fm.getHeight()) / 2 + fm.getAscent();
        g2.drawString(text, x, y);
    }

    private static Color blend(Color c1, Color c2, float ratio) {
        float r = Math.max(0f, Math.min(1f, ratio));
        return new Color(
                Math.round(c1.getRed() * (1 - r) + c2.getRed() * r),
                Math.round(c1.getGreen() * (1 - r) + c2.getGreen() * r),
                Math.round(c1.getBlue() * (1 - r) + c2.getBlue() * r)
        );
    }

    public void setLeftText(String leftText) {
        this.leftText = leftText;
        repaint();
    }

    public void setRightText(String rightText) {
        this.rightText = rightText;
        repaint();
    }

    public void setRightIcon(Icon rightIcon) {
        this.rightIcon = rightIcon;
        repaint();
    }

    public void setRightColors(Color normalBg, Color hoverBg) {
        this.rightBg = normalBg;
        this.rightHoverBg = hoverBg;
        repaint();
    }

    public void setOnClick(Runnable onClick) {
        this.onClick = onClick;
    }

    @Override
    public void setEnabled(boolean enabled) {
        super.setEnabled(enabled);
        setCursor(enabled ? Cursor.getPredefinedCursor(Cursor.HAND_CURSOR) : Cursor.getDefaultCursor());
        if (!enabled) {
            hovered = false;
            pressed = false;
            animProgress = 0f;
            animTimer.stop();
        }
        repaint();
    }
}