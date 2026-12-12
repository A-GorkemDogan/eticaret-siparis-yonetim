package com.lunen.ui.admin;

import com.lunen.dao.CategoryDAO;
import com.lunen.model.Category;
import com.lunen.security.Permission;
import com.lunen.security.SessionManager;
import com.lunen.ui.theme.LunenComponents;
import com.lunen.ui.theme.LunenTheme;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.SwingConstants;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Yönetici Kategori Yönetim Ekranı:
 * Kategori ekleme, listeleme, arama, güncelleme, görsel önizleme ve güvenli silme işlemlerini yönetir.
 */
public class AdminCategoryPanel extends JPanel {

    private final CategoryDAO categoryDAO;
    private final Runnable onCategoryDataChanged;

    private List<Category> allCategories = new ArrayList<>();
    private List<Category> displayedCategories = new ArrayList<>();
    private Category selectedCategory;

    private final JTextField searchField;
    private final JLabel countLabel;
    private final DefaultTableModel tableModel;
    private final JTable categoryTable;

    private final JLabel formTitleLabel;
    private final JLabel imagePreviewLabel;
    private final JTextField nameField;
    private final JTextField imagePathField;
    private final JTextArea descriptionArea;

    private final JButton saveButton;
    private final JButton clearButton;
    private final JButton deleteButton;

    public AdminCategoryPanel() {
        this(null);
    }

    public AdminCategoryPanel(Runnable onCategoryDataChanged) {
        this.categoryDAO = new CategoryDAO();
        this.onCategoryDataChanged = onCategoryDataChanged;

        setLayout(new BorderLayout(0, 16));
        setBackground(LunenTheme.BG_PAGE);
        setBorder(BorderFactory.createEmptyBorder(20, 24, 20, 24));

        // 1. Üst Başlık ve Arama Şeridi
        JPanel topBar = new JPanel(new BorderLayout(16, 8));
        topBar.setOpaque(false);

        JPanel titleBox = new JPanel();
        titleBox.setOpaque(false);
        titleBox.setLayout(new BoxLayout(titleBox, BoxLayout.Y_AXIS));

        JLabel pageTitle = new JLabel("Kategori Yönetimi");
        pageTitle.setFont(LunenTheme.FONT_H2);
        pageTitle.setForeground(LunenTheme.TEXT_PRIMARY);

        countLabel = new JLabel("Toplam 0 kategori");
        countLabel.setFont(LunenTheme.FONT_SMALL);
        countLabel.setForeground(LunenTheme.TEXT_SECONDARY);

        titleBox.add(pageTitle);
        titleBox.add(Box.createVerticalStrut(2));
        titleBox.add(countLabel);

        JPanel actionBar = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        actionBar.setOpaque(false);

        searchField = LunenComponents.createTextField("Kategori adı veya açıklama ara...");
        searchField.setPreferredSize(new Dimension(260, 38));
        searchField.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { applyFilter(); }
            @Override public void removeUpdate(DocumentEvent e) { applyFilter(); }
            @Override public void changedUpdate(DocumentEvent e) { applyFilter(); }
        });

        JButton refreshBtn = LunenComponents.createSecondaryButton("Yenile");
        refreshBtn.addActionListener(e -> refreshData());

        actionBar.add(searchField);
        actionBar.add(refreshBtn);

        topBar.add(titleBox, BorderLayout.WEST);
        topBar.add(actionBar, BorderLayout.EAST);
        add(topBar, BorderLayout.NORTH);

        // 2. Sol Panel: Kategori Tablosu
        JPanel tableCard = LunenComponents.createCardPanel(new BorderLayout(0, 10), 16);

        tableModel = new DefaultTableModel(new Object[]{"ID", "Kategori Adı", "Açıklama", "Görsel Yolu"}, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };

        categoryTable = new JTable(tableModel);
        LunenComponents.styleTable(categoryTable);
        categoryTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        categoryTable.setAutoCreateRowSorter(true);
        categoryTable.getColumnModel().getColumn(0).setMaxWidth(65);
        categoryTable.getColumnModel().getColumn(0).setPreferredWidth(55);
        categoryTable.getColumnModel().getColumn(1).setPreferredWidth(180);
        categoryTable.getColumnModel().getColumn(2).setPreferredWidth(260);
        categoryTable.getColumnModel().getColumn(3).setPreferredWidth(170);

        categoryTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                onTableSelectionChanged();
            }
        });

        JScrollPane tableScroll = LunenComponents.createCleanScrollPane(categoryTable);
        tableScroll.getViewport().setBackground(LunenTheme.BG_CARD);
        tableCard.add(tableScroll, BorderLayout.CENTER);

        // 3. Sağ Panel: Kategori Ekle / Düzenle Formu
        JPanel formCard = LunenComponents.createCardPanel(new BorderLayout(), 20);
        JPanel formContent = new JPanel();
        formContent.setOpaque(false);
        formContent.setLayout(new BoxLayout(formContent, BoxLayout.Y_AXIS));

        formTitleLabel = new JLabel("Yeni Kategori Ekle");
        formTitleLabel.setFont(LunenTheme.FONT_H3);
        formTitleLabel.setForeground(LunenTheme.TEXT_PRIMARY);
        formTitleLabel.setAlignmentX(Component.LEFT_ALIGNMENT);

        imagePreviewLabel = LunenComponents.createProductImageBox(null, "Görsel Önizleme", 260, 130);
        imagePreviewLabel.setMaximumSize(new Dimension(Integer.MAX_VALUE, 135));
        imagePreviewLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
        imagePreviewLabel.setBorder(BorderFactory.createLineBorder(LunenTheme.BORDER, 1, true));

        nameField = LunenComponents.createTextField("Örn: Mekanik Klavyeler");
        nameField.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));
        nameField.setAlignmentX(Component.LEFT_ALIGNMENT);

        imagePathField = LunenComponents.createTextField("Örn: images/cat_keyboard.png");
        imagePathField.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));
        imagePathField.setAlignmentX(Component.LEFT_ALIGNMENT);
        imagePathField.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { updateImagePreview(); }
            @Override public void removeUpdate(DocumentEvent e) { updateImagePreview(); }
            @Override public void changedUpdate(DocumentEvent e) { updateImagePreview(); }
        });

        descriptionArea = new JTextArea(4, 20);
        descriptionArea.setFont(LunenTheme.FONT_BODY);
        descriptionArea.setLineWrap(true);
        descriptionArea.setWrapStyleWord(true);
        descriptionArea.setBorder(BorderFactory.createEmptyBorder(8, 10, 8, 10));

        JScrollPane descScroll = new JScrollPane(descriptionArea);
        descScroll.setBorder(BorderFactory.createLineBorder(LunenTheme.BORDER_STRONG, 1, true));
        descScroll.setMaximumSize(new Dimension(Integer.MAX_VALUE, 110));
        descScroll.setPreferredSize(new Dimension(260, 95));
        descScroll.setAlignmentX(Component.LEFT_ALIGNMENT);

        formContent.add(formTitleLabel);
        formContent.add(Box.createVerticalStrut(14));
        formContent.add(imagePreviewLabel);
        formContent.add(Box.createVerticalStrut(14));
        formContent.add(createFieldLabel("Kategori Adı *"));
        formContent.add(Box.createVerticalStrut(5));
        formContent.add(nameField);
        formContent.add(Box.createVerticalStrut(12));
        formContent.add(createFieldLabel("Görsel Yolu (resources altı)"));
        formContent.add(Box.createVerticalStrut(5));
        formContent.add(imagePathField);
        formContent.add(Box.createVerticalStrut(12));
        formContent.add(createFieldLabel("Açıklama"));
        formContent.add(Box.createVerticalStrut(5));
        formContent.add(descScroll);
        formContent.add(Box.createVerticalStrut(18));

        // Form Butonları
        JPanel primaryActions = new JPanel(new GridLayout(1, 2, 10, 0));
        primaryActions.setOpaque(false);
        primaryActions.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
        primaryActions.setAlignmentX(Component.LEFT_ALIGNMENT);

        saveButton = LunenComponents.createPrimaryButton("Kategori Ekle");
        saveButton.addActionListener(e -> handleSave());

        clearButton = LunenComponents.createSecondaryButton("Formu Temizle");
        clearButton.addActionListener(e -> resetForm());

        primaryActions.add(saveButton);
        primaryActions.add(clearButton);

        deleteButton = LunenComponents.createDangerButton("Seçili Kategoriyi Sil");
        deleteButton.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
        deleteButton.setAlignmentX(Component.LEFT_ALIGNMENT);
        deleteButton.setEnabled(false);
        deleteButton.addActionListener(e -> handleDelete());

        JLabel infoNote = new JLabel(
                "<html><body style='width:230px'>Not: Altında en az bir ürün bulunan kategoriler veri bütünlüğü gereği silinemez.</body></html>",
                SwingConstants.LEFT
        );
        infoNote.setFont(LunenTheme.FONT_SMALL);
        infoNote.setForeground(LunenTheme.TEXT_MUTED);
        infoNote.setAlignmentX(Component.LEFT_ALIGNMENT);

        formContent.add(primaryActions);
        formContent.add(Box.createVerticalStrut(10));
        formContent.add(deleteButton);
        formContent.add(Box.createVerticalStrut(12));
        formContent.add(infoNote);

        JScrollPane formScroll = LunenComponents.createCleanScrollPane(formContent);
        formScroll.getViewport().setBackground(LunenTheme.BG_CARD);
        formCard.add(formScroll, BorderLayout.CENTER);
        formCard.setMinimumSize(new Dimension(300, 420));

        // Responsive SplitPane (Pencere boyutu değiştikçe tablo ve form orantılı esner)
        JSplitPane splitPane = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, tableCard, formCard);
        splitPane.setResizeWeight(0.64);
        splitPane.setDividerSize(10);
        splitPane.setBorder(BorderFactory.createEmptyBorder());
        splitPane.setOpaque(false);
        splitPane.setContinuousLayout(true);

        add(splitPane, BorderLayout.CENTER);

        applyRoleRestrictions();
        refreshData();
    }

    public void refreshData() {
        try {
            allCategories = categoryDAO.getAllCategories();
            applyFilter();
            resetForm();
        } catch (RuntimeException ex) {
            showError("Kategoriler yüklenemedi: " + ex.getMessage());
        }
    }

    private void applyFilter() {
        String query = searchField.getText().trim().toLowerCase(Locale.of("tr", "TR"));
        displayedCategories = new ArrayList<>();
        tableModel.setRowCount(0);

        for (Category cat : allCategories) {
            String name = cat.getName() != null ? cat.getName() : "";
            String desc = cat.getDescription() != null ? cat.getDescription() : "";
            String img = cat.getImagePath() != null ? cat.getImagePath() : "";

            boolean matches = query.isEmpty()
                    || name.toLowerCase(Locale.of("tr", "TR")).contains(query)
                    || desc.toLowerCase(Locale.of("tr", "TR")).contains(query);

            if (matches) {
                displayedCategories.add(cat);
                tableModel.addRow(new Object[]{cat.getId(), name, desc, img});
            }
        }

        countLabel.setText("Toplam " + displayedCategories.size() + " / " + allCategories.size() + " kategori gösteriliyor");
    }

    private void onTableSelectionChanged() {
        int viewRow = categoryTable.getSelectedRow();
        if (viewRow < 0) {
            return;
        }
        int modelRow = categoryTable.convertRowIndexToModel(viewRow);
        if (modelRow < 0 || modelRow >= displayedCategories.size()) {
            return;
        }

        selectedCategory = displayedCategories.get(modelRow);
        formTitleLabel.setText("Kategori Düzenle (#" + selectedCategory.getId() + ")");
        nameField.setText(selectedCategory.getName() != null ? selectedCategory.getName() : "");
        imagePathField.setText(selectedCategory.getImagePath() != null ? selectedCategory.getImagePath() : "");
        descriptionArea.setText(selectedCategory.getDescription() != null ? selectedCategory.getDescription() : "");
        saveButton.setText("Değişiklikleri Kaydet");
        deleteButton.setEnabled(hasManagePermission());
        updateImagePreview();
    }

    private void handleSave() {
        if (!hasManagePermission()) {
            showError("Kategori düzenleme yetkiniz bulunmuyor.");
            return;
        }

        String name = nameField.getText().trim();
        String description = descriptionArea.getText().trim();
        String imagePath = imagePathField.getText().trim();

        if (name.isEmpty()) {
            showWarning("Kategori adı boş bırakılamaz.");
            nameField.requestFocusInWindow();
            return;
        }

        try {
            if (selectedCategory == null) {
                Category newCategory = new Category(0, name, description, imagePath);
                categoryDAO.addCategory(newCategory);
                showInfo("'" + name + "' kategorisi başarıyla eklendi.");
            } else {
                selectedCategory.setName(name);
                selectedCategory.setDescription(description);
                selectedCategory.setImagePath(imagePath);
                categoryDAO.updateCategory(selectedCategory);
                showInfo("'" + name + "' kategorisi başarıyla güncellendi.");
            }

            refreshData();
            notifyExternalListeners();
        } catch (IllegalArgumentException | SecurityException ex) {
            showWarning(ex.getMessage());
        } catch (RuntimeException ex) {
            showError("İşlem sırasında bir hata oluştu: " + ex.getMessage());
        }
    }

    private void handleDelete() {
        if (!hasManagePermission()) {
            showError("Kategori silme yetkiniz bulunmuyor.");
            return;
        }
        if (selectedCategory == null) {
            showWarning("Lütfen silmek için listeden bir kategori seçin.");
            return;
        }

        int confirm = JOptionPane.showConfirmDialog(
                this,
                "'" + selectedCategory.getName() + "' kategorisini silmek istediğinize emin misiniz?",
                "Kategori Silme Onayı",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.WARNING_MESSAGE
        );
        if (confirm != JOptionPane.YES_OPTION) {
            return;
        }

        try {
            boolean deleted = categoryDAO.deleteCategory(selectedCategory.getId());
            if (!deleted) {
                showWarning("Bu kategoriye bağlı ürünler bulunduğu için silinemez.\n"
                        + "Önce ilgili ürünleri başka bir kategoriye taşıyın veya silin.");
                return;
            }

            showInfo("Kategori başarıyla silindi.");
            refreshData();
            notifyExternalListeners();
        } catch (SecurityException ex) {
            showWarning(ex.getMessage());
        } catch (RuntimeException ex) {
            showError("Kategori silinirken bir hata oluştu: " + ex.getMessage());
        }
    }

    private void resetForm() {
        selectedCategory = null;
        categoryTable.clearSelection();
        formTitleLabel.setText("Yeni Kategori Ekle");
        nameField.setText("");
        imagePathField.setText("");
        descriptionArea.setText("");
        saveButton.setText("Kategori Ekle");
        deleteButton.setEnabled(false);
        updateImagePreview();
    }

    private void updateImagePreview() {
        String path = imagePathField.getText().trim();
        String fallback = nameField.getText().trim().isEmpty() ? "Görsel Önizleme" : nameField.getText().trim();
        LunenComponents.setScaledImage(imagePreviewLabel, path, fallback, 260, 130);
    }

    private void applyRoleRestrictions() {
        boolean canManage = hasManagePermission();
        nameField.setEditable(canManage);
        imagePathField.setEditable(canManage);
        descriptionArea.setEditable(canManage);
        saveButton.setEnabled(canManage);
        deleteButton.setEnabled(false);
    }

    private boolean hasManagePermission() {
        return SessionManager.getInstance().hasPermission(Permission.MANAGE_CATEGORIES);
    }

    private void notifyExternalListeners() {
        if (onCategoryDataChanged != null) {
            onCategoryDataChanged.run();
        }
    }

    private JLabel createFieldLabel(String text) {
        JLabel lbl = new JLabel(text);
        lbl.setFont(LunenTheme.FONT_SMALL_BOLD);
        lbl.setForeground(LunenTheme.TEXT_SECONDARY);
        lbl.setAlignmentX(Component.LEFT_ALIGNMENT);
        return lbl;
    }

    private void showInfo(String message) {
        JOptionPane.showMessageDialog(this, message, "Bilgi", JOptionPane.INFORMATION_MESSAGE);
    }

    private void showWarning(String message) {
        JOptionPane.showMessageDialog(this, message, "Uyarı", JOptionPane.WARNING_MESSAGE);
    }

    private void showError(String message) {
        JOptionPane.showMessageDialog(this, message, "Hata", JOptionPane.ERROR_MESSAGE);
    }
}