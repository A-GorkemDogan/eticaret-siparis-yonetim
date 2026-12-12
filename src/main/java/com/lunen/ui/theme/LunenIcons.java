package com.lunen.ui.theme;

import javax.imageio.ImageIO;
import javax.swing.Icon;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.net.URL;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Font bağımlılığı olmadan her DPI'da net çizilen vektör ikonlar.
 */
public final class LunenIcons {

    private static volatile BufferedImage cachedBrandLogoSource;
    private static volatile boolean brandLogoLoadAttempted = false;
    private static final Map<String, BufferedImage> scaledLogoCache = new ConcurrentHashMap<>();

    private LunenIcons() {
    }

    /**
     * /images/lunen_logo.png kaynağını yükleyip şeffaf kenar boşluklarını (alpha < 10) otomatik kırpar,
     * en-boy oranını koruyarak yüksek kaliteli bicubic filtreyle istenen yüksekliğe ölçekler.
     */
    public static Icon brandLogo(int targetHeight) {
        BufferedImage src = loadBrandLogoSource();
        if (src == null || src.getHeight() <= 0 || targetHeight <= 0) {
            return null;
        }
        int targetWidth = Math.max(1, (int) Math.round(src.getWidth() * (targetHeight / (double) src.getHeight())));
        return new Icon() {
            @Override
            public void paintIcon(Component c, Graphics g, int x, int y) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
                g2.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

                AffineTransform tx = g2.getTransform();
                double sx = tx.getScaleX();
                double sy = tx.getScaleY();
                if (sx > 0 && sy > 0 && tx.getShearX() == 0.0 && tx.getShearY() == 0.0) {
                    int physW = Math.max(1, (int) Math.round(targetWidth * sx));
                    int physH = Math.max(1, (int) Math.round(targetHeight * sy));
                    BufferedImage scaled = getProgressiveScaledLogo(src, physW, physH);
                    g2.translate(x, y);
                    g2.scale(1.0 / sx, 1.0 / sy);
                    g2.drawImage(scaled, 0, 0, null);
                } else {
                    BufferedImage scaled = getProgressiveScaledLogo(src, targetWidth, targetHeight);
                    g2.drawImage(scaled, x, y, targetWidth, targetHeight, null);
                }
                g2.dispose();
            }

            @Override
            public int getIconWidth() {
                return targetWidth;
            }

            @Override
            public int getIconHeight() {
                return targetHeight;
            }
        };
    }

    public static Icon brandWordmark(int targetHeight) {
        return brandLogo(targetHeight);
    }

    private static BufferedImage loadBrandLogoSource() {
        if (!brandLogoLoadAttempted) {
            synchronized (LunenIcons.class) {
                if (!brandLogoLoadAttempted) {
                    try {
                        URL url = LunenIcons.class.getResource("/images/lunen_logo.png");
                        if (url != null) {
                            BufferedImage raw = ImageIO.read(url);
                            if (raw != null) {
                                cachedBrandLogoSource = trimTransparentBounds(raw);
                            }
                        }
                    } catch (Exception ignored) {
                    } finally {
                        brandLogoLoadAttempted = true;
                    }
                }
            }
        }
        return cachedBrandLogoSource;
    }

    /**
     * Görselin etrafındaki şeffaf kenar boşluklarını (alpha < 10) otomatik tespit edip kırpar.
     */
    public static BufferedImage trimTransparentBounds(BufferedImage img) {
        if (img == null) {
            return null;
        }
        int w = img.getWidth();
        int h = img.getHeight();
        if (w <= 0 || h <= 0) {
            return img;
        }

        int minX = w;
        int minY = h;
        int maxX = -1;
        int maxY = -1;

        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int alpha = (img.getRGB(x, y) >>> 24) & 0xFF;
                if (alpha >= 10) {
                    if (x < minX) minX = x;
                    if (y < minY) minY = y;
                    if (x > maxX) maxX = x;
                    if (y > maxY) maxY = y;
                }
            }
        }

        if (maxX < minX || maxY < minY) {
            return img;
        }

        int cropW = maxX - minX + 1;
        int cropH = maxY - minY + 1;
        BufferedImage trimmed = new BufferedImage(cropW, cropH, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2 = trimmed.createGraphics();
        g2.drawImage(img, 0, 0, cropW, cropH, minX, minY, maxX + 1, maxY + 1, null);
        g2.dispose();
        return trimmed;
    }

    private static BufferedImage getProgressiveScaledLogo(BufferedImage src, int targetW, int targetH) {
        String key = targetW + "x" + targetH;
        return scaledLogoCache.computeIfAbsent(key, k -> {
            BufferedImage current = src;
            int w = src.getWidth();
            int h = src.getHeight();

            while (w / 2 >= targetW && h / 2 >= targetH) {
                w = Math.max(targetW, w / 2);
                h = Math.max(targetH, h / 2);
                current = resizeStep(current, w, h);
            }
            if (w != targetW || h != targetH) {
                current = resizeStep(current, targetW, targetH);
            }
            return current;
        });
    }

    private static BufferedImage resizeStep(BufferedImage img, int w, int h) {
        BufferedImage dst = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2 = dst.createGraphics();
        g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g2.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.drawImage(img, 0, 0, w, h, null);
        g2.dispose();
        return dst;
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

    public static Icon close(int size, Color color) {
        return new VectorIcon(size, size, (g2, w, h) -> {
            g2.setColor(color);
            g2.setStroke(new BasicStroke(1.7f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            int pad = Math.max(3, Math.round(w * 0.26f));
            g2.drawLine(pad, pad, w - pad, h - pad);
            g2.drawLine(w - pad, pad, pad, h - pad);
        });
    }

    public static Icon history(int size, Color color) {
        return new VectorIcon(size, size, (g2, w, h) -> {
            g2.setColor(color);
            g2.setStroke(new BasicStroke(1.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            int m = Math.max(2, Math.round(w * 0.14f));
            g2.drawOval(m, m, w - 2 * m, h - 2 * m);
            int cx = w / 2;
            int cy = h / 2;
            g2.drawLine(cx, cy, cx, Math.round(h * 0.30f));
            g2.drawLine(cx, cy, Math.round(w * 0.68f), Math.round(h * 0.58f));
        });
    }

    public static Icon grid(int size, Color color) {
        return new VectorIcon(size, size, (g2, w, h) -> {
            g2.setColor(color);
            g2.setStroke(new BasicStroke(1.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            float p = w * 0.15f;
            float g = w * 0.12f;
            float cell = (w - 2 * p - g) / 2f;
            g2.draw(new RoundRectangle2D.Float(p, p, cell, cell, 2.5f, 2.5f));
            g2.draw(new RoundRectangle2D.Float(p + cell + g, p, cell, cell, 2.5f, 2.5f));
            g2.draw(new RoundRectangle2D.Float(p, p + cell + g, cell, cell, 2.5f, 2.5f));
            g2.draw(new RoundRectangle2D.Float(p + cell + g, p + cell + g, cell, cell, 2.5f, 2.5f));
        });
    }

    public static Icon tag(int size, Color color) {
        return new VectorIcon(size, size, (g2, w, h) -> {
            g2.setColor(color);
            g2.setStroke(new BasicStroke(1.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            Path2D p = new Path2D.Float();
            p.moveTo(w * 0.16f, h * 0.16f);
            p.lineTo(w * 0.52f, h * 0.16f);
            p.lineTo(w * 0.86f, h * 0.50f);
            p.lineTo(w * 0.50f, h * 0.86f);
            p.lineTo(w * 0.16f, h * 0.52f);
            p.closePath();
            g2.draw(p);
            g2.fill(new Ellipse2D.Float(w * 0.28f, h * 0.28f, 2.5f, 2.5f));
        });
    }

    public static Icon sliders(int size, Color color) {
        return new VectorIcon(size, size, (g2, w, h) -> {
            g2.setColor(color);
            g2.setStroke(new BasicStroke(1.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            int x1 = Math.round(w * 0.14f);
            int x2 = Math.round(w * 0.86f);
            int yTop = Math.round(h * 0.30f);
            int yBot = Math.round(h * 0.70f);
            g2.drawLine(x1, yTop, x2, yTop);
            g2.drawLine(x1, yBot, x2, yBot);
            g2.setColor(LunenTheme.BG_CARD);
            g2.fillOval(Math.round(w * 0.56f) - 2, yTop - 3, 6, 6);
            g2.fillOval(Math.round(w * 0.32f) - 2, yBot - 3, 6, 6);
            g2.setColor(color);
            g2.drawOval(Math.round(w * 0.56f) - 2, yTop - 3, 6, 6);
            g2.drawOval(Math.round(w * 0.32f) - 2, yBot - 3, 6, 6);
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