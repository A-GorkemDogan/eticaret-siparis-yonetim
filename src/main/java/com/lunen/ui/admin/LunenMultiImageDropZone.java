package com.lunen.ui.admin;

import com.lunen.ui.theme.LunenComponents;
import com.lunen.ui.theme.LunenTheme;
import com.lunen.ui.theme.ResponsiveWrapPanel;

import javax.imageio.ImageIO;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.datatransfer.DataFlavor;
import java.awt.dnd.DnDConstants;
import java.awt.dnd.DropTarget;
import java.awt.dnd.DropTargetAdapter;
import java.awt.dnd.DropTargetDragEvent;
import java.awt.dnd.DropTargetDropEvent;
import java.awt.dnd.DropTargetEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Aynı anda birden fazla görsel sürükle-bırak ve toplu dosya seçimi destekleyen,
 * kapak sıralama (< / >) ve silme (X) özellikli çoklu görsel yükleme bileşeni.
 */
public class LunenMultiImageDropZone extends JPanel {

    private static final Path UPLOADS_DIR = Path.of("uploads", "images");
    private static final Set<String> ALLOWED_EXTENSIONS = Set.of("png", "jpg", "jpeg", "gif", "bmp");
    private static File lastDirectory;

    private final String storagePrefix;
    private final String emptyHint;

    private final DropBannerPanel dropBanner;
    private final JLabel dropTextLabel;
    private final JButton addButton;
    private final JButton clearAllButton;
    private final JLabel countLabel;
    private final ResponsiveWrapPanel thumbsPanel;

    private final List<String> imagePaths = new ArrayList<>();
    private boolean draggingOver = false;
    private Runnable onChange;

    public LunenMultiImageDropZone(String storagePrefix, String emptyHint) {
        super(new BorderLayout(0, 8));
        this.storagePrefix = (storagePrefix != null && !storagePrefix.isBlank()) ? storagePrefix.trim() : "prod";
        this.emptyHint = (emptyHint != null && !emptyHint.isBlank())
                ? emptyHint
                : "Birden fazla görseli buraya sürükleyin veya seçin";

        setOpaque(false);
        setAlignmentX(Component.LEFT_ALIGNMENT);

        dropBanner = new DropBannerPanel();
        dropBanner.setLayout(new BorderLayout(10, 0));
        dropBanner.setBorder(BorderFactory.createEmptyBorder(10, 14, 10, 14));
        dropBanner.setPreferredSize(new Dimension(260, 58));
        dropBanner.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

        dropTextLabel = new JLabel(
                "<html><span style='color:#18181B; font-weight:bold;'>" + escapeHtml(this.emptyHint) + "</span><br>"
                        + "<span style='color:#71717A; font-size:10px;'>PNG / JPG çoklu seçim desteklenir · İlk görsel kapak olur</span></html>"
        );
        dropTextLabel.setFont(LunenTheme.FONT_SMALL);
        dropTextLabel.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

        JPanel btnGroup = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        btnGroup.setOpaque(false);

        addButton = createMiniButton("+ Görsel Ekle", LunenTheme.TEXT_PRIMARY);
        addButton.addActionListener(e -> openMultiFileChooser());

        clearAllButton = createMiniButton("Temizle", LunenTheme.DANGER);
        clearAllButton.setEnabled(false);
        clearAllButton.addActionListener(e -> {
            clear();
            fireOnChange();
        });

        btnGroup.add(addButton);
        btnGroup.add(clearAllButton);

        dropBanner.add(dropTextLabel, BorderLayout.CENTER);
        dropBanner.add(btnGroup, BorderLayout.EAST);

        MouseAdapter clickToBrowse = new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (isEnabled()) {
                    openMultiFileChooser();
                }
            }
        };
        dropBanner.addMouseListener(clickToBrowse);
        dropTextLabel.addMouseListener(clickToBrowse);

        JPanel previewWrapper = new JPanel(new BorderLayout(0, 6));
        previewWrapper.setOpaque(false);

        countLabel = new JLabel("Henüz görsel eklenmedi.");
        countLabel.setFont(LunenTheme.FONT_SMALL);
        countLabel.setForeground(LunenTheme.TEXT_MUTED);

        thumbsPanel = new ResponsiveWrapPanel(FlowLayout.LEFT, 8, 8);
        thumbsPanel.setOpaque(false);

        previewWrapper.add(countLabel, BorderLayout.NORTH);
        previewWrapper.add(thumbsPanel, BorderLayout.CENTER);

        add(dropBanner, BorderLayout.NORTH);
        add(previewWrapper, BorderLayout.CENTER);

        installDropTarget();
        rebuildThumbnails();
    }

    private void installDropTarget() {
        DropTargetAdapter handler = new DropTargetAdapter() {
            @Override
            public void dragEnter(DropTargetDragEvent dtde) {
                if (isEnabled() && dtde.isDataFlavorSupported(DataFlavor.javaFileListFlavor)) {
                    dtde.acceptDrag(DnDConstants.ACTION_COPY);
                    setDraggingOver(true);
                } else {
                    dtde.rejectDrag();
                }
            }

            @Override
            public void dragOver(DropTargetDragEvent dtde) {
                if (isEnabled() && dtde.isDataFlavorSupported(DataFlavor.javaFileListFlavor)) {
                    dtde.acceptDrag(DnDConstants.ACTION_COPY);
                } else {
                    dtde.rejectDrag();
                }
            }

            @Override
            public void dragExit(DropTargetEvent dte) {
                setDraggingOver(false);
            }

            @Override
            public void drop(DropTargetDropEvent dtde) {
                setDraggingOver(false);
                if (!isEnabled() || !dtde.isDataFlavorSupported(DataFlavor.javaFileListFlavor)) {
                    dtde.rejectDrop();
                    return;
                }
                boolean importedAny = false;
                try {
                    dtde.acceptDrop(DnDConstants.ACTION_COPY);
                    @SuppressWarnings("unchecked")
                    List<File> files = (List<File>) dtde.getTransferable()
                            .getTransferData(DataFlavor.javaFileListFlavor);
                    if (files != null && !files.isEmpty()) {
                        importedAny = importFiles(files);
                    }
                } catch (Exception ex) {
                    JOptionPane.showMessageDialog(
                            LunenMultiImageDropZone.this,
                            "Sürüklenen görseller alınamadı: " + ex.getMessage(),
                            "Görsel Yükleme Hatası",
                            JOptionPane.ERROR_MESSAGE
                    );
                } finally {
                    dtde.dropComplete(importedAny);
                }
            }
        };
        new DropTarget(this, DnDConstants.ACTION_COPY, handler, true);
    }

    private void openMultiFileChooser() {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Görselleri Seç (Birden Fazla Seçebilirsiniz)");
        chooser.setMultiSelectionEnabled(true);
        chooser.setAcceptAllFileFilterUsed(false);
        chooser.setFileFilter(new FileNameExtensionFilter(
                "Görsel Dosyaları (PNG, JPG, JPEG, GIF, BMP)",
                "png", "jpg", "jpeg", "gif", "bmp"
        ));
        if (lastDirectory != null && lastDirectory.isDirectory()) {
            chooser.setCurrentDirectory(lastDirectory);
        }
        int res = chooser.showOpenDialog(this);
        if (res == JFileChooser.APPROVE_OPTION) {
            File[] selected = chooser.getSelectedFiles();
            if (selected != null && selected.length > 0) {
                lastDirectory = selected[0].getParentFile();
                List<File> list = new ArrayList<>();
                Collections.addAll(list, selected);
                importFiles(list);
            }
        }
    }

    private boolean importFiles(List<File> files) {
        int addedCount = 0;
        int skippedCount = 0;
        long baseTs = System.currentTimeMillis();

        try {
            Files.createDirectories(UPLOADS_DIR);
        } catch (IOException ex) {
            JOptionPane.showMessageDialog(this, "uploads/images klasörü oluşturulamadı: " + ex.getMessage(),
                    "Klasör Hatası", JOptionPane.ERROR_MESSAGE);
            return false;
        }

        for (int i = 0; i < files.size(); i++) {
            File src = files.get(i);
            if (src == null || !src.isFile()) {
                skippedCount++;
                continue;
            }
            String rawName = src.getName();
            int dotIdx = rawName.lastIndexOf('.');
            String ext = (dotIdx >= 0 && dotIdx < rawName.length() - 1)
                    ? rawName.substring(dotIdx + 1).toLowerCase(Locale.ROOT)
                    : "";
            if (!ALLOWED_EXTENSIONS.contains(ext)) {
                skippedCount++;
                continue;
            }
            try {
                BufferedImage probe = ImageIO.read(src);
                if (probe == null) {
                    skippedCount++;
                    continue;
                }
                String baseName = dotIdx > 0 ? rawName.substring(0, dotIdx) : "gorsel";
                baseName = baseName.toLowerCase(Locale.ROOT)
                        .replaceAll("[^a-z0-9_-]", "_")
                        .replaceAll("_+", "_");
                if (baseName.isEmpty()) baseName = "img";
                if (baseName.length() > 24) baseName = baseName.substring(0, 24);

                String storedName = storagePrefix + "_" + (baseTs + i) + "_" + baseName + "." + ext;
                Path target = UPLOADS_DIR.resolve(storedName);
                Files.copy(src.toPath(), target, StandardCopyOption.REPLACE_EXISTING);

                imagePaths.add("uploads/images/" + storedName);
                addedCount++;
            } catch (IOException ex) {
                skippedCount++;
            }
        }

        if (skippedCount > 0 && addedCount == 0) {
            JOptionPane.showMessageDialog(
                    this,
                    "Seçilen dosyalar geçerli PNG/JPG/GIF/BMP görseli olarak okunamadı.",
                    "Görsel Yüklenemedi",
                    JOptionPane.WARNING_MESSAGE
            );
        }

        if (addedCount > 0) {
            rebuildThumbnails();
            fireOnChange();
            return true;
        }
        return false;
    }

    public List<String> getImagePaths() {
        return new ArrayList<>(imagePaths);
    }

    public void setImagePaths(List<String> paths) {
        imagePaths.clear();
        if (paths != null) {
            for (String p : paths) {
                if (p != null && !p.isBlank()) {
                    imagePaths.add(p.trim());
                }
            }
        }
        rebuildThumbnails();
    }

    public void clear() {
        imagePaths.clear();
        rebuildThumbnails();
    }

    public void setOnChange(Runnable onChange) {
        this.onChange = onChange;
    }

    @Override
    public void setEnabled(boolean enabled) {
        super.setEnabled(enabled);
        addButton.setEnabled(enabled);
        clearAllButton.setEnabled(enabled && !imagePaths.isEmpty());
        Cursor cursor = enabled ? Cursor.getPredefinedCursor(Cursor.HAND_CURSOR) : Cursor.getDefaultCursor();
        dropBanner.setCursor(cursor);
        dropTextLabel.setCursor(cursor);
        rebuildThumbnails();
    }

    private void setDraggingOver(boolean draggingOver) {
        if (this.draggingOver != draggingOver) {
            this.draggingOver = draggingOver;
            dropBanner.repaint();
        }
    }

    private void fireOnChange() {
        if (onChange != null) {
            onChange.run();
        }
    }

    private void rebuildThumbnails() {
        thumbsPanel.removeAll();
        boolean editable = isEnabled();
        clearAllButton.setEnabled(editable && !imagePaths.isEmpty());

        if (imagePaths.isEmpty()) {
            countLabel.setText("Henüz görsel eklenmedi.");
        } else {
            countLabel.setText("Eklenen Görseller (" + imagePaths.size() + ") — İlk görsel kapak fotoğrafı olarak kullanılır.");
            for (int i = 0; i < imagePaths.size(); i++) {
                thumbsPanel.add(createThumbCard(i, imagePaths.get(i), editable));
            }
        }

        thumbsPanel.revalidate();
        thumbsPanel.repaint();
        revalidate();
        repaint();
    }

    private JPanel createThumbCard(int index, String path, boolean editable) {
        LunenComponents.RoundedPanel card = new LunenComponents.RoundedPanel(
                new BorderLayout(0, 4),
                10,
                Color.WHITE,
                index == 0 ? LunenTheme.ACCENT : LunenTheme.BORDER_STRONG
        );
        card.setBorder(BorderFactory.createEmptyBorder(6, 6, 6, 6));
        card.setPreferredSize(new Dimension(118, 122));

        JLabel tag = new JLabel(index == 0 ? "Kapak" : ("Görsel " + (index + 1)), SwingConstants.CENTER);
        tag.setFont(LunenTheme.FONT_SMALL_BOLD);
        tag.setForeground(index == 0 ? LunenTheme.ACCENT : LunenTheme.TEXT_MUTED);

        JLabel imgBox = new JLabel("", SwingConstants.CENTER);
        imgBox.setOpaque(true);
        imgBox.setBackground(Color.WHITE);
        imgBox.setBorder(BorderFactory.createLineBorder(LunenTheme.BORDER, 1));
        imgBox.setPreferredSize(new Dimension(102, 64));
        imgBox.setToolTipText(path);
        LunenComponents.setScaledImage(imgBox, path, "#" + (index + 1), 100, 62);

        JPanel controls = new JPanel(new FlowLayout(FlowLayout.CENTER, 4, 0));
        controls.setOpaque(false);

        JButton leftBtn = createTinyActionBtn("<", LunenTheme.TEXT_PRIMARY, "Sola taşı");
        leftBtn.setEnabled(editable && index > 0);
        leftBtn.addActionListener(e -> {
            Collections.swap(imagePaths, index, index - 1);
            rebuildThumbnails();
            fireOnChange();
        });

        JButton rightBtn = createTinyActionBtn(">", LunenTheme.TEXT_PRIMARY, "Sağa taşı");
        rightBtn.setEnabled(editable && index < imagePaths.size() - 1);
        rightBtn.addActionListener(e -> {
            Collections.swap(imagePaths, index, index + 1);
            rebuildThumbnails();
            fireOnChange();
        });

        JButton removeBtn = createTinyActionBtn("Kaldır", LunenTheme.DANGER, "Görseli kaldır");
        removeBtn.setEnabled(editable);
        removeBtn.addActionListener(e -> {
            imagePaths.remove(index);
            rebuildThumbnails();
            fireOnChange();
        });

        controls.add(leftBtn);
        controls.add(rightBtn);
        controls.add(removeBtn);

        card.add(tag, BorderLayout.NORTH);
        card.add(imgBox, BorderLayout.CENTER);
        card.add(controls, BorderLayout.SOUTH);
        return card;
    }

    private static JButton createMiniButton(String text, Color fg) {
        JButton btn = new JButton(text);
        btn.setFont(LunenTheme.FONT_SMALL_BOLD);
        btn.setForeground(fg);
        btn.setBackground(LunenTheme.BG_CARD);
        btn.setFocusPainted(false);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        btn.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(LunenTheme.BORDER_STRONG, 1, true),
                BorderFactory.createEmptyBorder(5, 10, 5, 10)
        ));
        return btn;
    }

    private static JButton createTinyActionBtn(String label, Color fg, String tooltip) {
        JButton btn = new JButton(label);
        btn.setToolTipText(tooltip);
        btn.setFont(LunenTheme.FONT_SMALL_BOLD);
        btn.setForeground(fg);
        btn.setBackground(LunenTheme.BG_SUBTLE);
        btn.setFocusPainted(false);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        btn.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(LunenTheme.BORDER_STRONG, 1, true),
                BorderFactory.createEmptyBorder(2, 6, 2, 6)
        ));
        return btn;
    }

    private static String escapeHtml(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    private final class DropBannerPanel extends JPanel {
        DropBannerPanel() {
            setOpaque(false);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            RoundRectangle2D rect = new RoundRectangle2D.Float(1f, 1f, getWidth() - 2f, getHeight() - 2f, 12, 12);
            g2.setColor(draggingOver ? new Color(0xF5, 0xF3, 0xFF) : LunenTheme.BG_SUBTLE);
            g2.fill(rect);

            float[] dash = {6f, 4f};
            g2.setStroke(new BasicStroke(draggingOver ? 2f : 1.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 10f, dash, 0f));
            g2.setColor(draggingOver ? LunenTheme.ACCENT : LunenTheme.BORDER_STRONG);
            g2.draw(rect);
            g2.dispose();
            super.paintComponent(g);
        }
    }
}