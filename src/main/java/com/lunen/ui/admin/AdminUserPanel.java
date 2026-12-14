package com.lunen.ui.admin;

import com.lunen.dao.UserDAO;
import com.lunen.model.User;
import com.lunen.security.Permission;
import com.lunen.security.SessionManager;
import com.lunen.ui.theme.LunenComponents;
import com.lunen.ui.theme.LunenTheme;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JScrollPane;
import javax.swing.JSeparator;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.GridLayout;
import java.util.ArrayList;
import java.util.List;

/**
 * Sistem Yöneticisi (ADMIN) için Kullanıcı & Rol Yönetimi ekranı.
 * Yalnızca MANAGE_USERS yetkisine sahip yöneticiler erişebilir; yöneticinin kendi rolünü
 * değiştirmesi hem arayüzde hem UserDAO katmanında engellenir.
 */
public class AdminUserPanel extends JPanel {

    private record RoleItem(String code, String label) {
        @Override public String toString() { return label; }
    }

    private static final RoleItem[] FILTER_ROLES = {
            new RoleItem("ALL", "Tüm Roller"),
            new RoleItem("CUSTOMER", "Müşteri"),
            new RoleItem("EDITOR", "Kampanya Editörü"),
            new RoleItem("PRODUCT_MANAGER", "Katalog Yöneticisi"),
            new RoleItem("ORDER_OPERATOR", "Sipariş Operatörü"),
            new RoleItem("ADMIN", "Sistem Yöneticisi")
    };

    private static final RoleItem[] ASSIGNABLE_ROLES = {
            new RoleItem("CUSTOMER", "Müşteri"),
            new RoleItem("EDITOR", "Kampanya Editörü"),
            new RoleItem("PRODUCT_MANAGER", "Katalog Yöneticisi"),
            new RoleItem("ORDER_OPERATOR", "Sipariş Operatörü"),
            new RoleItem("ADMIN", "Sistem Yöneticisi")
    };

    private final UserDAO userDAO;

    private List<User> displayedUsers = new ArrayList<>();
    private User selectedUser;

    private final JLabel countTitleLabel;
    private final JTextField searchField;
    private final JComboBox<RoleItem> roleFilterCombo;
    private final DefaultTableModel tableModel;
    private final JTable userTable;

    private final JLabel selectedUserInfoLabel;
    private final JComboBox<RoleItem> editRoleCombo;
    private final JButton updateRoleBtn;
    private final JLabel roleStatusLabel;

    private final JTextField newNameField;
    private final JTextField newEmailField;
    private final JTextField newPhoneField;
    private final JPasswordField newPassField;
    private final JComboBox<RoleItem> newRoleCombo;
    private final JLabel createStatusLabel;

    public AdminUserPanel(UserDAO userDAO) {
        super(new BorderLayout());
        this.userDAO = userDAO != null ? userDAO : new UserDAO();
        setOpaque(false);

        // =====================================================================
        // SOL KART: KULLANICI LİSTESİ, ARAMA VE ROL FİLTRESİ
        // =====================================================================
        JPanel listCard = LunenComponents.createCardPanel(new BorderLayout(0, 12), 22);

        JPanel topBlock = new JPanel(new BorderLayout(0, 10));
        topBlock.setOpaque(false);

        JPanel headerRow = new JPanel(new BorderLayout(10, 0));
        headerRow.setOpaque(false);

        countTitleLabel = new JLabel("Kullanıcı & Personel Listesi");
        countTitleLabel.setFont(LunenTheme.FONT_H2);
        countTitleLabel.setForeground(LunenTheme.TEXT_PRIMARY);

        JButton refreshBtn = LunenComponents.createSecondaryButton("Yenile");
        refreshBtn.addActionListener(e -> refreshData());

        headerRow.add(countTitleLabel, BorderLayout.WEST);
        headerRow.add(refreshBtn, BorderLayout.EAST);

        JPanel filterRow = new JPanel(new BorderLayout(8, 0));
        filterRow.setOpaque(false);

        searchField = LunenComponents.createTextField("Ad soyad, e-posta veya telefon ara...");
        searchField.setPreferredSize(new Dimension(200, 36));
        searchField.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { loadUsers(); }
            @Override public void removeUpdate(DocumentEvent e) { loadUsers(); }
            @Override public void changedUpdate(DocumentEvent e) { loadUsers(); }
        });

        roleFilterCombo = new JComboBox<>(FILTER_ROLES);
        roleFilterCombo.setFont(LunenTheme.FONT_BODY);
        roleFilterCombo.setPreferredSize(new Dimension(175, 36));
        roleFilterCombo.addActionListener(e -> loadUsers());

        filterRow.add(searchField, BorderLayout.CENTER);
        filterRow.add(roleFilterCombo, BorderLayout.EAST);

        topBlock.add(headerRow, BorderLayout.NORTH);
        topBlock.add(filterRow, BorderLayout.SOUTH);

        tableModel = new DefaultTableModel(
                new Object[]{"ID", "Ad Soyad", "E-posta", "Rol", "Kayıt Tarihi"}, 0
        ) {
            @Override public boolean isCellEditable(int row, int column) { return false; }
        };

        userTable = new JTable(tableModel);
        LunenComponents.styleTable(userTable);
        userTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        userTable.setAutoCreateRowSorter(true);
        userTable.getColumnModel().getColumn(0).setMaxWidth(52);
        userTable.getColumnModel().getColumn(0).setCellRenderer(AdminUiSupport.centeredCellRenderer());
        userTable.getColumnModel().getColumn(1).setPreferredWidth(155);
        userTable.getColumnModel().getColumn(2).setPreferredWidth(190);
        userTable.getColumnModel().getColumn(3).setPreferredWidth(135);
        userTable.getColumnModel().getColumn(3).setCellRenderer(new RoleBadgeRenderer());
        userTable.getColumnModel().getColumn(4).setPreferredWidth(120);

        userTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                onRowSelected();
            }
        });

        JScrollPane tableScroll = new JScrollPane(userTable);
        tableScroll.setColumnHeaderView(userTable.getTableHeader());
        tableScroll.setBorder(BorderFactory.createLineBorder(LunenTheme.BORDER));
        tableScroll.getViewport().setBackground(LunenTheme.BG_CARD);
        tableScroll.setPreferredSize(new Dimension(480, 380));

        JLabel hintLbl = new JLabel("Rolünü değiştirmek için tablodan bir kullanıcı seçin.");
        hintLbl.setFont(LunenTheme.FONT_SMALL);
        hintLbl.setForeground(LunenTheme.TEXT_MUTED);

        listCard.add(topBlock, BorderLayout.NORTH);
        listCard.add(tableScroll, BorderLayout.CENTER);
        listCard.add(hintLbl, BorderLayout.SOUTH);

        // =====================================================================
        // SAĞ KART: ROL GÜNCELLEME + YENİ PERSONEL / KULLANICI EKLEME
        // =====================================================================
        JPanel formCard = LunenComponents.createCardPanel(new BorderLayout(), 22);
        JPanel formContent = new JPanel();
        formContent.setOpaque(false);
        formContent.setLayout(new BoxLayout(formContent, BoxLayout.Y_AXIS));

        JLabel roleTitle = new JLabel("Rol & Yetki Güncelle");
        roleTitle.setFont(LunenTheme.FONT_H2);
        roleTitle.setForeground(LunenTheme.TEXT_PRIMARY);
        roleTitle.setAlignmentX(Component.LEFT_ALIGNMENT);

        selectedUserInfoLabel = new JLabel("Tablodan bir kullanıcı seçilmedi.");
        selectedUserInfoLabel.setFont(LunenTheme.FONT_SMALL);
        selectedUserInfoLabel.setForeground(LunenTheme.TEXT_SECONDARY);
        selectedUserInfoLabel.setAlignmentX(Component.LEFT_ALIGNMENT);

        JPanel roleEditRow = new JPanel(new BorderLayout(8, 0));
        roleEditRow.setOpaque(false);
        roleEditRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));
        roleEditRow.setAlignmentX(Component.LEFT_ALIGNMENT);

        editRoleCombo = new JComboBox<>(ASSIGNABLE_ROLES);
        editRoleCombo.setFont(LunenTheme.FONT_BODY);
        editRoleCombo.setEnabled(false);

        updateRoleBtn = LunenComponents.createPrimaryButton("Rolü Kaydet");
        updateRoleBtn.setEnabled(false);
        updateRoleBtn.addActionListener(e -> handleUpdateRole());

        roleEditRow.add(editRoleCombo, BorderLayout.CENTER);
        roleEditRow.add(updateRoleBtn, BorderLayout.EAST);

        roleStatusLabel = new JLabel(" ");
        roleStatusLabel.setFont(LunenTheme.FONT_SMALL_BOLD);
        roleStatusLabel.setAlignmentX(Component.LEFT_ALIGNMENT);

        JSeparator sep = new JSeparator();
        sep.setForeground(LunenTheme.BORDER);
        sep.setMaximumSize(new Dimension(Integer.MAX_VALUE, 2));
        sep.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel createTitle = new JLabel("Yeni Personel / Kullanıcı Ekle");
        createTitle.setFont(LunenTheme.FONT_H2);
        createTitle.setForeground(LunenTheme.TEXT_PRIMARY);
        createTitle.setAlignmentX(Component.LEFT_ALIGNMENT);

        newNameField = createField("Ad Soyad");
        newEmailField = createField("ornek@lunen.com");
        newPhoneField = createField("05XX XXX XX XX (opsiyonel)");

        newPassField = LunenComponents.createPasswordField("En az 6 karakter");
        newPassField.setPreferredSize(new Dimension(120, 36));
        newPassField.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
        newPassField.setAlignmentX(Component.LEFT_ALIGNMENT);

        newRoleCombo = new JComboBox<>(ASSIGNABLE_ROLES);
        newRoleCombo.setFont(LunenTheme.FONT_BODY);
        newRoleCombo.setSelectedIndex(1); // Varsayılan: Kampanya Editörü
        newRoleCombo.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
        newRoleCombo.setAlignmentX(Component.LEFT_ALIGNMENT);

        createStatusLabel = new JLabel(" ");
        createStatusLabel.setFont(LunenTheme.FONT_SMALL_BOLD);
        createStatusLabel.setAlignmentX(Component.LEFT_ALIGNMENT);

        JPanel createBtns = new JPanel(new GridLayout(1, 2, 10, 0));
        createBtns.setOpaque(false);
        createBtns.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
        createBtns.setAlignmentX(Component.LEFT_ALIGNMENT);

        JButton clearBtn = LunenComponents.createSecondaryButton("Temizle");
        clearBtn.addActionListener(e -> clearCreateForm());

        JButton createBtn = LunenComponents.createPrimaryButton("Hesap Oluştur");
        createBtn.addActionListener(e -> handleCreateUser());

        createBtns.add(clearBtn);
        createBtns.add(createBtn);

        formContent.add(roleTitle);
        formContent.add(Box.createVerticalStrut(6));
        formContent.add(selectedUserInfoLabel);
        formContent.add(Box.createVerticalStrut(10));
        formContent.add(roleEditRow);
        formContent.add(Box.createVerticalStrut(6));
        formContent.add(roleStatusLabel);
        formContent.add(Box.createVerticalStrut(14));
        formContent.add(sep);
        formContent.add(Box.createVerticalStrut(14));
        formContent.add(createTitle);
        formContent.add(Box.createVerticalStrut(10));
        formContent.add(createLabel("Ad Soyad *"));
        formContent.add(Box.createVerticalStrut(4));
        formContent.add(newNameField);
        formContent.add(Box.createVerticalStrut(8));
        formContent.add(createLabel("E-posta *"));
        formContent.add(Box.createVerticalStrut(4));
        formContent.add(newEmailField);
        formContent.add(Box.createVerticalStrut(8));
        formContent.add(createLabel("Telefon"));
        formContent.add(Box.createVerticalStrut(4));
        formContent.add(newPhoneField);
        formContent.add(Box.createVerticalStrut(8));
        formContent.add(createLabel("Geçici Şifre *"));
        formContent.add(Box.createVerticalStrut(4));
        formContent.add(newPassField);
        formContent.add(Box.createVerticalStrut(8));
        formContent.add(createLabel("Atanacak Rol *"));
        formContent.add(Box.createVerticalStrut(4));
        formContent.add(newRoleCombo);
        formContent.add(Box.createVerticalStrut(8));
        formContent.add(createStatusLabel);
        formContent.add(Box.createVerticalStrut(10));
        formContent.add(createBtns);

        JScrollPane formScroll = LunenComponents.createCleanScrollPane(formContent);
        formScroll.getViewport().setBackground(LunenTheme.BG_CARD);
        formCard.add(formScroll, BorderLayout.CENTER);

        AdminUiSupport.AdminWorkspaceSplit split = new AdminUiSupport.AdminWorkspaceSplit(
                listCard, formCard, 0.58, 0.42, 880, 20, 540
        );
        add(split, BorderLayout.CENTER);
    }

    public void refreshData() {
        roleStatusLabel.setText(" ");
        createStatusLabel.setText(" ");
        loadUsers();
    }

    private void loadUsers() {
        if (!SessionManager.getInstance().hasPermission(Permission.MANAGE_USERS)) {
            return;
        }
        try {
            String query = searchField.getText().trim();
            RoleItem filter = (RoleItem) roleFilterCombo.getSelectedItem();
            String roleCode = filter != null ? filter.code() : "ALL";

            displayedUsers = userDAO.getAllUsers(query, roleCode);
            tableModel.setRowCount(0);
            for (User u : displayedUsers) {
                tableModel.addRow(new Object[]{
                        u.getId(),
                        u.getFullName(),
                        u.getEmail(),
                        u.getRole(),
                        u.getCreatedAt() != null ? u.getCreatedAt() : "-"
                });
            }
            countTitleLabel.setText("Kullanıcı & Personel Listesi (" + displayedUsers.size() + ")");
            selectedUser = null;
            editRoleCombo.setEnabled(false);
            updateRoleBtn.setEnabled(false);
            selectedUserInfoLabel.setText("Tablodan bir kullanıcı seçilmedi.");
        } catch (RuntimeException ex) {
            setStatus(roleStatusLabel, ex.getMessage(), true);
        }
    }

    private void onRowSelected() {
        int viewRow = userTable.getSelectedRow();
        if (viewRow < 0) return;
        int modelRow = userTable.convertRowIndexToModel(viewRow);
        if (modelRow < 0 || modelRow >= displayedUsers.size()) return;

        selectedUser = displayedUsers.get(modelRow);
        for (int i = 0; i < ASSIGNABLE_ROLES.length; i++) {
            if (ASSIGNABLE_ROLES[i].code().equalsIgnoreCase(selectedUser.getRole())) {
                editRoleCombo.setSelectedIndex(i);
                break;
            }
        }

        User currentUser = SessionManager.getInstance().getCurrentUser();
        boolean isSelf = currentUser != null && currentUser.getId() == selectedUser.getId();
        boolean canManage = SessionManager.getInstance().hasPermission(Permission.MANAGE_USERS);

        if (isSelf) {
            selectedUserInfoLabel.setText("Seçili: " + selectedUser.getFullName() + " (Mevcut Oturumunuz)");
            editRoleCombo.setEnabled(false);
            updateRoleBtn.setEnabled(false);
            roleStatusLabel.setForeground(LunenTheme.INFO);
            roleStatusLabel.setText("Güvenlik kuralı: Kendi yönetici (ADMIN) rolünüzü değiştiremezsiniz.");
        } else {
            selectedUserInfoLabel.setText("Seçili: " + selectedUser.getFullName() + " (" + selectedUser.getEmail() + ")");
            editRoleCombo.setEnabled(canManage);
            updateRoleBtn.setEnabled(canManage);
            roleStatusLabel.setText(" ");
        }
    }

    private void handleUpdateRole() {
        if (selectedUser == null) return;
        RoleItem chosen = (RoleItem) editRoleCombo.getSelectedItem();
        if (chosen == null) return;

        if (chosen.code().equalsIgnoreCase(selectedUser.getRole())) {
            roleStatusLabel.setForeground(LunenTheme.INFO);
            roleStatusLabel.setText("Kullanıcı zaten '" + chosen.label() + "' rolüne sahip.");
            return;
        }

        try {
            userDAO.updateUserRole(selectedUser.getId(), chosen.code());
            String updatedName = selectedUser.getFullName();
            loadUsers();
            setStatus(roleStatusLabel, updatedName + " rolü '" + chosen.label() + "' olarak güncellendi.", false);
        } catch (IllegalArgumentException | SecurityException ex) {
            setStatus(roleStatusLabel, ex.getMessage(), true);
        } catch (RuntimeException ex) {
            setStatus(roleStatusLabel, "Rol güncellenemedi: " + ex.getMessage(), true);
        }
    }

    private void handleCreateUser() {
        RoleItem chosenRole = (RoleItem) newRoleCombo.getSelectedItem();
        String roleCode = chosenRole != null ? chosenRole.code() : "CUSTOMER";
        try {
            User created = userDAO.createUserByAdmin(
                    newNameField.getText().trim(),
                    newEmailField.getText().trim(),
                    new String(newPassField.getPassword()),
                    newPhoneField.getText().trim(),
                    roleCode
            );
            clearCreateForm();
            loadUsers();
            setStatus(createStatusLabel, created.getFullName() + " hesabı oluşturuldu.", false);
        } catch (IllegalArgumentException | SecurityException ex) {
            setStatus(createStatusLabel, ex.getMessage(), true);
        } catch (RuntimeException ex) {
            setStatus(createStatusLabel, "Hesap oluşturulamadı: " + ex.getMessage(), true);
        }
    }

    private void clearCreateForm() {
        newNameField.setText("");
        newEmailField.setText("");
        newPhoneField.setText("");
        newPassField.setText("");
        createStatusLabel.setText(" ");
    }

    private void setStatus(JLabel label, String text, boolean error) {
        label.setForeground(error ? LunenTheme.DANGER : LunenTheme.SUCCESS);
        label.setText(text != null && !text.isBlank() ? text : " ");
    }

    private JLabel createLabel(String text) {
        JLabel lbl = new JLabel(text);
        lbl.setFont(LunenTheme.FONT_SMALL_BOLD);
        lbl.setForeground(LunenTheme.TEXT_PRIMARY);
        lbl.setAlignmentX(Component.LEFT_ALIGNMENT);
        return lbl;
    }

    private JTextField createField(String placeholder) {
        JTextField tf = LunenComponents.createTextField(placeholder);
        tf.setPreferredSize(new Dimension(120, 36));
        tf.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
        tf.setAlignmentX(Component.LEFT_ALIGNMENT);
        return tf;
    }

    private static final class RoleBadgeRenderer extends AdminUiSupport.PillBadgeCellRenderer {
        @Override
        protected BadgeStyle resolveStyle(Object value) {
            String code = value != null ? value.toString().toUpperCase() : "CUSTOMER";
            return switch (code) {
                case "ADMIN" -> new BadgeStyle("Yönetici", new Color(0xF3, 0xF0, 0xFF), LunenTheme.ACCENT);
                case "EDITOR" -> new BadgeStyle("Editör", LunenTheme.INFO_SOFT, LunenTheme.INFO);
                case "PRODUCT_MANAGER" -> new BadgeStyle("Katalog Yön.", LunenTheme.SUCCESS_SOFT, LunenTheme.SUCCESS);
                case "ORDER_OPERATOR" -> new BadgeStyle("Sipariş Op.", LunenTheme.WARNING_SOFT, LunenTheme.WARNING);
                default -> new BadgeStyle("Müşteri", LunenTheme.BG_SUBTLE, LunenTheme.TEXT_SECONDARY);
            };
        }
    }
}