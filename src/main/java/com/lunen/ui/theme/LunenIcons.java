package com.lunen.ui.theme;

import javax.swing.Icon;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;

/**
 * Font bağımlılığı olmadan her DPI'da net çizilen vektör ikonlar.
 */
public final class LunenIcons {

    private LunenIcons() {
    }

    public static Icon logo(int size, Color color) {
        return new VectorIcon(size, size, (g2, w, h) -> {
            g2.setColor(color);
            g2.fill(new RoundRectangle2D.Float(1, 1, w - 2, h - 2, 6, 6));
            g2.setColor(Color.WHITE);
            g2.setStroke(new BasicStroke(2.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g2.drawLine(w / 3, h / 4 + 1, w / 3, h - h / 4 - 1);
            g2.drawLine(w / 3, h - h / 4 - 1, w - w / 3 + 1, h - h / 4 - 1);
        });
    }

    public static Icon chevronDown(int size, Color color) {
        return new VectorIcon(size, size, (g2, w, h) -> {
            g2.setColor(color);
            g2.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            Path2D p = new Path2D.Float();
            p.moveTo(w * 0.22f, h * 0.36f);
            p.lineTo(w * 0.50f, h * 0.66f);
            p.lineTo(w * 0.78f, h * 0.36f);
            g2.draw(p);
        });
    }

    public static Icon chevronUp(int size, Color color) {
        return new VectorIcon(size, size, (g2, w, h) -> {
            g2.setColor(color);
            g2.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            Path2D p = new Path2D.Float();
            p.moveTo(w * 0.22f, h * 0.64f);
            p.lineTo(w * 0.50f, h * 0.34f);
            p.lineTo(w * 0.78f, h * 0.64f);
            g2.draw(p);
        });
    }

    public static Icon chevronLeft(int size, Color color) {
        return new VectorIcon(size, size, (g2, w, h) -> {
            g2.setColor(color);
            g2.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            Path2D p = new Path2D.Float();
            p.moveTo(w * 0.64f, h * 0.20f);
            p.lineTo(w * 0.34f, h * 0.50f);
            p.lineTo(w * 0.64f, h * 0.80f);
            g2.draw(p);
        });
    }

    public static Icon chevronRight(int size, Color color) {
        return new VectorIcon(size, size, (g2, w, h) -> {
            g2.setColor(color);
            g2.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            Path2D p = new Path2D.Float();
            p.moveTo(w * 0.36f, h * 0.20f);
            p.lineTo(w * 0.66f, h * 0.50f);
            p.lineTo(w * 0.36f, h * 0.80f);
            g2.draw(p);
        });
    }

    public static Icon search(int size, Color color) {
        return new VectorIcon(size, size, (g2, w, h) -> {
            g2.setColor(color);
            g2.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            float r = w * 0.56f;
            g2.draw(new Ellipse2D.Float(w * 0.14f, h * 0.14f, r, r));
            g2.drawLine(Math.round(w * 0.64f), Math.round(h * 0.64f), Math.round(w * 0.88f), Math.round(h * 0.88f));
        });
    }

    public static Icon bag(int size, Color color) {
        return new VectorIcon(size, size, (g2, w, h) -> {
            g2.setColor(color);
            g2.setStroke(new BasicStroke(1.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g2.draw(new RoundRectangle2D.Float(w * 0.16f, h * 0.32f, w * 0.68f, h * 0.58f, 4, 4));
            g2.drawArc(Math.round(w * 0.32f), Math.round(h * 0.10f), Math.round(w * 0.36f), Math.round(h * 0.42f), 0, 180);
        });
    }

    public static Icon user(int size, Color color) {
        return new VectorIcon(size, size, (g2, w, h) -> {
            g2.setColor(color);
            g2.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            float head = w * 0.34f;
            g2.draw(new Ellipse2D.Float((w - head) / 2f, h * 0.14f, head, head));
            g2.drawArc(Math.round(w * 0.16f), Math.round(h * 0.54f), Math.round(w * 0.68f), Math.round(h * 0.56f), 0, 180);
        });
    }

    public static Icon star(int size, Color color, boolean filled) {
        return new VectorIcon(size, size, (g2, w, h) -> {
            Path2D star = new Path2D.Double();
            double cx = w / 2.0;
            double cy = h / 2.0;
            double outer = w * 0.44;
            double inner = outer * 0.45;
            for (int i = 0; i < 10; i++) {
                double angle = Math.toRadians(-90 + i * 36);
                double r = (i % 2 == 0) ? outer : inner;
                double x = cx + Math.cos(angle) * r;
                double y = cy + Math.sin(angle) * r;
                if (i == 0) star.moveTo(x, y);
                else star.lineTo(x, y);
            }
            star.closePath();
            g2.setColor(color);
            if (filled) {
                g2.fill(star);
            } else {
                g2.setStroke(new BasicStroke(1.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g2.draw(star);
            }
        });
    }

    public static Icon heart(int size, Color color, boolean filled) {
        return new VectorIcon(size, size, (g2, w, h) -> {
            Path2D heart = new Path2D.Double();
            double cx = w / 2.0;
            heart.moveTo(cx, h * 0.84);
            heart.curveTo(w * 0.10, h * 0.58, w * 0.08, h * 0.20, cx, h * 0.34);
            heart.curveTo(w * 0.92, h * 0.20, w * 0.90, h * 0.58, cx, h * 0.84);
            heart.closePath();
            g2.setColor(color);
            if (filled) {
                g2.fill(heart);
            } else {
                g2.setStroke(new BasicStroke(1.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g2.draw(heart);
            }
        });
    }

    public static Icon trash(int size, Color color) {
        return new VectorIcon(size, size, (g2, w, h) -> {
            g2.setColor(color);
            g2.setStroke(new BasicStroke(1.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            // Üst kapak çizgisi ve tutamaç
            g2.drawLine(Math.round(w * 0.16f), Math.round(h * 0.26f), Math.round(w * 0.84f), Math.round(h * 0.26f));
            g2.draw(new RoundRectangle2D.Float(w * 0.36f, h * 0.12f, w * 0.28f, h * 0.14f, 2, 2));
            // Gövde
            Path2D body = new Path2D.Float();
            body.moveTo(w * 0.24f, h * 0.28f);
            body.lineTo(w * 0.29f, h * 0.84f);
            body.quadTo(w * 0.30f, h * 0.90f, w * 0.37f, h * 0.90f);
            body.lineTo(w * 0.63f, h * 0.90f);
            body.quadTo(w * 0.70f, h * 0.90f, w * 0.71f, h * 0.84f);
            body.lineTo(w * 0.76f, h * 0.28f);
            g2.draw(body);
            // İç dikey çizgiler
            g2.drawLine(Math.round(w * 0.42f), Math.round(h * 0.42f), Math.round(w * 0.43f), Math.round(h * 0.76f));
            g2.drawLine(Math.round(w * 0.58f), Math.round(h * 0.42f), Math.round(w * 0.57f), Math.round(h * 0.76f));
        });
    }

    @FunctionalInterface
    private interface Painter {
        void paint(Graphics2D g2, int w, int h);
    }

    private static class VectorIcon implements Icon {
        private final int width;
        private final int height;
        private final Painter painter;

        VectorIcon(int width, int height, Painter painter) {
            this.width = width;
            this.height = height;
            this.painter = painter;
        }

        @Override
        public void paintIcon(Component c, Graphics g, int x, int y) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.translate(x, y);
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            painter.paint(g2, width, height);
            g2.dispose();
        }

        @Override
        public int getIconWidth() {
            return width;
        }

        @Override
        public int getIconHeight() {
            return height;
        }
    }
}