package com.lunen.ui.theme;

import javax.imageio.ImageIO;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JPanel;
import javax.swing.Timer;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.net.URL;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Otomatik ve manuel yumuşak kayma animasyonlu LUNEN duyuru / kampanya banner'ı.
 */
public class LunenHeroBanner extends JPanel {

    public static class HeroSlide {
        private final String title;
        private final String subtitle;
        private final String imagePath;
        private final Runnable onClick;

        public HeroSlide(String title, String subtitle, String imagePath, Runnable onClick) {
            this.title = title;
            this.subtitle = subtitle;
            this.imagePath = imagePath;
            this.onClick = onClick;
        }

        public String getTitle() { return title; }
        public String getSubtitle() { return subtitle; }
        public String getImagePath() { return imagePath; }
        public Runnable getOnClick() { return onClick; }
    }

    private static final int ANIM_FPS_DELAY = 16;   // ~60 FPS
    private static final long ANIM_DURATION_MS = 380L;

    private final List<HeroSlide> slides = new ArrayList<>();
    private final Map<String, BufferedImage> imageCache = new HashMap<>();

    private int currentIndex = 0;
    private int previousIndex = 0;
    private int slideDirection = 1; // +1: sağdan sola (sonraki), -1: soldan sağa (önceki)

    private boolean animating = false;
    private long animStartTime = 0L;
    private float animProgress = 1.0f;

    private boolean hovered = false;
    private int autoSlideDelayMs = 5000;

    private final Timer animTimer;
    private final Timer autoSlideTimer;

    private final JButton prevBtn;
    private final JButton nextBtn;
    private final JPanel dotsPanel;

    private final MouseAdapter hoverMonitor = new MouseAdapter() {
        @Override
        public void mouseEntered(MouseEvent e) {
            hovered = true;
            autoSlideTimer.stop();
        }

        @Override
        public void mouseExited(MouseEvent e) {
            // Fare banner içindeki başka bir alt bileşene geçtiyse duraklatmayı bozma
            if (LunenHeroBanner.this.getMousePosition(true) == null) {
                hovered = false;
                restartAutoSlideIfEligible();
            }
        }
    };

    public LunenHeroBanner() {
        super(null);
        setOpaque(false);
        setPreferredSize(new Dimension(100, 260));
        setMinimumSize(new Dimension(100, 260));

        prevBtn = createCircleArrowButton(false);
        prevBtn.addActionListener(e -> goToPrevious());

        nextBtn = createCircleArrowButton(true);
        nextBtn.addActionListener(e -> goToNext());

        dotsPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 7, 0));
        dotsPanel.setOpaque(false);

        add(prevBtn);
        add(nextBtn);
        add(dotsPanel);

        animTimer = new Timer(ANIM_FPS_DELAY, e -> stepAnimation());
        autoSlideTimer = new Timer(autoSlideDelayMs, e -> goToNext());
        autoSlideTimer.setRepeats(true);

        addMouseListener(hoverMonitor);
        prevBtn.addMouseListener(hoverMonitor);
        nextBtn.addMouseListener(hoverMonitor);
        dotsPanel.addMouseListener(hoverMonitor);

        addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (slides.isEmpty() || currentIndex < 0 || currentIndex >= slides.size()) return;
                Runnable action = slides.get(currentIndex).getOnClick();
                if (action != null) {
                    action.run();
                }
            }
        });
    }

    public void setSlides(List<HeroSlide> newSlides) {
        stopTimers();
        slides.clear();
        imageCache.clear();
        if (newSlides != null) {
            slides.addAll(newSlides);
            for (HeroSlide slide : slides) {
                preloadImage(slide.getImagePath());
            }
        }

        currentIndex = 0;
        previousIndex = 0;
        animating = false;
        animProgress = 1.0f;

        boolean multi = slides.size() > 1;
        prevBtn.setVisible(multi);
        nextBtn.setVisible(multi);
        dotsPanel.setVisible(multi);

        rebuildDots();
        updateCursorForCurrentSlide();
        restartAutoSlideIfEligible();
        revalidate();
        repaint();
    }

    /** Otomatik geçiş süresini milisaniye cinsinden ayarlar (varsayılan 5000 ms). */
    public void setAutoSlideDelay(int millis) {
        this.autoSlideDelayMs = Math.max(1500, millis);
        autoSlideTimer.setDelay(this.autoSlideDelayMs);
        autoSlideTimer.setInitialDelay(this.autoSlideDelayMs);
        restartAutoSlideIfEligible();
    }

    public void goToNext() {
        if (slides.size() <= 1) return;
        int target = (currentIndex + 1) % slides.size();
        transitionTo(target, 1);
    }

    public void goToPrevious() {
        if (slides.size() <= 1) return;
        int target = (currentIndex - 1 + slides.size()) % slides.size();
        transitionTo(target, -1);
    }

    public void goToSlide(int targetIndex) {
        if (slides.size() <= 1 || targetIndex < 0 || targetIndex >= slides.size() || targetIndex == currentIndex) {
            return;
        }
        int direction = targetIndex > currentIndex ? 1 : -1;
        transitionTo(targetIndex, direction);
    }

    private void transitionTo(int targetIndex, int direction) {
        previousIndex = currentIndex;
        currentIndex = targetIndex;
        slideDirection = direction;
        animating = true;
        animProgress = 0.0f;
        animStartTime = System.nanoTime();

        updateDotsAppearance();
        updateCursorForCurrentSlide();

        if (!animTimer.isRunning()) {
            animTimer.start();
        }
        restartAutoSlideIfEligible();
        repaint();
    }

    private void stepAnimation() {
        long elapsedMs = (System.nanoTime() - animStartTime) / 1_000_000L;
        float t = Math.min(1.0f, (float) elapsedMs / ANIM_DURATION_MS);
        animProgress = t;

        if (t >= 1.0f) {
            animating = false;
            animTimer.stop();
        }
        repaint();
    }

    private void restartAutoSlideIfEligible() {
        if (slides.size() > 1 && isDisplayable() && !hovered) {
            autoSlideTimer.restart();
        } else {
            autoSlideTimer.stop();
        }
    }

    private void stopTimers() {
        animTimer.stop();
        autoSlideTimer.stop();
    }

    @Override
    public void addNotify() {
        super.addNotify();
        restartAutoSlideIfEligible();
    }

    @Override
    public void removeNotify() {
        stopTimers();
        super.removeNotify();
    }

    @Override
    public void doLayout() {
        int w = getWidth();
        int h = getHeight();
        int btnSize = 38;
        int sideMargin = 18;
        int centerY = (h - btnSize) / 2;

        prevBtn.setBounds(sideMargin, centerY, btnSize, btnSize);
        nextBtn.setBounds(Math.max(sideMargin, w - sideMargin - btnSize), centerY, btnSize, btnSize);

        int dotsH = 20;
        dotsPanel.setBounds(0, h - dotsH - 14, w, dotsH);
        dotsPanel.doLayout();
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;

        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);

        int arc = LunenTheme.RADIUS_LG * 2;
        Shape clipShape = new RoundRectangle2D.Float(0, 0, w - 1f, h - 1f, arc, arc);
        g2.setClip(clipShape);

        // Taban kart rengi
        g2.setColor(LunenTheme.BG_CARD);
        g2.fillRect(0, 0, w, h);

        if (!slides.isEmpty()) {
            if (animating && previousIndex != currentIndex) {
                float eased = easeOutCubic(animProgress);
                int oldOffsetX = Math.round(-slideDirection * eased * w);
                int newOffsetX = Math.round(slideDirection * (1.0f - eased) * w);

                paintSlide(g2, slides.get(previousIndex), oldOffsetX, w, h);
                paintSlide(g2, slides.get(currentIndex), newOffsetX, w, h);
            } else {
                paintSlide(g2, slides.get(currentIndex), 0, w, h);
            }
        }

        g2.dispose();
    }

    @Override
    protected void paintChildren(Graphics g) {
        super.paintChildren(g);
        int w = getWidth();
        int h = getHeight();
        if (w <= 1 || h <= 1) return;

        // Yuvarlatılmış dış çerçeve her zaman görsellerin üstünde temiz kalır
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        int arc = LunenTheme.RADIUS_LG * 2;
        g2.setColor(LunenTheme.BORDER);
        g2.setStroke(new BasicStroke(1f));
        g2.draw(new RoundRectangle2D.Float(0.5f, 0.5f, w - 1f, h - 1f, arc, arc));
        g2.dispose();
    }

    private void paintSlide(Graphics2D g2, HeroSlide slide, int offsetX, int w, int h) {
        BufferedImage img = slide.getImagePath() != null ? imageCache.get(slide.getImagePath()) : null;
        boolean hasImage = img != null;

        if (hasImage) {
            drawCoverImage(g2, img, offsetX, 0, w, h);
            // Görsel üzerinde yazıların okunaklı kalması için yumuşak koyu karartma
            GradientPaint scrim = new GradientPaint(
                    offsetX, 0, new Color(0x18, 0x18, 0x1B, 175),
                    offsetX, h, new Color(0x18, 0x18, 0x1B, 125)
            );
            g2.setPaint(scrim);
            g2.fillRect(offsetX, 0, w, h);
        } else {
            g2.setColor(LunenTheme.BG_CARD);
            g2.fillRect(offsetX, 0, w, h);
        }

        // Başlık ve alt metin (ok butonlarına çarpmadan ortalanır ve gerekirse alt satıra sarar)
        int maxTextWidth = Math.max(220, w - 160);
        int centerX = offsetX + w / 2;

        Font titleFont = new Font("Segoe UI", Font.BOLD, 24);
        Font subtitleFont = LunenTheme.FONT_BODY;

        g2.setFont(titleFont);
        List<String> titleLines = wrapText(slide.getTitle(), g2.getFontMetrics(), maxTextWidth);
        int titleLineH = g2.getFontMetrics().getHeight();

        g2.setFont(subtitleFont);
        List<String> subLines = wrapText(slide.getSubtitle(), g2.getFontMetrics(), maxTextWidth);
        int subLineH = g2.getFontMetrics().getHeight();

        int gapBetween = (!titleLines.isEmpty() && !subLines.isEmpty()) ? 12 : 0;
        int totalBlockH = (titleLines.size() * titleLineH) + gapBetween + (subLines.size() * subLineH);

        // Noktaların üstündeki kullanılabilir orta alana dikey hizalama
        int usableH = h - 36;
        int y = Math.max(26, (usableH - totalBlockH) / 2);

        g2.setFont(titleFont);
        g2.setColor(hasImage ? Color.WHITE : LunenTheme.TEXT_PRIMARY);
        FontMetrics tfm = g2.getFontMetrics();
        for (String line : titleLines) {
            int lineW = tfm.stringWidth(line);
            g2.drawString(line, centerX - lineW / 2, y + tfm.getAscent());
            y += titleLineH;
        }

        y += gapBetween;

        g2.setFont(subtitleFont);
        g2.setColor(hasImage ? new Color(0xE4, 0xE4, 0xE7) : LunenTheme.TEXT_SECONDARY);
        FontMetrics sfm = g2.getFontMetrics();
        for (String line : subLines) {
            int lineW = sfm.stringWidth(line);
            g2.drawString(line, centerX - lineW / 2, y + sfm.getAscent());
            y += subLineH;
        }
    }

    private void drawCoverImage(Graphics2D g2, BufferedImage img, int x, int y, int targetW, int targetH) {
        double scale = Math.max((double) targetW / img.getWidth(), (double) targetH / img.getHeight());
        int drawW = (int) Math.round(img.getWidth() * scale);
        int drawH = (int) Math.round(img.getHeight() * scale);
        int drawX = x + (targetW - drawW) / 2;
        int drawY = y + (targetH - drawH) / 2;
        g2.drawImage(img, drawX, drawY, drawW, drawH, null);
    }

    private List<String> wrapText(String text, FontMetrics fm, int maxWidth) {
        List<String> lines = new ArrayList<>();
        if (text == null || text.isBlank()) return lines;

        String[] words = text.trim().split("\\s+");
        StringBuilder current = new StringBuilder();
        for (String word : words) {
            String candidate = current.isEmpty() ? word : current + " " + word;
            if (fm.stringWidth(candidate) <= maxWidth) {
                current.setLength(0);
                current.append(candidate);
            } else {
                if (!current.isEmpty()) {
                    lines.add(current.toString());
                }
                current.setLength(0);
                current.append(word);
            }
        }
        if (!current.isEmpty()) {
            lines.add(current.toString());
        }
        return lines;
    }

    private void rebuildDots() {
        dotsPanel.removeAll();
        for (int i = 0; i < slides.size(); i++) {
            final int idx = i;
            JButton dot = new JButton() {
                @Override
                protected void paintComponent(Graphics g) {
                    Graphics2D g2 = (Graphics2D) g.create();
                    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    boolean active = (idx == currentIndex);
                    g2.setColor(active ? LunenTheme.PRIMARY : LunenTheme.BORDER_STRONG);
                    int h = 7;
                    int y = (getHeight() - h) / 2;
                    g2.fill(new RoundRectangle2D.Float(0, y, getWidth(), h, h, h));
                    g2.dispose();
                }
            };
            dot.setOpaque(false);
            dot.setContentAreaFilled(false);
            dot.setBorderPainted(false);
            dot.setFocusPainted(false);
            dot.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            dot.setBorder(BorderFactory.createEmptyBorder());
            dot.addMouseListener(hoverMonitor);
            dot.addActionListener(e -> goToSlide(idx));
            dotsPanel.add(dot);
        }
        updateDotsAppearance();
    }

    private void updateDotsAppearance() {
        for (int i = 0; i < dotsPanel.getComponentCount(); i++) {
            boolean active = (i == currentIndex);
            Dimension size = active ? new Dimension(26, 14) : new Dimension(8, 14);
            dotsPanel.getComponent(i).setPreferredSize(size);
        }
        dotsPanel.revalidate();
        dotsPanel.repaint();
    }

    private void updateCursorForCurrentSlide() {
        boolean clickable = !slides.isEmpty()
                && currentIndex >= 0
                && currentIndex < slides.size()
                && slides.get(currentIndex).getOnClick() != null;
        setCursor(Cursor.getPredefinedCursor(clickable ? Cursor.HAND_CURSOR : Cursor.DEFAULT_CURSOR));
    }

    private JButton createCircleArrowButton(boolean right) {
        JButton btn = new JButton() {
            private boolean btnHover = false;

            {
                addMouseListener(new MouseAdapter() {
                    @Override public void mouseEntered(MouseEvent e) { btnHover = true; repaint(); }
                    @Override public void mouseExited(MouseEvent e) { btnHover = false; repaint(); }
                });
            }

            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

                int w = getWidth();
                int h = getHeight();
                g2.setColor(btnHover ? new Color(255, 255, 255, 245) : new Color(255, 255, 255, 220));
                g2.fillOval(1, 1, w - 2, h - 2);

                g2.setColor(btnHover ? LunenTheme.PRIMARY : LunenTheme.BORDER_STRONG);
                g2.setStroke(new BasicStroke(1.2f));
                g2.drawOval(1, 1, w - 3, h - 3);

                // Vektör ok (< veya >)
                g2.setColor(LunenTheme.TEXT_PRIMARY);
                g2.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                float cx = w / 2f;
                float cy = h / 2f;
                Path2D arrow = new Path2D.Float();
                if (right) {
                    arrow.moveTo(cx - 2.5f, cy - 5f);
                    arrow.lineTo(cx + 3f, cy);
                    arrow.lineTo(cx - 2.5f, cy + 5f);
                } else {
                    arrow.moveTo(cx + 2.5f, cy - 5f);
                    arrow.lineTo(cx - 3f, cy);
                    arrow.lineTo(cx + 2.5f, cy + 5f);
                }
                g2.draw(arrow);
                g2.dispose();
            }
        };
        btn.setOpaque(false);
        btn.setContentAreaFilled(false);
        btn.setBorderPainted(false);
        btn.setFocusPainted(false);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return btn;
    }

    private void preloadImage(String path) {
        if (path == null || path.isBlank() || imageCache.containsKey(path)) return;
        try {
            URL res = getClass().getClassLoader().getResource(path);
            if (res != null) {
                BufferedImage img = ImageIO.read(res);
                if (img != null) {
                    imageCache.put(path, img);
                    return;
                }
            }
            File local = new File("src/main/resources/" + path);
            if (local.exists()) {
                BufferedImage img = ImageIO.read(local);
                if (img != null) {
                    imageCache.put(path, img);
                }
            }
        } catch (Exception ignored) {
            // Görsel henüz eklenmediyse metin tabanlı temiz banner görünümü kullanılır
        }
    }

    private static float easeOutCubic(float t) {
        float inv = 1.0f - t;
        return 1.0f - (inv * inv * inv);
    }
}