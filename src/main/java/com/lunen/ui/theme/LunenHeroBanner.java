package com.lunen.ui.theme;

import javax.swing.BorderFactory;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;

/**
 * Arka plan görseli + ön plan metni destekleyen, dinamik slayt eklenip çıkarılabilen kampanya/duyuru alanı.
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

    private final List<HeroSlide> slides = new ArrayList<>();
    private int currentIndex = 0;
    private Image currentBgImage;

    private final JLabel titleLabel;
    private final JLabel subtitleLabel;
    private final JPanel dotsPanel;
    private final JButton prevBtn;
    private final JButton nextBtn;

    public LunenHeroBanner() {
        super(new BorderLayout(16, 0));
        setOpaque(false);
        setBorder(BorderFactory.createEmptyBorder(18, 18, 16, 18));
        setPreferredSize(new Dimension(100, 260));
        setMinimumSize(new Dimension(100, 220));

        titleLabel = new JLabel("", SwingConstants.CENTER);
        titleLabel.setFont(LunenTheme.FONT_H1);

        subtitleLabel = new JLabel("", SwingConstants.CENTER);
        subtitleLabel.setFont(LunenTheme.FONT_BODY);

        JPanel textCenter = new JPanel(new BorderLayout(0, 8));
        textCenter.setOpaque(false);
        textCenter.setBorder(BorderFactory.createEmptyBorder(52, 16, 16, 16));
        textCenter.add(titleLabel, BorderLayout.NORTH);
        textCenter.add(subtitleLabel, BorderLayout.CENTER);
        textCenter.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        textCenter.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (!slides.isEmpty()) {
                    Runnable action = slides.get(currentIndex).getOnClick();
                    if (action != null) action.run();
                }
            }
        });

        prevBtn = createCircleArrowButton(true);
        prevBtn.addActionListener(e -> showSlide(currentIndex - 1));

        nextBtn = createCircleArrowButton(false);
        nextBtn.addActionListener(e -> showSlide(currentIndex + 1));

        JPanel leftWrap = new JPanel(new FlowLayout(FlowLayout.CENTER, 0, 86));
        leftWrap.setOpaque(false);
        leftWrap.add(prevBtn);

        JPanel rightWrap = new JPanel(new FlowLayout(FlowLayout.CENTER, 0, 86));
        rightWrap.setOpaque(false);
        rightWrap.add(nextBtn);

        dotsPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 8, 0));
        dotsPanel.setOpaque(false);

        add(leftWrap, BorderLayout.WEST);
        add(textCenter, BorderLayout.CENTER);
        add(rightWrap, BorderLayout.EAST);
        add(dotsPanel, BorderLayout.SOUTH);
    }

    public void setSlides(List<HeroSlide> newSlides) {
        slides.clear();
        if (newSlides != null) {
            slides.addAll(newSlides);
        }
        currentIndex = 0;
        boolean multiple = slides.size() > 1;
        prevBtn.setVisible(multiple);
        nextBtn.setVisible(multiple);
        refreshView();
    }

    public void showSlide(int index) {
        if (slides.isEmpty()) return;
        currentIndex = ((index % slides.size()) + slides.size()) % slides.size();
        refreshView();
    }

    private void refreshView() {
        if (slides.isEmpty()) {
            currentBgImage = null;
            titleLabel.setText("LUNEN");
            subtitleLabel.setText("");
            dotsPanel.removeAll();
            repaint();
            return;
        }

        HeroSlide slide = slides.get(currentIndex);
        currentBgImage = loadImage(slide.getImagePath());
        boolean hasImage = currentBgImage != null;

        titleLabel.setText(slide.getTitle());
        subtitleLabel.setText(slide.getSubtitle());
        titleLabel.setForeground(hasImage ? Color.WHITE : LunenTheme.TEXT_PRIMARY);
        subtitleLabel.setForeground(hasImage ? new Color(0xE5, 0xE7, 0xEB) : LunenTheme.TEXT_SECONDARY);

        dotsPanel.removeAll();
        for (int i = 0; i < slides.size(); i++) {
            final int idx = i;
            final boolean active = (i == currentIndex);
            JPanel dot = new JPanel() {
                @Override
                protected void paintComponent(Graphics g) {
                    Graphics2D g2 = (Graphics2D) g.create();
                    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    Color activeColor = hasImage ? Color.WHITE : LunenTheme.PRIMARY;
                    Color passiveColor = hasImage ? new Color(255, 255, 255, 120) : LunenTheme.BORDER_STRONG;
                    g2.setColor(active ? activeColor : passiveColor);
                    g2.fillRoundRect(0, 0, getWidth(), getHeight(), 8, 8);
                    g2.dispose();
                }
            };
            dot.setOpaque(false);
            dot.setPreferredSize(new Dimension(active ? 26 : 8, 8));
            dot.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            dot.addMouseListener(new MouseAdapter() {
                @Override
                public void mouseClicked(MouseEvent e) {
                    showSlide(idx);
                }
            });
            dotsPanel.add(dot);
        }

        dotsPanel.revalidate();
        dotsPanel.repaint();
        repaint();
    }

    private Image loadImage(String path) {
        if (path == null || path.isBlank()) return null;
        String normalized = path.startsWith("/") ? path : "/" + path;
        URL url = getClass().getResource(normalized);
        if (url == null) return null;
        ImageIcon icon = new ImageIcon(url);
        return (icon.getIconWidth() > 0 && icon.getIconHeight() > 0) ? icon.getImage() : null;
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);

        int w = getWidth();
        int h = getHeight();
        RoundRectangle2D shape = new RoundRectangle2D.Float(0.5f, 0.5f, w - 1f, h - 1f, LunenTheme.RADIUS_MD, LunenTheme.RADIUS_MD);

        g2.setClip(shape);
        if (currentBgImage != null) {
            // Görseli oranını bozmadan (object-fit: cover) merkeze hizalayıp doldur
            int iw = currentBgImage.getWidth(null);
            int ih = currentBgImage.getHeight(null);
            if (iw > 0 && ih > 0) {
                double scale = Math.max((double) w / iw, (double) h / ih);
                int drawW = (int) Math.round(iw * scale);
                int drawH = (int) Math.round(ih * scale);
                int drawX = (w - drawW) / 2;
                int drawY = (h - drawH) / 2;
                g2.drawImage(currentBgImage, drawX, drawY, drawW, drawH, null);
            }
            // Ön plandaki yazının rahat okunması için dengeli koyu geçiş katmanı
            g2.setPaint(new GradientPaint(0, 0, new Color(17, 24, 39, 115), 0, h, new Color(17, 24, 39, 165)));
            g2.fillRect(0, 0, w, h);
        } else {
            g2.setColor(LunenTheme.BG_CARD);
            g2.fillRect(0, 0, w, h);
        }

        g2.setClip(null);
        g2.setColor(LunenTheme.BORDER);
        g2.setStroke(new BasicStroke(1f));
        g2.draw(shape);
        g2.dispose();

        super.paintComponent(g);
    }

    private JButton createCircleArrowButton(boolean left) {
        JButton btn = new JButton(left ? LunenIcons.chevronLeft(16, LunenTheme.PRIMARY) : LunenIcons.chevronRight(16, LunenTheme.PRIMARY)) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(getModel().isRollover() ? new Color(255, 255, 255, 245) : new Color(255, 255, 255, 215));
                g2.fillOval(1, 1, getWidth() - 2, getHeight() - 2);
                g2.setColor(LunenTheme.BORDER_STRONG);
                g2.drawOval(1, 1, getWidth() - 2, getHeight() - 2);
                g2.dispose();
                super.paintComponent(g);
            }
        };
        btn.setPreferredSize(new Dimension(38, 38));
        btn.setContentAreaFilled(false);
        btn.setBorderPainted(false);
        btn.setFocusPainted(false);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return btn;
    }
}