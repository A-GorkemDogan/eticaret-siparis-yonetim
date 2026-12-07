package com.lunen.ui.auth;

import com.lunen.dao.UserDAO;
import com.lunen.model.Customer;
import com.lunen.ui.theme.LunenComponents;
import com.lunen.ui.theme.LunenIcons;
import com.lunen.ui.theme.LunenTheme;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;

public class RegisterDialog extends JDialog {

    private final UserDAO userDAO;
    private final JTextField fullNameField;
    private final JTextField emailField;
    private final JTextField phoneField;
    private final JPasswordField passwordField;
    private final JPasswordField confirmPasswordField;
    private final JLabel errorLabel;

    private String registeredEmail;

    public RegisterDialog(JFrame owner, UserDAO userDAO) {
        super(owner, "LUNEN — Yeni Hesap Oluştur", true);
        this.userDAO = userDAO;

        setMinimumSize(new Dimension(420, 520));
        setSize(470, 580);
        setLocationRelativeTo(owner);
        setLayout(new BorderLayout());
        getContentPane().setBackground(LunenTheme.BG_PAGE);

        JPanel wrapper = new JPanel(new BorderLayout());
        wrapper.setBackground(LunenTheme.BG_PAGE);
        wrapper.setBorder(BorderFactory.createEmptyBorder(20, 22, 20, 22));

        JPanel card = LunenComponents.createCardPanel(new BorderLayout(0, 16), 24);

        // Üst Başlık
        JPanel header = new JPanel();
        header.setOpaque(false);
        header.setLayout(new BoxLayout(header, BoxLayout.Y_AXIS));

        JLabel logoLbl = new JLabel("LUNEN", LunenIcons.logo(20, LunenTheme.PRIMARY), JLabel.LEFT);
        logoLbl.setFont(LunenTheme.FONT_H3);
        logoLbl.setForeground(LunenTheme.PRIMARY);
        logoLbl.setIconTextGap(8);
        logoLbl.setAlignmentX(LEFT_ALIGNMENT);

        JLabel titleLbl = new JLabel("Yeni Hesap Oluştur");
        titleLbl.setFont(LunenTheme.FONT_H2);
        titleLbl.setForeground(LunenTheme.TEXT_PRIMARY);
        titleLbl.setBorder(BorderFactory.createEmptyBorder(8, 0, 2, 0));
        titleLbl.setAlignmentX(LEFT_ALIGNMENT);

        JLabel subLbl = new JLabel("Favorilerini kaydet, siparişlerini takip et ve kendi PC'ni topla.");
        subLbl.setFont(LunenTheme.FONT_SMALL);
        subLbl.setForeground(LunenTheme.TEXT_SECONDARY);
        subLbl.setAlignmentX(LEFT_ALIGNMENT);

        header.add(logoLbl);
        header.add(titleLbl);
        header.add(subLbl);

        // Form Alanları
        JPanel form = new JPanel();
        form.setOpaque(false);
        form.setLayout(new BoxLayout(form, BoxLayout.Y_AXIS));

        fullNameField = LunenComponents.createTextField("Ör. Azem Görkem Aygören");
        emailField = LunenComponents.createTextField("ornek@eposta.com");
        phoneField = LunenComponents.createTextField("05XX XXX XX XX");
        passwordField = LunenComponents.createPasswordField("En az 6 karakter");
        confirmPasswordField = LunenComponents.createPasswordField("Şifrenizi tekrar girin");

        addField(form, "Ad Soyad *", fullNameField);
        addField(form, "E-posta *", emailField);
        addField(form, "Telefon", phoneField);

        JPanel passRow = new JPanel(new GridLayout(1, 2, 12, 0));
        passRow.setOpaque(false);
        passRow.setAlignmentX(LEFT_ALIGNMENT);
        passRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 66));

        JPanel p1Wrap = new JPanel();
        p1Wrap.setOpaque(false);
        p1Wrap.setLayout(new BoxLayout(p1Wrap, BoxLayout.Y_AXIS));
        addField(p1Wrap, "Şifre *", passwordField);

        JPanel p2Wrap = new JPanel();
        p2Wrap.setOpaque(false);
        p2Wrap.setLayout(new BoxLayout(p2Wrap, BoxLayout.Y_AXIS));
        addField(p2Wrap, "Şifre Tekrar *", confirmPasswordField);

        passRow.add(p1Wrap);
        passRow.add(p2Wrap);
        form.add(passRow);

        errorLabel = new JLabel(" ");
        errorLabel.setFont(LunenTheme.FONT_SMALL_BOLD);
        errorLabel.setForeground(LunenTheme.DANGER);
        errorLabel.setBorder(BorderFactory.createEmptyBorder(6, 0, 2, 0));
        errorLabel.setAlignmentX(LEFT_ALIGNMENT);
        form.add(errorLabel);

        // Alt Butonlar
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        buttons.setOpaque(false);

        JButton cancelBtn = LunenComponents.createSecondaryButton("Vazgeç");
        cancelBtn.addActionListener(e -> dispose());

        JButton submitBtn = LunenComponents.createPrimaryButton("Kayıt Ol");
        submitBtn.addActionListener(e -> handleRegister());
        getRootPane().setDefaultButton(submitBtn);

        buttons.add(cancelBtn);
        buttons.add(submitBtn);

        card.add(header, BorderLayout.NORTH);
        card.add(form, BorderLayout.CENTER);
        card.add(buttons, BorderLayout.SOUTH);

        wrapper.add(card, BorderLayout.CENTER);
        add(LunenComponents.createCleanScrollPane(wrapper), BorderLayout.CENTER);
    }

    private void addField(JPanel parent, String labelText, JTextField field) {
        JLabel lbl = new JLabel(labelText);
        lbl.setFont(LunenTheme.FONT_SMALL_BOLD);
        lbl.setForeground(LunenTheme.TEXT_PRIMARY);
        lbl.setAlignmentX(LEFT_ALIGNMENT);

        field.setAlignmentX(LEFT_ALIGNMENT);
        field.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));

        parent.add(lbl);
        parent.add(Box.createVerticalStrut(5));
        parent.add(field);
        parent.add(Box.createVerticalStrut(12));
    }

    private void handleRegister() {
        errorLabel.setText(" ");
        String fullName = fullNameField.getText().trim();
        String email = emailField.getText().trim();
        String phone = phoneField.getText().trim();
        String pass = new String(passwordField.getPassword());
        String confirm = new String(confirmPasswordField.getPassword());

        if (!pass.equals(confirm)) {
            errorLabel.setText("Girilen şifreler birbiriyle eşleşmiyor.");
            return;
        }

        try {
            Customer created = userDAO.registerCustomer(fullName, email, pass, phone, "");
            this.registeredEmail = created.getEmail();
            JOptionPane.showMessageDialog(
                    this,
                    "Hesabınız oluşturuldu! Şimdi giriş yapabilirsiniz.",
                    "LUNEN — Kayıt Başarılı",
                    JOptionPane.INFORMATION_MESSAGE
            );
            dispose();
        } catch (IllegalArgumentException ex) {
            errorLabel.setText(ex.getMessage());
        } catch (Exception ex) {
            errorLabel.setText("Kayıt işlemi tamamlanamadı. Lütfen tekrar deneyin.");
        }
    }

    public String getRegisteredEmail() {
        return registeredEmail;
    }
}