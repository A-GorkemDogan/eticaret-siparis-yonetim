package com.lunen.ui.admin;

import com.lunen.dao.BannerDAO;
import com.lunen.model.Banner;
import com.lunen.ui.theme.LunenComponents;
import com.lunen.ui.theme.LunenTheme;
import com.lunen.ui.theme.ResponsiveSplitPanel;

import javax.swing.BorderFactory;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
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
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.util.ArrayList;
import java.util.List;

/**
 * Editör ve Admin için tek pencere içinde çalışan Duyuru & Hero Banner yönetim paneli (Taraf A).
 * Tüm yazma/listeleme işlemleri BannerDAO üzerinden MANAGE_BANNERS yetkisi ve created_by denetim iziyle yapılır.
 */
public class BannerManagementPanel extends JPanel {

    private static final String[] TARGET_TYPES = {
            Banner.TARGET_NONE,
            Banner.TARGET_PC_BUILDER,
            Banner.TARGET_PRODUCT,
            Banner.TARGET_CATEGORY
    };

    private final BannerDAO bannerDAO;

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
    private final JTextField targetIdField;
    private final JLabel targetIdHintLabel;
    private final JSpinner orderSpinner;
    private final JCheckBox activeCheckBox;
    private final JLabel auditInfoLabel;
    private final JLabel formStatusLabel;
    private final JButton saveBtn;

    private List<Banner> currentBanners = new ArrayList<>();
    private Banner editingBanner;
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
        bannerTable.getColumnModel().getColumn(1).setPreferredWidth(210);
        bannerTable.getColumnModel().getColumn(2).setPreferredWidth(135);
        bannerTable.getColumnModel().getColumn(3).setPreferredWidth(76);
        bannerTable.getColumnModel().getColumn(3).setMaxWidth(90);
        bannerTable.getColumnModel().getColumn(4).setPreferredWidth(115);

        // Sıra sütunu ortalı
        DefaultTableCellRenderer centerRenderer = new DefaultTableCellRenderer();
        centerRenderer.setHorizontalAlignment(SwingConstants.CENTER);
        bannerTable.getColumnModel().getColumn(0).setCellRenderer(centerRenderer);

        // Durum sütunu renkli rozet stili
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
        // SAĞ KART: BANNER EKLE / DÜZENLE FORMU (AYNI PENCERE İÇİNDE)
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

        // Yönlendirme Türü + Hedef ID yan yana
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
        targetTypeCombo.addActionListener(e -> updateTargetIdState());
        typeCol.add(targetTypeCombo, BorderLayout.CENTER);

        JPanel idCol = new JPanel(new BorderLayout(0, 4));
        idCol.setOpaque(false);
        idCol.add(createFieldLabel("Hedef ID"), BorderLayout.NORTH);
        targetIdField = createInput("Ör. 1");
        idCol.add(targetIdField, BorderLayout.CENTER);

        targetRow.add(typeCol);
        targetRow.add(idCol);
        addFormRow(formCard, targetRow, r++, 0, 4);

        targetIdHintLabel = new JLabel(" ");
        targetIdHintLabel.setFont(LunenTheme.FONT_SMALL);
        targetIdHintLabel.setForeground(LunenTheme.TEXT_MUTED);
        addFormRow(formCard, targetIdHintLabel, r++, 0, 10);

        // Sıra Numarası + Aktiflik kutusu
        JPanel metaRow = new JPanel(new GridLayout(1, 2, 10, 0));
        metaRow.setOpaque(false);

        JPanel orderCol = new JPanel(new BorderLayout(0, 4));
        orderCol.setOpaque(false);
        orderCol.add(createFieldLabel("Gösterim Sırası"), BorderLayout.NORTH);
        orderSpinner = new JSpinner(new SpinnerNumberModel(1, 0, 999, 1));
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

    public void refreshData() {
        try {
            currentBanners = bannerDAO.getAllBanners();
            tableModel.setRowCount(0);
            for (Banner b : currentBanners) {
                String targetSummary = b.getTargetTypeDisplayName();
                if (b.getTargetId() != null) {
                    targetSummary += " (#" + b.getTargetId() + ")";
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

        titleField.setText(selected.getTitle() != null ? selected.getTitle() : "");
        subtitleField.setText(selected.getSubtitle() != null ? selected.getSubtitle() : "");
        imageDropZone.setImagePath(selected.getImagePath());
        targetTypeCombo.setSelectedItem(selected.getTargetType());
        targetIdField.setText(selected.getTargetId() != null ? String.valueOf(selected.getTargetId()) : "");
        orderSpinner.setValue(Math.max(0, selected.getDisplayOrder()));
        activeCheckBox.setSelected(selected.isActive());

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
        titleField.setText("");
        subtitleField.setText("");
        imageDropZone.clear();
        targetTypeCombo.setSelectedItem(Banner.TARGET_NONE);
        targetIdField.setText("");
        orderSpinner.setValue(currentBanners.size() + 1);
        activeCheckBox.setSelected(true);
        auditInfoLabel.setText("Oluşturan (created_by) mevcut oturumunuzdan otomatik kaydedilir.");
        showFormStatus(" ", false);
        updateTargetIdState();
    }

    private void updateTargetIdState() {
        String selectedType = (String) targetTypeCombo.getSelectedItem();
        boolean needsId = Banner.TARGET_PRODUCT.equals(selectedType) || Banner.TARGET_CATEGORY.equals(selectedType);
        targetIdField.setEnabled(needsId);
        if (!needsId) {
            targetIdField.setText("");
        }
        if (Banner.TARGET_PRODUCT.equals(selectedType)) {
            targetIdHintLabel.setText("Ürün ID girin (ör. 1: Wraith W1, 3: K65 Klavye, 19: Gamepad).");
        } else if (Banner.TARGET_CATEGORY.equals(selectedType)) {
            targetIdHintLabel.setText("Kategori ID girin (1–9 arası kategori kimliği).");
        } else if (Banner.TARGET_PC_BUILDER.equals(selectedType)) {
            targetIdHintLabel.setText("Tıklandığında Kendi PC'ni Topla ekranına yönlendirir.");
        } else {
            targetIdHintLabel.setText("Bilgilendirme amaçlı tıklanmayan banner.");
        }
    }

    private void handleSave() {
        String title = titleField.getText().trim();
        String subtitle = subtitleField.getText().trim();
        String imagePath = imageDropZone.getImagePath();
        String targetType = (String) targetTypeCombo.getSelectedItem();
        int displayOrder = ((Number) orderSpinner.getValue()).intValue();
        boolean active = activeCheckBox.isSelected();

        Integer targetId = null;
        if (Banner.TARGET_PRODUCT.equals(targetType) || Banner.TARGET_CATEGORY.equals(targetType)) {
            String rawId = targetIdField.getText().trim();
            if (rawId.isEmpty()) {
                showFormStatus("Seçilen yönlendirme türü için Hedef ID zorunludur.", true);
                return;
            }
            try {
                targetId = Integer.parseInt(rawId);
                if (targetId <= 0) {
                    showFormStatus("Hedef ID pozitif bir tam sayı olmalıdır.", true);
                    return;
                }
            } catch (NumberFormatException ex) {
                showFormStatus("Hedef ID yalnızca sayısal değer olmalıdır.", true);
                return;
            }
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
                bannerDAO.createBanner(created);
                refreshData();
                showFormStatus("Yeni banner eklendi ve vitrine yansıtıldı.", false);
            } else {
                editingBanner.setTitle(title);
                editingBanner.setSubtitle(subtitle);
                editingBanner.setImagePath(imagePath);
                editingBanner.setTargetType(targetType);
                editingBanner.setTargetId(targetId);
                editingBanner.setDisplayOrder(displayOrder);
                editingBanner.setActive(active);
                bannerDAO.updateBanner(editingBanner);
                refreshData();
                showFormStatus("Banner güncellendi ve vitrine yansıtıldı.", false);
            }
            notifyBannersChanged();
        } catch (IllegalArgumentException | SecurityException ex) {
            showFormStatus(ex.getMessage(), true);
        } catch (Exception ex) {
            showFormStatus("İşlem kaydedilemedi: " + ex.getMessage(), true);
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
            refreshData();
            showFormStatus("Banner silindi.", false);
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
