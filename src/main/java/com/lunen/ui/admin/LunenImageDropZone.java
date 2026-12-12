package com.lunen.ui.admin;

import com.lunen.ui.theme.LunenComponents;
import com.lunen.ui.theme.LunenTheme;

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
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Yönetim panelleri için sürükle-bırak ve dosya seçici destekli görsel yükleme bileşeni.
 * Seçilen görseli proje kökündeki uploads/images/ klasörüne kopyalar ve göreli yolu döndürür.
 */
public class LunenImageDropZone extends JPanel {

    private static final Path UPLOADS_DIR = Path.of("uploads", "images");
    private static final Set<String> ALLOWED_EXTENSIONS = Set.of("png", "jpg", "jpeg", "gif", "bmp");
    private static File lastDirectory;

    private final String storagePrefix;
    private final String emptyHint;
    private final int previewHeight;

    private final DropAreaPanel dropArea;
    private final JLabel previewLabel;
    private final JLabel fileNameLabel;
    private final JButton chooseButton;
    private final JButton clearButton;

    private String currentPath = "";
    private boolean draggingOver = false;
    private Runnable onChange;

    public LunenImageDropZone(String storagePrefix, String emptyHint, int previewHeight) {
        super(new BorderLayout(0, 6));
        this.storagePrefix = (storagePrefix != null && !storagePrefix.isBlank()) ? storagePrefix.trim() : "img";
        this.emptyHint = (emptyHint != null && !emptyHint.isBlank()) ? emptyHint : "Görseli buraya sürükleyin veya seçin";
        this.previewHeight = Math.max(72, previewHeight);

        setOpaque(false);
        setAlignmentX(Component.LEFT_ALIGNMENT);

        dropArea = new DropAreaPanel();
        dropArea.setLayout(new BorderLayout());
        dropArea.setPreferredSize(new Dimension(240, this.previewHeight));
        dropArea.setMinimumSize(new Dimension(160, this.previewHeight));
        dropArea.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

        previewLabel = new JLabel("", SwingConstants.CENTER);
        previewLabel.setFont(LunenTheme.FONT_SMALL);
        previewLabel.setForeground(LunenTheme.TEXT_SECONDARY);
        previewLabel.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        previewLabel.setOpaque(false);

        MouseAdapter clickToBrowse = new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (isEnabled()) {
                    openFileChooser();
                }
            }
        };
        dropArea.addMouseListener(clickToBrowse);
        previewLabel.addMouseListener(clickToBrowse);
        dropArea.add(previewLabel, BorderLayout.CENTER);

        JPanel footerBar = new JPanel(new BorderLayout(8, 0));
        footerBar.setOpaque(false);

        fileNameLabel = new JLabel("Görsel seçilmedi");
        fileNameLabel.setFont(LunenTheme.FONT_SMALL);
        fileNameLabel.setForeground(LunenTheme.TEXT_MUTED);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        actions.setOpaque(false);

        chooseButton = createCompactButton("Görsel Seç", LunenTheme.TEXT_PRIMARY, LunenTheme.BORDER_STRONG);
        chooseButton.addActionListener(e -> openFileChooser());

        clearButton = createCompactButton("Kaldır", LunenTheme.DANGER, LunenTheme.BORDER_STRONG);
        clearButton.setEnabled(false);
        clearButton.addActionListener(e -> {
            clear();
            if (onChange != null) onChange.run();
        });

        actions.add(chooseButton);
        actions.add(clearButton);

        footerBar.add(fileNameLabel, BorderLayout.CENTER);
        footerBar.add(actions, BorderLayout.EAST);

        add(dropArea, BorderLayout.CENTER);
        add(footerBar, BorderLayout.SOUTH);

        int totalHeight = this.previewHeight + 38;
        setPreferredSize(new Dimension(260, totalHeight));
        setMinimumSize(new Dimension(180, totalHeight));
        setMaximumSize(new Dimension(Integer.MAX_VALUE, totalHeight));

        installDropTarget();
        refreshPreview();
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
                boolean success = false;
                try {
                    dtde.acceptDrop(DnDConstants.ACTION_COPY);
                    @SuppressWarnings("unchecked")
                    List<File> files = (List<File>) dtde.getTransferable()
                            .getTransferData(DataFlavor.javaFileListFlavor);
                    if (files != null && !files.isEmpty()) {
                        success = importFile(files.get(0));
                    }
                } catch (Exception ex) {
                    JOptionPane.showMessageDialog(
                            LunenImageDropZone.this,
                            "Sürüklenen dosya alınamadı: " + ex.getMessage(),
                            "Görsel Yükleme Hatası",
                            JOptionPane.ERROR_MESSAGE
                    );
                } finally {
                    dtde.dropComplete(success);
                }
            }
        };
        new DropTarget(this, DnDConstants.ACTION_COPY, handler, true);
    }

    private void openFileChooser() {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Görsel Seç");
        chooser.setAcceptAllFileFilterUsed(false);
        chooser.setFileFilter(new FileNameExtensionFilter(
                "Görsel Dosyaları (PNG, JPG, JPEG, GIF, BMP)",
                "png", "jpg", "jpeg", "gif", "bmp"
        ));
        if (lastDirectory != null && lastDirectory.isDirectory()) {
            chooser.setCurrentDirectory(lastDirectory);
        }
        int result = chooser.showOpenDialog(this);
        if (result == JFileChooser.APPROVE_OPTION && chooser.getSelectedFile() != null) {
            File selected = chooser.getSelectedFile();
            lastDirectory = selected.getParentFile();
            importFile(selected);
        }
    }

    private boolean importFile(File sourceFile) {
        if (sourceFile == null || !sourceFile.isFile()) {
            return false;
        }
        String rawName = sourceFile.getName();
        int dotIdx = rawName.lastIndexOf('.');
        String ext = (dotIdx >= 0 && dotIdx < rawName.length() - 1)
                ? rawName.substring(dotIdx + 1).toLowerCase(Locale.ROOT)
                : "";

        if (!ALLOWED_EXTENSIONS.contains(ext)) {
            JOptionPane.showMessageDialog(
                    this,
                    "Yalnızca PNG, JPG, JPEG, GIF veya BMP görsel dosyaları yüklenebilir.",
                    "Desteklenmeyen Dosya Türü",
                    JOptionPane.WARNING_MESSAGE
            );
            return false;
        }

        try {
            BufferedImage probe = ImageIO.read(sourceFile);
            if (probe == null) {
                JOptionPane.showMessageDialog(
                        this,
                        "Seçilen dosya geçerli bir görsel olarak okunamadı. Lütfen başka bir PNG veya JPG seçin.",
                        "Görsel Okunamadı",
                        JOptionPane.WARNING_MESSAGE
                );
                return false;
            }

            String baseName = dotIdx > 0 ? rawName.substring(0, dotIdx) : "gorsel";
            baseName = baseName.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_-]", "_").replaceAll("_+", "_");
            if (baseName.isEmpty()) baseName = "img";
            if (baseName.length() > 28) baseName = baseName.substring(0, 28);

            Files.createDirectories(UPLOADS_DIR);
            String storedFileName = storagePrefix + "_" + System.currentTimeMillis() + "_" + baseName + "." + ext;
            Path target = UPLOADS_DIR.resolve(storedFileName);
            Files.copy(sourceFile.toPath(), target, StandardCopyOption.REPLACE_EXISTING);

            setImagePath("uploads/images/" + storedFileName);
            if (onChange != null) {
                onChange.run();
            }
            return true;
        } catch (IOException ex) {
            JOptionPane.showMessageDialog(
                    this,
                    "Görsel proje klasörüne kopyalanamadı: " + ex.getMessage(),
                    "Kopyalama Hatası",
                    JOptionPane.ERROR_MESSAGE
            );
            return false;
        }
    }

    public String getImagePath() {
        return currentPath != null ? currentPath : "";
    }

    public void setImagePath(String path) {
        this.currentPath = (path != null) ? path.trim() : "";
        refreshPreview();
    }

    public void clear() {
        setImagePath("");
    }

    public void setOnChange(Runnable onChange) {
        this.onChange = onChange;
    }

    @Override
    public void setEnabled(boolean enabled) {
        super.setEnabled(enabled);
        chooseButton.setEnabled(enabled);
        clearButton.setEnabled(enabled && !currentPath.isEmpty());
        Cursor cursor = enabled ? Cursor.getPredefinedCursor(Cursor.HAND_CURSOR) : Cursor.getDefaultCursor();
        dropArea.setCursor(cursor);
        previewLabel.setCursor(cursor);
        dropArea.repaint();
    }

    private void setDraggingOver(boolean draggingOver) {
        if (this.draggingOver != draggingOver) {
            this.draggingOver = draggingOver;
            dropArea.repaint();
        }
    }

    private void refreshPreview() {
        if (currentPath.isEmpty()) {
            previewLabel.setIcon(null);
            previewLabel.setText(
                    "<html><div style='text-align:center; padding:6px;'>"
                            + "<span style='color:#18181B; font-weight:bold;'>" + escapeHtml(emptyHint) + "</span><br>"
                            + "<span style='color:#71717A; font-size:10px;'>PNG / JPG dosyasını sürükleyip bırakın veya tıklayın</span>"
                            + "</div></html>"
            );
            fileNameLabel.setText("Görsel seçilmedi");
            fileNameLabel.setToolTipText(null);
            clearButton.setEnabled(false);
        } else {
            String fileName = extractFileName(currentPath);
            LunenComponents.setScaledImage(previewLabel, currentPath, fileName, 260, previewHeight - 8);
            fileNameLabel.setText(fileName);
            fileNameLabel.setToolTipText(currentPath);
            clearButton.setEnabled(isEnabled());
        }
        dropArea.repaint();
    }

    private static String extractFileName(String path) {
        String normalized = path.replace('\\', '/');
        int idx = normalized.lastIndexOf('/');
        return idx >= 0 ? normalized.substring(idx + 1) : normalized;
    }

    private static String escapeHtml(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    private static JButton createCompactButton(String text, Color fg, Color borderColor) {
        JButton btn = new JButton(text);
        btn.setFont(LunenTheme.FONT_SMALL_BOLD);
        btn.setForeground(fg);
        btn.setBackground(LunenTheme.BG_CARD);
        btn.setFocusPainted(false);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        btn.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(borderColor, 1, true),
                BorderFactory.createEmptyBorder(4, 10, 4, 10)
        ));
        return btn;
    }

    private final class DropAreaPanel extends JPanel {
        DropAreaPanel() {
            setOpaque(false);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            RoundRectangle2D rect = new RoundRectangle2D.Float(1f, 1f, getWidth() - 2f, getHeight() - 2f, 12, 12);
            if (draggingOver) {
                g2.setColor(new Color(0xF5, 0xF3, 0xFF));
            } else {
                g2.setColor(LunenTheme.BG_SUBTLE);
            }
            g2.fill(rect);

            Color strokeColor = draggingOver ? LunenTheme.ACCENT : LunenTheme.BORDER_STRONG;
            float[] dash = {6f, 4f};
            g2.setStroke(new BasicStroke(draggingOver ? 2f : 1.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 10f, dash, 0f));
            g2.setColor(strokeColor);
            g2.draw(rect);

            g2.dispose();
            super.paintComponent(g);
        }
    }
}