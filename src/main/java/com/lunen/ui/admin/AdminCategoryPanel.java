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
import javax.swing.JCheckBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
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
 * Yönetici Kategori Yönetim Ekranı (Tek Pencere Kart Düzeni):
 * Kategori ekleme, listeleme, arama, güncelleme, sürükle-bırak görsel yükleme ve pasife alma / aktif etme işlemlerini yönetir.
 */
public class AdminCategoryPanel extends JPanel {

    private final CategoryDAO categoryDAO;
    private Runnable onCategoryDataChanged;

    private List<Category> allCategories = new ArrayList<>();
    private List<Category> displayedCategories = new ArrayList<>();
    private Category selectedCategory;

    private final JLabel countTitleLabel;
    private final JTextField searchField;
    private final DefaultTableModel tableModel;
    private final JTable categoryTable;
    private final JButton toggleActiveButton;

    private final JLabel formTitleLabel;
    private final LunenImageDropZone imageDropZone;
    private JTextField nameField;
    private final JTextArea descriptionArea;
    private final JCheckBox activeCheckBox;
    private final JLabel formStatusLabel;
    private final JButton saveButton;
    private final JButton clearButton;

    public AdminCategoryPanel() {
        this(new CategoryDAO(), null);
    }

    public AdminCategoryPanel(Runnable onCategoryDataChanged) {
        this(new CategoryDAO(), onCategoryDataChanged);
    }

    public AdminCategoryPanel(CategoryDAO categoryDAO, Runnable onCategoryDataChanged) {
        super(new BorderLayout());
        this.categoryDAO = categoryDAO != null ? categoryDAO : new CategoryDAO();
        this.onCategoryDataChanged = onCategoryDataChanged;
        setOpaque(false);

        // =====================================================================
        // SOL KART: KATEGORİ LİSTESİ, ARAMA VE HIZLI AKSİYONLAR
        // =====================================================================
        JPanel listCard = LunenComponents.createCardPanel(new BorderLayout(0, 12), 22);

        JPanel listTopBlock = new JPanel(new BorderLayout(0, 10));
        listTopBlock.setOpaque(false);

        JPanel listHeader = new JPanel(new BorderLayout(10, 0));
        listHeader.setOpaque(false);

        countTitleLabel = new JLabel("Mağaza Kategorileri");
        countTitleLabel.setFont(LunenTheme.FONT_H2);
        countTitleLabel.setForeground(LunenTheme.TEXT_PRIMARY);

        JPanel headerActions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        headerActions.setOpaque(false);

        JButton refreshBtn = LunenComponents.createSecondaryButton("Yenile");
        refreshBtn.addActionListener(e -> refreshData());

        JButton newCategoryBtn = LunenComponents.createPrimaryButton("+ Yeni Kategori");
        newCategoryBtn.addActionListener(e -> {
            resetForm();
            nameField.requestFocusInWindow();
        });

        headerActions.add(refreshBtn);
        headerActions.add(newCategoryBtn);

        listHeader.add(countTitleLabel, BorderLayout.WEST);
        listHeader.add(headerActions, BorderLayout.EAST);

        searchField = LunenComponents.createTextField("Kategori adı veya açıklama ara...");
        searchField.setPreferredSize(new Dimension(240, 36));
        searchField.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { applyFilter(); }
            @Override public void removeUpdate(DocumentEvent e) { applyFilter(); }
            @Override public void changedUpdate(DocumentEvent e) { applyFilter(); }
        });

        listTopBlock.add(listHeader, BorderLayout.NORTH);
        listTopBlock.add(searchField, BorderLayout.SOUTH);

        tableModel = new DefaultTableModel(new Object[]{"ID", "Kategori Adı", "Açıklama", "Görsel Yolu", "Durum"}, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };

        categoryTable = new JTable(tableModel);
        LunenComponents.styleTable(categoryTable);
        categoryTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        categoryTable.setAutoCreateRowSorter(true);
        categoryTable.getColumnModel().getColumn(0).setMaxWidth(58);
        categoryTable.getColumnModel().getColumn(0).setPreferredWidth(48);
        categoryTable.getColumnModel().getColumn(0).setCellRenderer(AdminUiSupport.centeredCellRenderer());
        categoryTable.getColumnModel().getColumn(1).setPreferredWidth(165);
        categoryTable.getColumnModel().getColumn(2).setPreferredWidth(215);
        categoryTable.getColumnModel().getColumn(3).setPreferredWidth(135);
        categoryTable.getColumnModel().getColumn(4).setPreferredWidth(85);
        categoryTable.getColumnModel().getColumn(4).setCellRenderer(new ActiveStatusRenderer());

        categoryTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                onTableSelectionChanged();
            }
        });

        JScrollPane tableScroll = new JScrollPane(categoryTable);
        tableScroll.setColumnHeaderView(categoryTable.getTableHeader());
        tableScroll.setBorder(BorderFactory.createLineBorder(LunenTheme.BORDER));
        tableScroll.getViewport().setBackground(LunenTheme.BG_CARD);
        tableScroll.setPreferredSize(new Dimension(460, 380));

        JPanel listFooter = new JPanel(new BorderLayout(10, 0));
        listFooter.setOpaque(false);

        JLabel selectionHint = new JLabel("Düzenlemek veya yayın durumunu değiştirmek için tablodan bir kategori seçin.");
        selectionHint.setFont(LunenTheme.FONT_SMALL);
        selectionHint.setForeground(LunenTheme.TEXT_MUTED);

        JPanel rowActions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        rowActions.setOpaque(false);

        toggleActiveButton = LunenComponents.createSecondaryButton("Pasife Al / Aktif Et");
        toggleActiveButton.setEnabled(false);
        toggleActiveButton.addActionListener(e -> handleToggleActive());
        rowActions.add(toggleActiveButton);

        listFooter.add(selectionHint, BorderLayout.WEST);
        listFooter.add(rowActions, BorderLayout.EAST);

        listCard.add(listTopBlock, BorderLayout.NORTH);
        listCard.add(tableScroll, BorderLayout.CENTER);
        listCard.add(listFooter, BorderLayout.SOUTH);

        // =====================================================================
        // SAĞ KART: KATEGORİ EKLE / DÜZENLE FORMU (AYNI PENCERE İÇİNDE)
        // =====================================================================
        JPanel formCard = LunenComponents.createCardPanel(new BorderLayout(0, 10), 22);
        JPanel formContent = new JPanel();
        formContent.setOpaque(false);
        formContent.setLayout(new BoxLayout(formContent, BoxLayout.Y_AXIS));

        formTitleLabel = new JLabel("Yeni Kategori Ekle");
        formTitleLabel.setFont(LunenTheme.FONT_H2);
        formTitleLabel.setForeground(LunenTheme.TEXT_PRIMARY);
        formTitleLabel.setAlignmentX(Component.LEFT_ALIGNMENT);

        imageDropZone = new LunenImageDropZone("category", "Kategori görselini sürükleyin veya seçin", 112);

        nameField = LunenComponents.createTextField("Örn: Mekanik Klavyeler");
        nameField.setPreferredSize(new Dimension(120, 36));
        nameField.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
        nameField.setAlignmentX(Component.LEFT_ALIGNMENT);

        descriptionArea = new JTextArea(4, 20);
        descriptionArea.setFont(LunenTheme.FONT_BODY);
        descriptionArea.setLineWrap(true);
        descriptionArea.setWrapStyleWord(true);
        descriptionArea.setBorder(BorderFactory.createEmptyBorder(8, 10, 8, 10));

        JScrollPane descScroll = new JScrollPane(descriptionArea);
        descScroll.setBorder(BorderFactory.createLineBorder(LunenTheme.BORDER_STRONG, 1, true));
        descScroll.setMaximumSize(new Dimension(Integer.MAX_VALUE, 105));
        descScroll.setPreferredSize(new Dimension(260, 96));
        descScroll.setAlignmentX(Component.LEFT_ALIGNMENT);

        activeCheckBox = new JCheckBox("Kategoriyi mağaza vitrininde göster (Aktif)", true);
        activeCheckBox.setOpaque(false);
        activeCheckBox.setFont(LunenTheme.FONT_BODY_BOLD);
        activeCheckBox.setForeground(LunenTheme.TEXT_PRIMARY);
        activeCheckBox.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel infoNote = new JLabel(
                "<html><body style='width:280px'>Not: Pasife alınan kategoriler veri kaybı olmadan mağaza vitrininden gizlenir ve istendiğinde tekrar aktif edilebilir.</body></html>",
                SwingConstants.LEFT
        );
        infoNote.setFont(LunenTheme.FONT_SMALL);
        infoNote.setForeground(LunenTheme.TEXT_MUTED);
        infoNote.setAlignmentX(Component.LEFT_ALIGNMENT);

        formStatusLabel = new JLabel(" ");
        formStatusLabel.setFont(LunenTheme.FONT_SMALL_BOLD);
        formStatusLabel.setForeground(LunenTheme.DANGER);
        formStatusLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
        formStatusLabel.setMaximumSize(new Dimension(Integer.MAX_VALUE, 22));

        JPanel primaryActions = new JPanel(new GridLayout(1, 2, 10, 0));
        primaryActions.setOpaque(false);
        primaryActions.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
        primaryActions.setAlignmentX(Component.LEFT_ALIGNMENT);

        clearButton = LunenComponents.createSecondaryButton("Formu Temizle");
        clearButton.addActionListener(e -> resetForm());

        saveButton = LunenComponents.createPrimaryButton("Kategori Kaydet");
        saveButton.addActionListener(e -> handleSave());

        primaryActions.add(clearButton);
        primaryActions.add(saveButton);

        formContent.add(formTitleLabel);
        formContent.add(Box.createVerticalStrut(12));
        formContent.add(createFieldLabel("Kategori Görseli (opsiyonel)"));
        formContent.add(Box.createVerticalStrut(4));
        formContent.add(imageDropZone);
        formContent.add(Box.createVerticalStrut(12));
        formContent.add(createFieldLabel("Kategori Adı *"));
        formContent.add(Box.createVerticalStrut(4));
        formContent.add(nameField);
        formContent.add(Box.createVerticalStrut(10));
        formContent.add(createFieldLabel("Açıklama"));
        formContent.add(Box.createVerticalStrut(4));
        formContent.add(descScroll);
        formContent.add(Box.createVerticalStrut(10));
        formContent.add(activeCheckBox);
        formContent.add(Box.createVerticalStrut(8));
        formContent.add(infoNote);
        formContent.add(Box.createVerticalStrut(10));
        formContent.add(formStatusLabel);
        formContent.add(Box.createVerticalStrut(10));
        formContent.add(primaryActions);

        JScrollPane formScroll = LunenComponents.createCleanScrollPane(formContent);
        formScroll.getViewport().setBackground(LunenTheme.BG_CARD);
        formCard.add(formScroll, BorderLayout.CENTER);

        AdminUiSupport.AdminWorkspaceSplit split = new AdminUiSupport.AdminWorkspaceSplit(
                listCard, formCard, 0.60, 0.40, 880, 20, 520
        );
        add(split, BorderLayout.CENTER);

        applyRoleRestrictions();
    }

    public void refreshData() {
        applyRoleRestrictions();
        try {
            allCategories = categoryDAO.getAllCategories(false);
            applyFilter();
            resetForm();
        } catch (RuntimeException ex) {
            showFormStatus("Kategoriler yüklenemedi: " + ex.getMessage(), true);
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
                tableModel.addRow(new Object[]{
                        cat.getId(),
                        name,
                        desc,
                        img,
                        cat.isActive() ? "Aktif" : "Pasif"
                });
            }
        }

        if (displayedCategories.size() == allCategories.size()) {
            countTitleLabel.setText("Mağaza Kategorileri (" + allCategories.size() + ")");
        } else {
            countTitleLabel.setText("Mağaza Kategorileri (" + displayedCategories.size() + " / " + allCategories.size() + ")");
        }
    }

    private void onTableSelectionChanged() {
        int viewRow = categoryTable.getSelectedRow();
        if (viewRow < 0) {
            toggleActiveButton.setEnabled(false);
            toggleActiveButton.setText("Pasife Al / Aktif Et");
            return;
        }
        int modelRow = categoryTable.convertRowIndexToModel(viewRow);
        if (modelRow < 0 || modelRow >= displayedCategories.size()) {
            toggleActiveButton.setEnabled(false);
            toggleActiveButton.setText("Pasife Al / Aktif Et");
            return;
        }

        selectedCategory = displayedCategories.get(modelRow);
        formTitleLabel.setText("Kategori Düzenle (#" + selectedCategory.getId() + ")");
        nameField.setText(selectedCategory.getName() != null ? selectedCategory.getName() : "");
        imageDropZone.setImagePath(selectedCategory.getImagePath());
        descriptionArea.setText(selectedCategory.getDescription() != null ? selectedCategory.getDescription() : "");
        activeCheckBox.setSelected(selectedCategory.isActive());
        saveButton.setText("Değişiklikleri Kaydet");
        toggleActiveButton.setText(selectedCategory.isActive() ? "Pasife Al" : "Aktif Et");
        toggleActiveButton.setEnabled(hasManagePermission());
        showFormStatus(" ", false);
    }

    private void handleSave() {
        if (!hasManagePermission()) {
            showFormStatus("Kategori düzenleme yetkiniz bulunmuyor.", true);
            return;
        }

        String name = nameField.getText().trim();
        String description = descriptionArea.getText().trim();
        String imagePath = imageDropZone.getImagePath();
        boolean active = activeCheckBox.isSelected();

        if (name.isEmpty()) {
            showFormStatus("Kategori adı boş bırakılamaz.", true);
            nameField.requestFocusInWindow();
            return;
        }

        try {
            String feedback;
            if (selectedCategory == null) {
                Category newCategory = new Category(0, name, description, imagePath, active);
                categoryDAO.addCategory(newCategory);
                feedback = "'" + name + "' kategorisi eklendi ve vitrine yansıtıldı.";
            } else {
                selectedCategory.setName(name);
                selectedCategory.setDescription(description);
                selectedCategory.setImagePath(imagePath);
                selectedCategory.setActive(active);
                categoryDAO.updateCategory(selectedCategory);
                feedback = "'" + name + "' kategorisi güncellendi ve vitrine yansıtıldı.";
            }

            refreshData();
            showFormStatus(feedback, false);
            notifyExternalListeners();
        } catch (IllegalArgumentException | SecurityException ex) {
            showFormStatus(ex.getMessage(), true);
        } catch (RuntimeException ex) {
            showFormStatus("İşlem kaydedilemedi: " + ex.getMessage(), true);
        }
    }

    private void handleToggleActive() {
        if (!hasManagePermission()) {
            showFormStatus("Kategori durumunu değiştirme yetkiniz bulunmuyor.", true);
            return;
        }
        if (selectedCategory == null) {
            showFormStatus("Durum değiştirmek için tablodan bir kategori seçin.", true);
            return;
        }

        int keepId = selectedCategory.getId();
        boolean nextState = !selectedCategory.isActive();

        try {
            categoryDAO.setCategoryActive(keepId, nextState);
            allCategories = categoryDAO.getAllCategories(false);
            applyFilter();
            reselectCategoryById(keepId);
            showFormStatus(nextState
                    ? "Kategori tekrar aktif edildi ve mağaza vitrinine yansıtıldı."
                    : "Kategori pasife alındı ve mağaza vitrininden gizlendi.", false);
            notifyExternalListeners();
        } catch (SecurityException ex) {
            showFormStatus(ex.getMessage(), true);
        } catch (RuntimeException ex) {
            showFormStatus("Kategori durumu güncellenemedi: " + ex.getMessage(), true);
        }
    }

    private void reselectCategoryById(int categoryId) {
        for (int i = 0; i < displayedCategories.size(); i++) {
            if (displayedCategories.get(i).getId() == categoryId) {
                int viewRow = categoryTable.convertRowIndexToView(i);
                if (viewRow >= 0) {
                    categoryTable.setRowSelectionInterval(viewRow, viewRow);
                    return;
                }
            }
        }
        resetForm();
    }

    private void resetForm() {
        selectedCategory = null;
        categoryTable.clearSelection();
        formTitleLabel.setText("Yeni Kategori Ekle");
        nameField.setText("");
        imageDropZone.clear();
        descriptionArea.setText("");
        activeCheckBox.setSelected(true);
        saveButton.setText("Kategori Kaydet");
        toggleActiveButton.setText("Pasife Al / Aktif Et");
        toggleActiveButton.setEnabled(false);
        showFormStatus(" ", false);
    }

    private void applyRoleRestrictions() {
        boolean canManage = hasManagePermission();
        nameField.setEditable(canManage);
        imageDropZone.setEnabled(canManage);
        descriptionArea.setEditable(canManage);
        activeCheckBox.setEnabled(canManage);
        saveButton.setEnabled(canManage);
        if (!canManage) {
            toggleActiveButton.setEnabled(false);
        }
    }

    private boolean hasManagePermission() {
        return SessionManager.getInstance().hasPermission(Permission.MANAGE_CATEGORIES);
    }

    private void notifyExternalListeners() {
        if (onCategoryDataChanged != null) {
            onCategoryDataChanged.run();
        }
    }

    public void setOnCategoryDataChanged(Runnable onCategoryDataChanged) {
        this.onCategoryDataChanged = onCategoryDataChanged;
    }

    private void showFormStatus(String msg, boolean error) {
        formStatusLabel.setForeground(error ? LunenTheme.DANGER : LunenTheme.SUCCESS);
        formStatusLabel.setText(msg != null && !msg.isBlank() ? msg : " ");
    }

    private JLabel createFieldLabel(String text) {
        JLabel lbl = new JLabel(text);
        lbl.setFont(LunenTheme.FONT_SMALL_BOLD);
        lbl.setForeground(LunenTheme.TEXT_PRIMARY);
        lbl.setAlignmentX(Component.LEFT_ALIGNMENT);
        return lbl;
    }

    private static final class ActiveStatusRenderer extends AdminUiSupport.PillBadgeCellRenderer {
        @Override
        protected BadgeStyle resolveStyle(Object value) {
            String text = value != null ? value.toString() : "";
            if ("Aktif".equals(text)) {
                return new BadgeStyle("Aktif", LunenTheme.SUCCESS_SOFT, LunenTheme.SUCCESS);
            }
            return new BadgeStyle("Pasif", LunenTheme.BG_SUBTLE, LunenTheme.TEXT_MUTED);
        }
    }
}
