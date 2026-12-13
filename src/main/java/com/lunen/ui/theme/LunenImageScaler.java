package com.lunen.ui.theme;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Transparency;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Yüksek çözünürlüklü ürün ve kategori görsellerini küçük alanlarda pikselleşme (aliasing)
 * olmadan, ekranın HiDPI ölçeğine uygun ve önbellekli şekilde çizen yardımcı sınıf.
 */
public final class LunenImageScaler {

    private static final Map<BufferedImage, Map<Long, BufferedImage>> CACHE = new WeakHashMap<>();

    private LunenImageScaler() {
    }

    /** Görseli kırpmadan (contain) alan içine pürüzsüz ve keskin şekilde çizer. */
    public static void drawContain(Graphics2D g2, BufferedImage img, int areaW, int areaH, int pad) {
        if (img == null || img.getWidth() <= 0 || img.getHeight() <= 0) return;
        int availW = Math.max(1, areaW - pad * 2);
        int availH = Math.max(1, areaH - pad * 2);
        double scale = Math.min((double) availW / img.getWidth(), (double) availH / img.getHeight());
        int dw = Math.max(1, (int) Math.round(img.getWidth() * scale));
        int dh = Math.max(1, (int) Math.round(img.getHeight() * scale));
        int dx = (areaW - dw) / 2;
        int dy = (areaH - dh) / 2;
        drawScaled(g2, img, dx, dy, dw, dh);
    }

    /** Görseli alanı uçtan uca kaplayacak şekilde (cover) pürüzsüz çizer. */
    public static void drawCover(Graphics2D g2, BufferedImage img, int areaW, int areaH) {
        if (img == null || img.getWidth() <= 0 || img.getHeight() <= 0) return;
        double scale = Math.max((double) areaW / img.getWidth(), (double) areaH / img.getHeight());
        int dw = Math.max(1, (int) Math.round(img.getWidth() * scale));
        int dh = Math.max(1, (int) Math.round(img.getHeight() * scale));
        int dx = (areaW - dw) / 2;
        int dy = (areaH - dh) / 2;
        drawScaled(g2, img, dx, dy, dw, dh);
    }

    /** JLabel / ImageIcon kullanılan yerler için kademeli küçültülmüş BufferedImage döndürür. */
    public static BufferedImage scaleContain(BufferedImage img, int maxW, int maxH) {
        if (img == null || img.getWidth() <= 0 || img.getHeight() <= 0 || maxW <= 0 || maxH <= 0) {
            return img;
        }
        double scale = Math.min((double) maxW / img.getWidth(), (double) maxH / img.getHeight());
        int dw = Math.max(1, (int) Math.round(img.getWidth() * scale));
        int dh = Math.max(1, (int) Math.round(img.getHeight() * scale));
        return getOrCreateScaled(img, dw, dh);
    }

    private static void drawScaled(Graphics2D g2, BufferedImage src, int dx, int dy, int dw, int dh) {
        AffineTransform tx = g2.getTransform();
        double scaleX = Math.max(1.0, Math.min(3.0, Math.hypot(tx.getScaleX(), tx.getShearY())));
        double scaleY = Math.max(1.0, Math.min(3.0, Math.hypot(tx.getScaleY(), tx.getShearX())));

        int physW = Math.max(1, (int) Math.round(dw * scaleX));
        int physH = Math.max(1, (int) Math.round(dh * scaleY));

        BufferedImage toDraw = (physW < src.getWidth() || physH < src.getHeight())
                ? getOrCreateScaled(src, Math.min(physW, src.getWidth()), Math.min(physH, src.getHeight()))
                : src;

        g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g2.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g2.drawImage(toDraw, dx, dy, dw, dh, null);
    }

    private static BufferedImage getOrCreateScaled(BufferedImage src, int targetW, int targetH) {
        if (src.getWidth() == targetW && src.getHeight() == targetH) {
            return src;
        }
        long key = (((long) targetW) << 32) | (targetH & 0xFFFFFFFFL);
        synchronized (CACHE) {
            Map<Long, BufferedImage> perImage = CACHE.get(src);
            if (perImage != null) {
                BufferedImage cached = perImage.get(key);
                if (cached != null) {
                    return cached;
                }
            }
        }

        BufferedImage scaled = scaleProgressive(src, targetW, targetH);

        synchronized (CACHE) {
            Map<Long, BufferedImage> perImage = CACHE.computeIfAbsent(src, k -> new HashMap<>());
            if (perImage.size() >= 6) {
                perImage.clear();
            }
            perImage.put(key, scaled);
        }
        return scaled;
    }

    /**
     * Her adımda en fazla yarıya indirerek (progressive halving) tüm kaynak piksellerin
     * yumuşak ortalamasını alır; tek adımda küçültmedeki tırtıklanmayı ortadan kaldırır.
     */
    private static BufferedImage scaleProgressive(BufferedImage src, int targetW, int targetH) {
        int curW = src.getWidth();
        int curH = src.getHeight();
        int type = (src.getTransparency() == Transparency.OPAQUE)
                ? BufferedImage.TYPE_INT_RGB
                : BufferedImage.TYPE_INT_ARGB;

        if (curW <= targetW && curH <= targetH) {
            BufferedImage dst = new BufferedImage(targetW, targetH, type);
            Graphics2D g2 = dst.createGraphics();
            g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            g2.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.drawImage(src, 0, 0, targetW, targetH, null);
            g2.dispose();
            return dst;
        }

        BufferedImage current = src;
        while (curW != targetW || curH != targetH) {
            if (curW > targetW) {
                curW = Math.max(targetW, curW / 2);
            } else {
                curW = targetW;
            }
            if (curH > targetH) {
                curH = Math.max(targetH, curH / 2);
            } else {
                curH = targetH;
            }

            BufferedImage step = new BufferedImage(curW, curH, type);
            Graphics2D g2 = step.createGraphics();
            g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g2.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.drawImage(current, 0, 0, curW, curH, null);
            g2.dispose();
            current = step;
        }
        return current;
    }
}