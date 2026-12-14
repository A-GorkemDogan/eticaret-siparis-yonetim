package com.lunen.ui.admin;

import com.lunen.dao.BannerDAO;
import com.lunen.dao.CategoryDAO;
import com.lunen.dao.ProductDAO;
import com.lunen.model.Banner;
import com.lunen.model.Category;
import com.lunen.model.Product;
import com.lunen.ui.theme.LunenComponents;
import com.lunen.ui.theme.LunenImageScaler;
import com.lunen.ui.theme.LunenTheme;
import com.lunen.ui.theme.ResponsiveSplitPanel;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dialog;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.RenderingHints;
import java.awt.Window;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.text.ParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Editör ve Admin için tek pencere içinde çalışan Duyuru & Hero Banner yönetim paneli.
 * Ürün ve Kategori yönlendirmelerinde görselli hedef seçici, gösterim sırasında ise
 * mevcut banner sayısına göre 1..N sınırlandırmalı ve otomatik kaydırmalı sıralama sunar.
 */
public class BannerManagementPanel extends JPanel {

    private static final String[] TARGET_TYPES = {
            Banner.TARGET_NONE,
            Banner.TARGET_PC_BUILDER,
            Banner.TARGET_PRODUCT,
            Banner.TARGET_CATEGORY
    };

    private final BannerDAO bannerDAO;
    private final ProductDAO productDAO = new ProductDAO();
    private final CategoryDAO categoryDAO = new CategoryDAO();
    private final Map<Integer, String> productNameCache = new HashMap<>();
    private final Map<Integer, String> categoryNameCache = new HashMap<>();

    private final JLabel countTitleLabel;
    private final DefaultTableModel tableModel;
    private final JTable bannerTable;
    private final JButton toggleActiveBtn;
    private final JButton deleteBtn;

    private final JLabel formHeadingLabel;
    private final JTextField titleField;
    private final JTextField subtitleField;
    private final LunenImageDropZone imageDropZone;
    private final JComboBox<String> targetTypeCombo;
    private final JTextField targetDisplayField;
    private final JButton chooseTargetBtn;
    private final JLabel targetIdHintLabel;
    private final JLabel orderFieldLabel;
    private final JSpinner orderSpinner;
    private final JCheckBox activeCheckBox;
    private final JLabel auditInfoLabel;
    private final JLabel formStatusLabel;
    private final JButton saveBtn;

    private List<Banner> currentBanners = new ArrayList<>();
    private Banner editingBanner;
    private Integer selectedTargetId;
    private boolean updatingForm = false;
    private Runnable onBannersChanged;

    public BannerManagementPanel(BannerDAO bannerDAO) {
        super(new BorderLayout());
        this.bannerDAO = bannerDAO;
        setOpaque(false);

        // =====================================================================
        // SOL KART: MEVCUT BANNER LİSTESİ VE HIZLI AKSİYONLAR
        // =====================================================================
        JPanel listCard = LunenComponents.createCardPanel(new BorderLayout(0, 14), 22);

        JPanel listHeader = new JPanel(new BorderLayout(10, 0));
        listHeader.setOpaque(false);

        countTitleLabel = new JLabel("Duyuru & Kampanya Bannerları");
        countTitleLabel.setFont(LunenTheme.FONT_H2);
        countTitleLabel.setForeground(LunenTheme.TEXT_PRIMARY);

        JPanel listHeaderActions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        listHeaderActions.setOpaque(false);

        JButton refreshBtn = LunenComponents.createSecondaryButton("Yenile");
        refreshBtn.addActionListener(e -> refreshData());

        JButton newBtn = LunenComponents.createPrimaryButton("+ Yeni Banner");
        newBtn.addActionListener(e -> startCreateMode());

        listHeaderActions.add(refreshBtn);
        listHeaderActions.add(newBtn);

        listHeader.add(countTitleLabel, BorderLayout.WEST);
        listHeader.add(listHeaderActions, BorderLayout.EAST);

        tableModel = new DefaultTableModel(
                new String[]{"Sıra", "Başlık", "Yönlendirme", "Durum", "Oluşturan"}, 0
        ) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };

        bannerTable = new JTable(tableModel);
        LunenComponents.styleTable(bannerTable);
        bannerTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        bannerTable.getColumnModel().getColumn(0).setPreferredWidth(46);
        bannerTable.getColumnModel().getColumn(0).setMaxWidth(60);
        bannerTable.getColumnModel().getColumn(1).setPreferredWidth(195);
        bannerTable.getColumnModel().getColumn(2).setPreferredWidth(165);
        bannerTable.getColumnModel().getColumn(3).setPreferredWidth(76);
        bannerTable.getColumnModel().getColumn(3).setMaxWidth(90);
        bannerTable.getColumnModel().getColumn(4).setPreferredWidth(115);

        DefaultTableCellRenderer centerRenderer = new DefaultTableCellRenderer();
        centerRenderer.setHorizontalAlignment(SwingConstants.CENTER);
        bannerTable.getColumnModel().getColumn(0).setCellRenderer(centerRenderer);

        bannerTable.getColumnModel().getColumn(3).setCellRenderer(new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected,
                                                           boolean hasFocus, int row, int column) {
                JLabel lbl = (JLabel) super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
                lbl.setHorizontalAlignment(SwingConstants.CENTER);
                lbl.setFont(LunenTheme.FONT_SMALL_BOLD);
                boolean active = "Aktif".equals(value);
                if (!isSelected) {
                    lbl.setForeground(active ? LunenTheme.SUCCESS : LunenTheme.TEXT_MUTED);
                }
                return lbl;
            }
        });

        bannerTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                onRowSelected();
            }
        });

        JScrollPane tableScroll = new JScrollPane(bannerTable);
        tableScroll.setColumnHeaderView(bannerTable.getTableHeader());
        tableScroll.setBorder(BorderFactory.createLineBorder(LunenTheme.BORDER));
        tableScroll.getViewport().setBackground(LunenTheme.BG_CARD);
        tableScroll.setPreferredSize(new Dimension(460, 360));
        tableScroll.setMinimumSize(new Dimension(320, 280));

        JPanel listFooter = new JPanel(new BorderLayout(10, 0));
        listFooter.setOpaque(false);

        JLabel selectionHint = new JLabel("Düzenlemek için tablodan bir satır seçin.");
        selectionHint.setFont(LunenTheme.FONT_SMALL);
        selectionHint.setForeground(LunenTheme.TEXT_MUTED);

        JPanel rowActions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        rowActions.setOpaque(false);

        toggleActiveBtn = LunenComponents.createSecondaryButton("Aktif / Pasif Yap");
        toggleActiveBtn.setEnabled(false);
        toggleActiveBtn.addActionListener(e -> handleToggleActive());

        deleteBtn = LunenComponents.createDangerButton("Sil");
        deleteBtn.setEnabled(false);
        deleteBtn.addActionListener(e -> handleDelete());

        rowActions.add(toggleActiveBtn);
        rowActions.add(deleteBtn);

        listFooter.add(selectionHint, BorderLayout.WEST);
        listFooter.add(rowActions, BorderLayout.EAST);

        listCard.add(listHeader, BorderLayout.NORTH);
        listCard.add(tableScroll, BorderLayout.CENTER);
        listCard.add(listFooter, BorderLayout.SOUTH);

        // =====================================================================
        // SAĞ KART: BANNER EKLE / DÜZENLE FORMU
        // =====================================================================
        JPanel formCard = LunenComponents.createCardPanel(new GridBagLayout(), 22);
        int r = 0;

        formHeadingLabel = new JLabel("Yeni Banner Ekle");
        formHeadingLabel.setFont(LunenTheme.FONT_H2);
        formHeadingLabel.setForeground(LunenTheme.TEXT_PRIMARY);
        addFormRow(formCard, formHeadingLabel, r++, 0, 12);

        addFormRow(formCard, createFieldLabel("Banner Başlığı *"), r++, 0, 4);
        titleField = createInput("Ör. YAZ SEZONU OYUNCU FIRSATLARI");
        addFormRow(formCard, titleField, r++, 0, 10);

        addFormRow(formCard, createFieldLabel("Alt Başlık / Açıklama"), r++, 0, 4);
        subtitleField = createInput("Kısa kampanya veya duyuru metni");
        addFormRow(formCard, subtitleField, r++, 0, 10);

        addFormRow(formCard, createFieldLabel("Banner Görseli (opsiyonel)"), r++, 0, 4);
        imageDropZone = new LunenImageDropZone("banner", "Banner görselini sürükleyin veya seçin", 96);
        addFormRow(formCard, imageDropZone, r++, 0, 10);

        // Yönlendirme Türü + Görselli Hedef Seçici yan yana
        JPanel targetRow = new JPanel(new GridLayout(1, 2, 10, 0));
        targetRow.setOpaque(false);

        JPanel typeCol = new JPanel(new BorderLayout(0, 4));
        typeCol.setOpaque(false);
        typeCol.add(createFieldLabel("Yönlendirme Türü"), BorderLayout.NORTH);
        targetTypeCombo = new JComboBox<>(TARGET_TYPES);
        targetTypeCombo.setFont(LunenTheme.FONT_BODY);
        targetTypeCombo.setPreferredSize(new Dimension(120, 36));
        targetTypeCombo.setMinimumSize(new Dimension(100, 36));
        targetTypeCombo.setRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                                                          boolean isSelected, boolean cellHasFocus) {
                super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);
                setText(Banner.displayNameForTargetType(value != null ? value.toString() : null));
                return this;
            }
        });
        targetTypeCombo.addActionListener(e -> {
            if (!updatingForm) {
                onTargetTypeChanged();
            }
        });
        typeCol.add(targetTypeCombo, BorderLayout.CENTER);

        JPanel pickerCol = new JPanel(new BorderLayout(0, 4));
        pickerCol.setOpaque(false);
        pickerCol.add(createFieldLabel("Hedef Ürün / Kategori"), BorderLayout.NORTH);

        JPanel pickerInputRow = new JPanel(new BorderLayout(6, 0));
        pickerInputRow.setOpaque(false);

        targetDisplayField = createInput("Seçim yapılmadı");
        targetDisplayField.setEditable(false);
        targetDisplayField.setBackground(LunenTheme.BG_SUBTLE);
        targetDisplayField.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        targetDisplayField.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (chooseTargetBtn.isEnabled()) {
                    openTargetPickerDialog();
                }
            }
        });

        chooseTargetBtn = LunenComponents.createSecondaryButton("Seç...");
        chooseTargetBtn.setPreferredSize(new Dimension(74, 36));
        chooseTargetBtn.addActionListener(e -> openTargetPickerDialog());

        pickerInputRow.add(targetDisplayField, BorderLayout.CENTER);
        pickerInputRow.add(chooseTargetBtn, BorderLayout.EAST);
        pickerCol.add(pickerInputRow, BorderLayout.CENTER);

        targetRow.add(typeCol);
        targetRow.add(pickerCol);
        addFormRow(formCard, targetRow, r++, 0, 4);

        targetIdHintLabel = new JLabel(" ");
        targetIdHintLabel.setFont(LunenTheme.FONT_SMALL);
        targetIdHintLabel.setForeground(LunenTheme.TEXT_MUTED);
        addFormRow(formCard, targetIdHintLabel, r++, 0, 10);

        JPanel metaRow = new JPanel(new GridLayout(1, 2, 10, 0));
        metaRow.setOpaque(false);

        JPanel orderCol = new JPanel(new BorderLayout(0, 4));
        orderCol.setOpaque(false);
        orderFieldLabel = createFieldLabel("Gösterim Sırası (1–1)");
        orderCol.add(orderFieldLabel, BorderLayout.NORTH);
        orderSpinner = new JSpinner(new SpinnerNumberModel(1, 1, 1, 1));
        orderSpinner.setFont(LunenTheme.FONT_BODY);
        orderSpinner.setPreferredSize(new Dimension(100, 36));
        orderSpinner.setMinimumSize(new Dimension(80, 36));
        orderCol.add(orderSpinner, BorderLayout.CENTER);

        JPanel activeCol = new JPanel(new BorderLayout(0, 4));
        activeCol.setOpaque(false);
        activeCol.add(createFieldLabel("Yayın Durumu"), BorderLayout.NORTH);
        activeCheckBox = new JCheckBox("Vitrinde aktif göster", true);
        activeCheckBox.setOpaque(false);
        activeCheckBox.setFont(LunenTheme.FONT_BODY);
        activeCheckBox.setForeground(LunenTheme.TEXT_PRIMARY);
        activeCol.add(activeCheckBox, BorderLayout.CENTER);

        metaRow.add(orderCol);
        metaRow.add(activeCol);
        addFormRow(formCard, metaRow, r++, 0, 10);

        auditInfoLabel = new JLabel(" ");
        auditInfoLabel.setFont(LunenTheme.FONT_SMALL);
        auditInfoLabel.setForeground(LunenTheme.TEXT_MUTED);
        addFormRow(formCard, auditInfoLabel, r++, 0, 6);

        formStatusLabel = new JLabel(" ");
        formStatusLabel.setFont(LunenTheme.FONT_SMALL_BOLD);
        formStatusLabel.setForeground(LunenTheme.DANGER);
        formStatusLabel.setPreferredSize(new Dimension(100, 20));
        formStatusLabel.setMinimumSize(new Dimension(100, 20));
        addFormRow(formCard, formStatusLabel, r++, 0, 12);

        JPanel btnRow = new JPanel(new GridLayout(1, 2, 10, 0));
        btnRow.setOpaque(false);

        JButton clearBtn = LunenComponents.createSecondaryButton("Formu Temizle");
        clearBtn.setPreferredSize(new Dimension(100, 40));
        clearBtn.setMinimumSize(new Dimension(100, 40));
        clearBtn.addActionListener(e -> startCreateMode());

        saveBtn = LunenComponents.createPrimaryButton("Banner Kaydet");
        saveBtn.setPreferredSize(new Dimension(100, 40));
        saveBtn.setMinimumSize(new Dimension(100, 40));
        saveBtn.addActionListener(e -> handleSave());

        btnRow.add(clearBtn);
        btnRow.add(saveBtn);
        addFormRow(formCard, btnRow, r, 0, 0);

        ResponsiveSplitPanel split = new ResponsiveSplitPanel(listCard, formCard, 0.58, 0.42, 880, 20);
        add(split, BorderLayout.CENTER);

        updateTargetIdState();
    }

    private void updateOrderSpinnerBounds(int maxOrder, int selectedValue) {
        int safeMax = Math.max(1, maxOrder);
        int safeVal = Math.max(1, Math.min(selectedValue, safeMax));
        orderSpinner.setModel(new SpinnerNumberModel(safeVal, 1, safeMax, 1));
        orderFieldLabel.setText(safeMax == 1
                ? "Gösterim Sırası (1)"
                : "Gösterim Sırası (1–" + safeMax + ")");
    }

    private void reloadTargetCaches() {
        productNameCache.clear();
        categoryNameCache.clear();
        try {
            for (Product p : productDAO.getAllProducts(false)) {
                String brand = (p.getBrand() != null && !p.getBrand().isBlank()) ? (p.getBrand() + " ") : "";
                productNameCache.put(p.getId(), brand + p.getName());
            }
        } catch (Exception ignored) {
        }
        try {
            for (Category c : categoryDAO.getAllCategories()) {
                categoryNameCache.put(c.getId(), c.getName());
            }
        } catch (Exception ignored) {
        }
    }

    private String resolveTargetLabel(String targetType, Integer targetId) {
        if (targetId == null) return "";
        if (Banner.TARGET_PRODUCT.equals(targetType)) {
            String name = productNameCache.get(targetId);
            return name != null ? (name + " (#" + targetId + ")") : ("Ürün #" + targetId);
        }
        if (Banner.TARGET_CATEGORY.equals(targetType)) {
            String name = categoryNameCache.get(targetId);
            return name != null ? (name + " (#" + targetId + ")") : ("Kategori #" + targetId);
        }
        return "";
    }

    public void refreshData() {
        try {
            reloadTargetCaches();
            currentBanners = new ArrayList<>(bannerDAO.getAllBanners());
            currentBanners.sort(Comparator.comparingInt(Banner::getDisplayOrder).thenComparingInt(Banner::getId));

            tableModel.setRowCount(0);
            for (Banner b : currentBanners) {
                String targetSummary = b.getTargetTypeDisplayName();
                if (b.getTargetId() != null) {
                    String resolved = resolveTargetLabel(b.getTargetType(), b.getTargetId());
                    targetSummary = resolved.isEmpty()
                            ? (targetSummary + " (#" + b.getTargetId() + ")")
                            : resolved;
                }
                String creator = (b.getCreatedByName() != null && !b.getCreatedByName().isBlank())
                        ? b.getCreatedByName()
                        : (b.getCreatedBy() != null ? "Kullanıcı #" + b.getCreatedBy() : "Sistem");
                tableModel.addRow(new Object[]{
                        b.getDisplayOrder(),
                        b.getTitle(),
                        targetSummary,
                        b.isActive() ? "Aktif" : "Pasif",
                        creator
                });
            }
            countTitleLabel.setText("Duyuru & Kampanya Bannerları (" + currentBanners.size() + ")");
            startCreateMode();
        } catch (SecurityException ex) {
            showFormStatus(ex.getMessage(), true);
        } catch (Exception ex) {
            showFormStatus("Banner listesi alınamadı: " + ex.getMessage(), true);
        }
    }

    private void onRowSelected() {
        int row = bannerTable.getSelectedRow();
        if (row < 0 || row >= currentBanners.size()) {
            toggleActiveBtn.setEnabled(false);
            deleteBtn.setEnabled(false);
            return;
        }
        Banner selected = currentBanners.get(row);
        editingBanner = selected;

        toggleActiveBtn.setEnabled(true);
        toggleActiveBtn.setText(selected.isActive() ? "Pasife Al" : "Aktifleştir");
        deleteBtn.setEnabled(true);

        formHeadingLabel.setText("Banner Düzenle (#" + selected.getId() + ")");
        saveBtn.setText("Değişiklikleri Kaydet");

        updatingForm = true;
        try {
            titleField.setText(selected.getTitle() != null ? selected.getTitle() : "");
            subtitleField.setText(selected.getSubtitle() != null ? selected.getSubtitle() : "");
            imageDropZone.setImagePath(selected.getImagePath());
            selectedTargetId = selected.getTargetId();
            targetTypeCombo.setSelectedItem(selected.getTargetType());

            int maxOrder = Math.max(1, currentBanners.size());
            int rawOrder = selected.getDisplayOrder();
            int safeOrder = (rawOrder >= 1 && rawOrder <= maxOrder) ? rawOrder : (row + 1);
            updateOrderSpinnerBounds(maxOrder, safeOrder);

            activeCheckBox.setSelected(selected.isActive());
        } finally {
            updatingForm = false;
        }

        String creator = (selected.getCreatedByName() != null && !selected.getCreatedByName().isBlank())
                ? selected.getCreatedByName()
                : "Sistem";
        String createdAt = selected.getCreatedAt() != null ? " · " + selected.getCreatedAt() : "";
        auditInfoLabel.setText("Denetim İzi: " + creator + createdAt);
        showFormStatus(" ", false);
        updateTargetIdState();
    }

    private void startCreateMode() {
        editingBanner = null;
        bannerTable.clearSelection();
        toggleActiveBtn.setEnabled(false);
        toggleActiveBtn.setText("Aktif / Pasif Yap");
        deleteBtn.setEnabled(false);

        formHeadingLabel.setText("Yeni Banner Ekle");
        saveBtn.setText("Banner Kaydet");

        updatingForm = true;
        try {
            titleField.setText("");
            subtitleField.setText("");
            imageDropZone.clear();
            selectedTargetId = null;
            targetTypeCombo.setSelectedItem(Banner.TARGET_NONE);

            int nextOrder = currentBanners.size() + 1;
            updateOrderSpinnerBounds(nextOrder, nextOrder);

            activeCheckBox.setSelected(true);
        } finally {
            updatingForm = false;
        }

        auditInfoLabel.setText("Oluşturan (created_by) mevcut oturumunuzdan otomatik kaydedilir.");
        showFormStatus(" ", false);
        updateTargetIdState();
    }

    private void onTargetTypeChanged() {
        String selectedType = (String) targetTypeCombo.getSelectedItem();
        if (editingBanner == null || selectedType == null || !selectedType.equals(editingBanner.getTargetType())) {
            selectedTargetId = null;
        } else {
            selectedTargetId = editingBanner.getTargetId();
        }
        updateTargetIdState();
    }

    private void updateTargetIdState() {
        String selectedType = (String) targetTypeCombo.getSelectedItem();
        boolean needsTarget = Banner.TARGET_PRODUCT.equals(selectedType) || Banner.TARGET_CATEGORY.equals(selectedType);
        chooseTargetBtn.setEnabled(needsTarget);
        targetDisplayField.setEnabled(needsTarget);

        if (!needsTarget) {
            selectedTargetId = null;
            targetDisplayField.setText("Hedef gerekmiyor");
        } else if (selectedTargetId != null) {
            targetDisplayField.setText(resolveTargetLabel(selectedType, selectedTargetId));
        } else {
            targetDisplayField.setText(Banner.TARGET_PRODUCT.equals(selectedType)
                    ? "Ürün seçmek için tıklayın..."
                    : "Kategori seçmek için tıklayın...");
        }

        if (Banner.TARGET_PRODUCT.equals(selectedType)) {
            targetIdHintLabel.setText("'Seç...' butonuna tıklayarak görselli listeden ürün arayabilirsiniz.");
        } else if (Banner.TARGET_CATEGORY.equals(selectedType)) {
            targetIdHintLabel.setText("'Seç...' butonuna tıklayarak görselli listeden kategori seçebilirsiniz.");
        } else if (Banner.TARGET_PC_BUILDER.equals(selectedType)) {
            targetIdHintLabel.setText("Tıklandığında Kendi PC'ni Topla ekranına yönlendirir.");
        } else {
            targetIdHintLabel.setText("Bilgilendirme amaçlı tıklanmayan banner.");
        }
    }

    /** Ürün veya kategori için müşteri arama ekranı tarzında görselli ve canlı aramalı seçici açar. */
    private void openTargetPickerDialog() {
        String selectedType = (String) targetTypeCombo.getSelectedItem();
        boolean isProduct = Banner.TARGET_PRODUCT.equals(selectedType);
        boolean isCategory = Banner.TARGET_CATEGORY.equals(selectedType);
        if (!isProduct && !isCategory) return;

        reloadTargetCaches();
        Window owner = SwingUtilities.getWindowAncestor(this);
        JDialog dialog = new JDialog(
                owner,
                isProduct ? "Yönlendirilecek Ürünü Seç" : "Yönlendirilecek Kategoriyi Seç",
                Dialog.ModalityType.APPLICATION_MODAL
        );
        dialog.setSize(680, 540);
        dialog.setLocationRelativeTo(this);

        JPanel root = new JPanel(new BorderLayout(0, 12));
        root.setBackground(LunenTheme.BG_PAGE);
        root.setBorder(BorderFactory.createEmptyBorder(16, 18, 16, 18));

        JTextField searchBox = LunenComponents.createTextField(
                isProduct ? "Ürün adı, marka veya kategori ile ara..." : "Kategori adı veya açıklaması ile ara..."
        );
        searchBox.setPreferredSize(new Dimension(260, 40));

        JLabel resultCountLbl = new JLabel(" ");
        resultCountLbl.setFont(LunenTheme.FONT_SMALL_BOLD);
        resultCountLbl.setForeground(LunenTheme.TEXT_MUTED);

        JPanel topBar = new JPanel(new BorderLayout(0, 8));
        topBar.setOpaque(false);
        topBar.add(searchBox, BorderLayout.NORTH);
        topBar.add(resultCountLbl, BorderLayout.SOUTH);

        JPanel listStack = new JPanel();
        listStack.setOpaque(false);
        listStack.setLayout(new BoxLayout(listStack, BoxLayout.Y_AXIS));

        JPanel anchorPanel = new JPanel(new BorderLayout());
        anchorPanel.setOpaque(false);
        anchorPanel.add(listStack, BorderLayout.NORTH);

        JScrollPane listScroll = LunenComponents.createCleanScrollPane(anchorPanel);
        listScroll.getViewport().setBackground(LunenTheme.BG_PAGE);

        List<Product> allProds = isProduct ? productDAO.getAllProducts(false) : List.of();
        List<Category> allCats = isCategory ? categoryDAO.getAllCategories() : List.of();

        Runnable renderItems = () -> {
            String q = searchBox.getText().trim().toLowerCase(Locale.of("tr", "TR"));
            listStack.removeAll();
            int shown = 0;

            if (isProduct) {
                for (Product p : allProds) {
                    String name = p.getName() != null ? p.getName() : "";
                    String brand = p.getBrand() != null ? p.getBrand() : "";
                    String cat = p.getCategoryName() != null ? p.getCategoryName() : "";
                    String haystack = (brand + " " + name + " " + cat + " " + p.getId()).toLowerCase(Locale.of("tr", "TR"));
                    if (!q.isEmpty() && !haystack.contains(q)) continue;

                    String sub = (brand.isBlank() ? "LUNEN" : brand)
                            + " · " + (cat.isBlank() ? "Genel" : cat)
                            + " · " + (p.getMinPrice() > 0 ? LunenTheme.formatPrice(p.getMinPrice()) : "Fiyat yok")
                            + (p.isActive() ? "" : " · [Pasif]");
                    boolean current = selectedTargetId != null && selectedTargetId == p.getId();

                    if (shown > 0) listStack.add(Box.createVerticalStrut(8));
                    listStack.add(createPickerCard(p.getId(), name, sub, p.getImagePath(), current, () -> {
                        selectedTargetId = p.getId();
                        updateTargetIdState();
                        dialog.dispose();
                    }));
                    shown++;
                }
            } else {
                for (Category c : allCats) {
                    String name = c.getName() != null ? c.getName() : "";
                    String desc = c.getDescription() != null ? c.getDescription() : "";
                    String haystack = (name + " " + desc + " " + c.getId()).toLowerCase(Locale.of("tr", "TR"));
                    if (!q.isEmpty() && !haystack.contains(q)) continue;

                    boolean current = selectedTargetId != null && selectedTargetId == c.getId();
                    if (shown > 0) listStack.add(Box.createVerticalStrut(8));
                    listStack.add(createPickerCard(c.getId(), name, desc.isBlank() ? "Kategori #" + c.getId() : desc, c.getImagePath(), current, () -> {
                        selectedTargetId = c.getId();
                        updateTargetIdState();
                        dialog.dispose();
                    }));
                    shown++;
                }
            }

            if (shown == 0) {
                JLabel empty = new JLabel("Aramanızla eşleşen kayıt bulunamadı.");
                empty.setFont(LunenTheme.FONT_BODY);
                empty.setForeground(LunenTheme.TEXT_SECONDARY);
                empty.setBorder(BorderFactory.createEmptyBorder(20, 8, 20, 8));
                listStack.add(empty);
            }
            resultCountLbl.setText(shown + (isProduct ? " ürün listeleniyor" : " kategori listeleniyor"));
            listStack.revalidate();
            listStack.repaint();
        };

        searchBox.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { renderItems.run(); }
            @Override public void removeUpdate(DocumentEvent e) { renderItems.run(); }
            @Override public void changedUpdate(DocumentEvent e) { renderItems.run(); }
        });

        JButton closeBtn = LunenComponents.createSecondaryButton("Kapat");
        closeBtn.addActionListener(e -> dialog.dispose());
        JPanel bottomBar = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        bottomBar.setOpaque(false);
        bottomBar.add(closeBtn);

        root.add(topBar, BorderLayout.NORTH);
        root.add(listScroll, BorderLayout.CENTER);
        root.add(bottomBar, BorderLayout.SOUTH);

        renderItems.run();
        dialog.setContentPane(root);
        dialog.setVisible(true);
    }

    private JPanel createPickerCard(int id, String title, String subtitle, String imagePath,
                                    boolean selected, Runnable onChoose) {
        LunenComponents.RoundedPanel card = new LunenComponents.RoundedPanel(
                new BorderLayout(12, 0),
                12,
                selected ? new Color(0xF5, 0xF3, 0xFF) : LunenTheme.BG_CARD,
                selected ? LunenTheme.ACCENT : LunenTheme.BORDER
        );
        card.setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));
        card.setAlignmentX(Component.LEFT_ALIGNMENT);
        card.setMaximumSize(new Dimension(Integer.MAX_VALUE, 78));
        card.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

        BufferedImage img = LunenComponents.loadImage(imagePath);
        JPanel thumb = new JPanel() {
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.clip(new RoundRectangle2D.Float(0, 0, getWidth(), getHeight(), 8, 8));
                g2.setColor(Color.WHITE);
                g2.fillRect(0, 0, getWidth(), getHeight());
                if (img != null) {
                    LunenImageScaler.drawContain(g2, img, getWidth(), getHeight(), 3);
                } else {
                    g2.setColor(LunenTheme.BG_SUBTLE);
                    g2.fillRect(0, 0, getWidth(), getHeight());
                }
                g2.dispose();
            }
        };
        thumb.setOpaque(false);
        thumb.setPreferredSize(new Dimension(56, 56));

        JPanel textCol = new JPanel(new GridLayout(2, 1, 0, 2));
        textCol.setOpaque(false);

        JLabel titleLbl = new JLabel(title + "  (#" + id + ")");
        titleLbl.setFont(LunenTheme.FONT_BODY_BOLD);
        titleLbl.setForeground(LunenTheme.TEXT_PRIMARY);

        JLabel subLbl = new JLabel(subtitle);
        subLbl.setFont(LunenTheme.FONT_SMALL);
        subLbl.setForeground(LunenTheme.TEXT_SECONDARY);

        textCol.add(titleLbl);
        textCol.add(subLbl);

        JLabel selectHint = new JLabel(selected ? "Seçili" : "Seç →");
        selectHint.setFont(LunenTheme.FONT_SMALL_BOLD);
        selectHint.setForeground(selected ? LunenTheme.ACCENT : LunenTheme.TEXT_MUTED);

        card.add(thumb, BorderLayout.WEST);
        card.add(textCol, BorderLayout.CENTER);
        card.add(selectHint, BorderLayout.EAST);

        MouseAdapter clicker = new MouseAdapter() {
            @Override public void mouseEntered(MouseEvent e) { card.setBorderColor(LunenTheme.PRIMARY); }
            @Override public void mouseExited(MouseEvent e) { card.setBorderColor(selected ? LunenTheme.ACCENT : LunenTheme.BORDER); }
            @Override public void mouseClicked(MouseEvent e) { onChoose.run(); }
        };
        card.addMouseListener(clicker);
        thumb.addMouseListener(clicker);
        textCol.addMouseListener(clicker);
        titleLbl.addMouseListener(clicker);
        subLbl.addMouseListener(clicker);
        selectHint.addMouseListener(clicker);

        return card;
    }

    private void handleSave() {
        String title = titleField.getText().trim();
        String subtitle = subtitleField.getText().trim();
        String imagePath = imageDropZone.getImagePath();
        String targetType = (String) targetTypeCombo.getSelectedItem();
        boolean active = activeCheckBox.isSelected();

        int maxOrder = (editingBanner == null)
                ? (currentBanners.size() + 1)
                : Math.max(1, currentBanners.size());
        try {
            orderSpinner.commitEdit();
        } catch (ParseException ex) {
            showFormStatus("Gösterim sırası 1 ile " + maxOrder + " arasında bir tam sayı olmalıdır.", true);
            return;
        }

        int displayOrder = ((Number) orderSpinner.getValue()).intValue();
        if (displayOrder < 1 || displayOrder > maxOrder) {
            showFormStatus("Gösterim sırası 1 ile " + maxOrder + " arasında olmalıdır.", true);
            return;
        }

        Integer targetId = null;
        if (Banner.TARGET_PRODUCT.equals(targetType) || Banner.TARGET_CATEGORY.equals(targetType)) {
            if (selectedTargetId == null || selectedTargetId <= 0) {
                showFormStatus("Lütfen 'Seç...' butonundan hedef ürün veya kategori seçin.", true);
                return;
            }
            targetId = selectedTargetId;
        }

        try {
            if (editingBanner == null) {
                Banner created = new Banner();
                created.setTitle(title);
                created.setSubtitle(subtitle);
                created.setImagePath(imagePath);
                created.setTargetType(targetType);
                created.setTargetId(targetId);
                created.setDisplayOrder(displayOrder);
                created.setActive(active);
                reorderAndCreateBanner(created, displayOrder);
                refreshData();
                showFormStatus("Yeni banner " + displayOrder + ". sıraya eklendi ve vitrine yansıtıldı.", false);
            } else {
                editingBanner.setTitle(title);
                editingBanner.setSubtitle(subtitle);
                editingBanner.setImagePath(imagePath);
                editingBanner.setTargetType(targetType);
                editingBanner.setTargetId(targetId);
                editingBanner.setDisplayOrder(displayOrder);
                editingBanner.setActive(active);
                reorderAndUpdateBanner(editingBanner, displayOrder);
                refreshData();
                showFormStatus("Banner güncellendi ve sıralama düzenlendi.", false);
            }
            notifyBannersChanged();
        } catch (IllegalArgumentException | SecurityException ex) {
            showFormStatus(ex.getMessage(), true);
        } catch (Exception ex) {
            showFormStatus("İşlem kaydedilemedi: " + ex.getMessage(), true);
        }
    }

    /** Yeni bannerı hedef sıraya yerleştirir ve diğer bannerları 1..N düzeninde kaydırır. */
    private void reorderAndCreateBanner(Banner created, int targetOrder) {
        List<Banner> ordered = new ArrayList<>(currentBanners);
        ordered.sort(Comparator.comparingInt(Banner::getDisplayOrder).thenComparingInt(Banner::getId));

        int insertIdx = Math.max(0, Math.min(targetOrder - 1, ordered.size()));
        for (int i = 0; i < ordered.size(); i++) {
            int nextOrder = (i < insertIdx) ? (i + 1) : (i + 2);
            Banner existing = ordered.get(i);
            if (existing.getDisplayOrder() != nextOrder) {
                existing.setDisplayOrder(nextOrder);
                bannerDAO.updateBanner(existing);
            }
        }
        created.setDisplayOrder(insertIdx + 1);
        bannerDAO.createBanner(created);
    }

    /** Düzenlenen bannerı hedef sıraya taşır ve diğer bannerları boşluksuz 1..N sırasına hizalar. */
    private void reorderAndUpdateBanner(Banner edited, int targetOrder) {
        List<Banner> reordered = new ArrayList<>();
        for (Banner b : currentBanners) {
            if (b.getId() != edited.getId()) {
                reordered.add(b);
            }
        }
        reordered.sort(Comparator.comparingInt(Banner::getDisplayOrder).thenComparingInt(Banner::getId));

        int insertIdx = Math.max(0, Math.min(targetOrder - 1, reordered.size()));
        reordered.add(insertIdx, edited);

        for (int i = 0; i < reordered.size(); i++) {
            Banner b = reordered.get(i);
            int desiredOrder = i + 1;
            if (b.getId() == edited.getId()) {
                edited.setDisplayOrder(desiredOrder);
                bannerDAO.updateBanner(edited);
            } else if (b.getDisplayOrder() != desiredOrder) {
                b.setDisplayOrder(desiredOrder);
                bannerDAO.updateBanner(b);
            }
        }
    }

    /** Silme sonrasında kalan bannerların sıra numaralarını 1..N olarak sıkıştırır. */
    private void compactBannerOrders() {
        List<Banner> remaining = new ArrayList<>(bannerDAO.getAllBanners());
        remaining.sort(Comparator.comparingInt(Banner::getDisplayOrder).thenComparingInt(Banner::getId));
        for (int i = 0; i < remaining.size(); i++) {
            Banner b = remaining.get(i);
            int desiredOrder = i + 1;
            if (b.getDisplayOrder() != desiredOrder) {
                b.setDisplayOrder(desiredOrder);
                bannerDAO.updateBanner(b);
            }
        }
    }

    private void handleToggleActive() {
        if (editingBanner == null) return;
        try {
            boolean nextState = !editingBanner.isActive();
            bannerDAO.setBannerActive(editingBanner.getId(), nextState);
            refreshData();
            showFormStatus(nextState ? "Banner yayına alındı." : "Banner pasife alındı.", false);
            notifyBannersChanged();
        } catch (Exception ex) {
            showFormStatus(ex.getMessage(), true);
        }
    }

    private void handleDelete() {
        if (editingBanner == null) return;
        int confirm = JOptionPane.showConfirmDialog(
                this,
                "\"" + editingBanner.getTitle() + "\" banner kaydını silmek istediğinize emin misiniz?",
                "Banner Sil",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.WARNING_MESSAGE
        );
        if (confirm != JOptionPane.YES_OPTION) return;

        try {
            bannerDAO.deleteBanner(editingBanner.getId());
            compactBannerOrders();
            refreshData();
            showFormStatus("Banner silindi ve sıralama güncellendi.", false);
            notifyBannersChanged();
        } catch (Exception ex) {
            showFormStatus(ex.getMessage(), true);
        }
    }

    private void notifyBannersChanged() {
        if (onBannersChanged != null) {
            onBannersChanged.run();
        }
    }

    private void showFormStatus(String msg, boolean error) {
        formStatusLabel.setForeground(error ? LunenTheme.DANGER : LunenTheme.SUCCESS);
        formStatusLabel.setText(msg != null && !msg.isBlank() ? msg : " ");
    }

    private JLabel createFieldLabel(String text) {
        JLabel lbl = new JLabel(text);
        lbl.setFont(LunenTheme.FONT_SMALL_BOLD);
        lbl.setForeground(LunenTheme.TEXT_PRIMARY);
        return lbl;
    }

    private JTextField createInput(String placeholder) {
        JTextField tf = LunenComponents.createTextField(placeholder);
        tf.setPreferredSize(new Dimension(120, 36));
        tf.setMinimumSize(new Dimension(100, 36));
        return tf;
    }

    private void addFormRow(JPanel parent, JComponent comp, int row, int topGap, int bottomGap) {
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridx = 0;
        gbc.gridy = row;
        gbc.weightx = 1.0;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.anchor = GridBagConstraints.NORTHWEST;
        gbc.insets = new Insets(topGap, 0, bottomGap, 0);
        parent.add(comp, gbc);
    }

    public void setOnBannersChanged(Runnable onBannersChanged) {
        this.onBannersChanged = onBannersChanged;
    }
}