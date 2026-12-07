package com.lunen.ui.customer;

import com.lunen.dao.AddressDAO;
import com.lunen.model.User;
import com.lunen.model.UserAddress;
import com.lunen.security.SessionManager;
import com.lunen.ui.theme.LunenComponents;
import com.lunen.ui.theme.LunenFooter;
import com.lunen.ui.theme.LunenTheme;

import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.util.Arrays;
import java.util.function.Consumer;

/**
 * Tek pencere içinde açılan responsive İletişim ve Adres Bilgisi Kaydetme / Düzenleme sayfası.
 */
public class AddressFormPanel extends JPanel {

    private final AddressDAO addressDAO;

    private final JButton backBtn;
    private final JLabel pageTitleLabel;
    private final JTextField titleField;
    private final JTextField firstNameField;
    private final JTextField lastNameField;
    private final JTextField emailField;
    private final JTextField phoneField;
    private final JTextField cityField;
    private final JTextField districtField;
    private final JTextField neighborhoodField;
    private final JTextField fullAddressField;
    private final JCheckBox defaultCheckBox;
    private final JLabel errorLabel;
    private final JButton saveBtn;
    private final LunenFooter footer;

    private UserAddress editingAddress;
    private Runnable onCancel;
    private Consumer<UserAddress> onSaved;

    public AddressFormPanel(AddressDAO addressDAO) {
        super(new BorderLayout());
        this.addressDAO = addressDAO;
        setBackground(LunenTheme.BG_PAGE);

        // Formu geniş ekranda ferah bir genişlikte (780px) ortala, footer tam genişlikte kalsın
        LunenComponents.ResponsivePageContainer page = new LunenComponents.ResponsivePageContainer(780);

        // 1. Üst Geri Tuşu + Sayfa Başlığı
        JPanel topHeader = new JPanel(new BorderLayout(0, 6));
        topHeader.setOpaque(false);

        backBtn = LunenComponents.createBackButton("Geri");
        backBtn.addActionListener(e -> {
            if (onCancel != null) onCancel.run();
        });
        JPanel backWrap = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        backWrap.setOpaque(false);
        backWrap.add(backBtn);

        pageTitleLabel = new JLabel("İletişim ve Adres Bilgisi Kaydet");
        pageTitleLabel.setFont(LunenTheme.FONT_H1);
        pageTitleLabel.setForeground(LunenTheme.TEXT_PRIMARY);

        JLabel subLbl = new JLabel("Kaydettiğiniz adresler sepet ve ödeme adımlarında tek tıkla seçilebilir.");
        subLbl.setFont(LunenTheme.FONT_BODY);
        subLbl.setForeground(LunenTheme.TEXT_SECONDARY);

        JPanel titleStack = new JPanel(new BorderLayout(0, 4));
        titleStack.setOpaque(false);
        titleStack.add(pageTitleLabel, BorderLayout.NORTH);
        titleStack.add(subLbl, BorderLayout.SOUTH);

        topHeader.add(backWrap, BorderLayout.NORTH);
        topHeader.add(titleStack, BorderLayout.SOUTH);
        page.addSection(topHeader, 18);

        // 2. Form Kartı
        JPanel card = LunenComponents.createCardPanel(new GridBagLayout(), 28);
        int row = 0;

        titleField = createField("Ör. Ev Adresim, Yurt, İş");
        firstNameField = createField("Ad");
        lastNameField = createField("Soyad");
        emailField = createField("E-posta adresi");
        phoneField = createField("05XX XXX XX XX");
        cityField = createField("İl");
        districtField = createField("İlçe");
        neighborhoodField = createField("Mahalle");
        fullAddressField = createField("Cadde, sokak, bina ve daire numarası");

        addRow(card, createLabel("Adres Başlığı *"), row++, 0, 5);
        addRow(card, titleField, row++, 0, 14);

        // Ad ve Soyad yan yana
        JPanel nameRow = new JPanel(new GridLayout(1, 2, 14, 0));
        nameRow.setOpaque(false);
        nameRow.add(wrapWithLabel("Ad *", firstNameField));
        nameRow.add(wrapWithLabel("Soyad *", lastNameField));
        addRow(card, nameRow, row++, 0, 18);

        // İletişim bölümü
        addRow(card, createSectionTitle("İletişim"), row++, 2, 10);
        addRow(card, createLabel("E-posta *"), row++, 0, 5);
        addRow(card, emailField, row++, 0, 12);
        addRow(card, createLabel("Telefon *"), row++, 0, 5);
        addRow(card, phoneField, row++, 0, 20);

        // Teslimat Adresi bölümü
        addRow(card, createSectionTitle("Teslimat Adresi"), row++, 2, 10);
        addRow(card, createLabel("İl *"), row++, 0, 5);
        addRow(card, cityField, row++, 0, 12);
        addRow(card, createLabel("İlçe *"), row++, 0, 5);
        addRow(card, districtField, row++, 0, 12);
        addRow(card, createLabel("Mahalle *"), row++, 0, 5);
        addRow(card, neighborhoodField, row++, 0, 12);
        addRow(card, createLabel("Açık Adres *"), row++, 0, 5);
        addRow(card, fullAddressField, row++, 0, 14);

        defaultCheckBox = new JCheckBox("Bu adresi varsayılan teslimat adresim yap");
        defaultCheckBox.setFont(LunenTheme.FONT_SMALL_BOLD);
        defaultCheckBox.setForeground(LunenTheme.TEXT_PRIMARY);
        defaultCheckBox.setOpaque(false);
        addRow(card, defaultCheckBox, row++, 2, 10);

        errorLabel = new JLabel(" ");
        errorLabel.setFont(LunenTheme.FONT_SMALL_BOLD);
        errorLabel.setForeground(LunenTheme.DANGER);
        errorLabel.setPreferredSize(new Dimension(10, 22));
        errorLabel.setMinimumSize(new Dimension(10, 22));
        addRow(card, errorLabel, row++, 0, 12);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        actions.setOpaque(false);

        JButton cancelBtn = LunenComponents.createSecondaryButton("Vazgeç");
        cancelBtn.addActionListener(e -> {
            if (onCancel != null) onCancel.run();
        });

        saveBtn = LunenComponents.createPrimaryButton("Adresi Kaydet");
        saveBtn.addActionListener(e -> handleSave());

        actions.add(cancelBtn);
        actions.add(saveBtn);
        addRow(card, actions, row++, 4, 0);

        page.addSection(card, 28);

        footer = new LunenFooter();
        page.setFooter(footer);

        add(LunenComponents.createCleanScrollPane(page), BorderLayout.CENTER);
    }

    /** Yeni adres ekleme modunda formu temizleyip kullanıcı bilgilerini ön doldurur. */
    public void loadForCreate(String backLabel) {
        this.editingAddress = null;
        backBtn.setText(backLabel != null ? backLabel : "Geri");
        pageTitleLabel.setText("İletişim ve Adres Bilgisi Kaydet");
        saveBtn.setText("Adresi Kaydet");
        errorLabel.setText(" ");

        titleField.setText("");
        firstNameField.setText("");
        lastNameField.setText("");
        emailField.setText("");
        phoneField.setText("");
        cityField.setText("");
        districtField.setText("");
        neighborhoodField.setText("");
        fullAddressField.setText("");
        defaultCheckBox.setSelected(false);

        User current = SessionManager.getInstance().getCurrentUser();
        if (current != null) {
            if (current.getFullName() != null && !current.getFullName().isBlank()) {
                String[] parts = current.getFullName().trim().split("\\s+");
                if (parts.length == 1) {
                    firstNameField.setText(parts[0]);
                } else {
                    lastNameField.setText(parts[parts.length - 1]);
                    firstNameField.setText(String.join(" ", Arrays.copyOf(parts, parts.length - 1)));
                }
            }
            if (current.getEmail() != null) emailField.setText(current.getEmail());
            if (current.getPhone() != null) phoneField.setText(current.getPhone());
        }
        titleField.requestFocusInWindow();
    }

    /** Mevcut adresi düzenleme modunda formu doldurur. */
    public void loadForEdit(UserAddress existing, String backLabel) {
        this.editingAddress = existing;
        backBtn.setText(backLabel != null ? backLabel : "Geri");
        pageTitleLabel.setText("Adres Bilgisini Güncelle");
        saveBtn.setText("Değişiklikleri Kaydet");
        errorLabel.setText(" ");

        if (existing == null) {
            loadForCreate(backLabel);
            return;
        }
        titleField.setText(existing.getTitle());
        firstNameField.setText(existing.getFirstName());
        lastNameField.setText(existing.getLastName());
        emailField.setText(existing.getEmail());
        phoneField.setText(existing.getPhone());
        cityField.setText(existing.getCity());
        districtField.setText(existing.getDistrict());
        neighborhoodField.setText(existing.getNeighborhood());
        fullAddressField.setText(existing.getFullAddress());
        defaultCheckBox.setSelected(existing.isDefaultAddress());
        titleField.requestFocusInWindow();
    }

    private void handleSave() {
        errorLabel.setText(" ");
        User current = SessionManager.getInstance().getCurrentUser();
        if (current == null) {
            errorLabel.setText("Oturum bulunamadı.");
            return;
        }

        UserAddress target = (editingAddress != null) ? editingAddress : new UserAddress();
        target.setUserId(current.getId());
        target.setTitle(titleField.getText().trim());
        target.setFirstName(firstNameField.getText().trim());
        target.setLastName(lastNameField.getText().trim());
        target.setEmail(emailField.getText().trim());
        target.setPhone(phoneField.getText().trim());
        target.setCity(cityField.getText().trim());
        target.setDistrict(districtField.getText().trim());
        target.setNeighborhood(neighborhoodField.getText().trim());
        target.setFullAddress(fullAddressField.getText().trim());
        target.setDefaultAddress(defaultCheckBox.isSelected());

        try {
            if (editingAddress == null) {
                addressDAO.addAddress(target);
            } else {
                addressDAO.updateAddress(target);
            }
            if (onSaved != null) {
                onSaved.accept(target);
            }
        } catch (IllegalArgumentException ex) {
            errorLabel.setText(ex.getMessage());
        } catch (Exception ex) {
            errorLabel.setText("Adres kaydedilirken bir hata oluştu.");
        }
    }

    private JPanel wrapWithLabel(String text, JTextField field) {
        JPanel p = new JPanel(new BorderLayout(0, 5));
        p.setOpaque(false);
        p.add(createLabel(text), BorderLayout.NORTH);
        p.add(field, BorderLayout.CENTER);
        return p;
    }

    private JTextField createField(String placeholder) {
        JTextField f = LunenComponents.createTextField(placeholder);
        f.setPreferredSize(new Dimension(100, 38));
        f.setMinimumSize(new Dimension(80, 38));
        return f;
    }

    private JLabel createLabel(String text) {
        JLabel lbl = new JLabel(text);
        lbl.setFont(LunenTheme.FONT_SMALL_BOLD);
        lbl.setForeground(LunenTheme.TEXT_PRIMARY);
        return lbl;
    }

    private JLabel createSectionTitle(String text) {
        JLabel lbl = new JLabel(text);
        lbl.setFont(LunenTheme.FONT_H3);
        lbl.setForeground(LunenTheme.PRIMARY);
        return lbl;
    }

    private void addRow(JPanel panel, JComponent comp, int row, int topGap, int bottomGap) {
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridx = 0;
        gbc.gridy = row;
        gbc.weightx = 1.0;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.anchor = GridBagConstraints.NORTHWEST;
        gbc.insets = new Insets(topGap, 0, bottomGap, 0);
        panel.add(comp, gbc);
    }

    public LunenFooter getFooter() { return footer; }
    public void setOnCancel(Runnable onCancel) { this.onCancel = onCancel; }
    public void setOnSaved(Consumer<UserAddress> onSaved) { this.onSaved = onSaved; }
}