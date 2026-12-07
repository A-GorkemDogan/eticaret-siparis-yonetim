package com.lunen.ui.auth;

import com.lunen.dao.UserDAO;
import com.lunen.model.Customer;
import com.lunen.model.User;
import com.lunen.security.SessionManager;
import com.lunen.ui.theme.LunenComponents;
import com.lunen.ui.theme.LunenIcons;
import com.lunen.ui.theme.LunenTheme;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JSeparator;
import javax.swing.JTextField;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.util.function.Consumer;

public class LoginFrame extends JFrame {

    private static final String CARD_LOGIN = "LOGIN";
    private static final String CARD_REGISTER = "REGISTER";

    private final UserDAO userDAO = new UserDAO();
    private final Consumer<User> onLoginSuccess;

    private final JPanel brandSidePanel;
    private final CardLayout rightCards;
    private final JPanel rightCardHost;

    // Giriş bileşenleri
    private JLabel loginMobileBrand;
    private JTextField loginEmailField;
    private JPasswordField loginPasswordField;
    private JLabel loginStatusLabel;
    private JButton loginSubmitBtn;

    // Kayıt bileşenleri
    private JLabel registerMobileBrand;
    private JTextField regFullNameField;
    private JTextField regEmailField;
    private JTextField regPhoneField;
    private JPasswordField regPasswordField;
    private JPasswordField regConfirmField;
    private JLabel regErrorLabel;
    private JButton regSubmitBtn;

    public LoginFrame(Consumer<User> onLoginSuccess) {
        this.onLoginSuccess = onLoginSuccess;

        setTitle("LUNEN — Giriş Yap");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setMinimumSize(new Dimension(460, 580));
        setSize(980, 650);
        setLocationRelativeTo(null);
        getContentPane().setBackground(LunenTheme.BG_PAGE);
        setLayout(new GridBagLayout());

        JPanel shellCard = new LunenComponents.RoundedPanel(
                new GridBagLayout(), LunenTheme.RADIUS_LG, LunenTheme.BG_CARD, LunenTheme.BORDER
        );
        shellCard.setPreferredSize(new Dimension(880, 550));

        // 1. Sol Koyu Marka Vitrin Paneli (dar pencerede otomatik gizlenir)
        brandSidePanel = buildBrandShowcase();

        // 2. Sağ Kart Alanı: Aynı pencere içinde LOGIN <-> REGISTER geçişi
        rightCards = new CardLayout();
        rightCardHost = new JPanel(rightCards);
        rightCardHost.setOpaque(false);
        rightCardHost.add(buildLoginView(), CARD_LOGIN);
        rightCardHost.add(buildRegisterView(), CARD_REGISTER);

        GridBagConstraints leftGbc = new GridBagConstraints();
        leftGbc.gridx = 0;
        leftGbc.gridy = 0;
        leftGbc.weightx = 0.44;
        leftGbc.weighty = 1.0;
        leftGbc.fill = GridBagConstraints.BOTH;
        shellCard.add(brandSidePanel, leftGbc);

        GridBagConstraints rightGbc = new GridBagConstraints();
        rightGbc.gridx = 1;
        rightGbc.gridy = 0;
        rightGbc.weightx = 0.56;
        rightGbc.weighty = 1.0;
        rightGbc.fill = GridBagConstraints.BOTH;
        shellCard.add(rightCardHost, rightGbc);

        GridBagConstraints rootGbc = new GridBagConstraints();
        rootGbc.gridx = 0;
        rootGbc.gridy = 0;
        rootGbc.insets = new Insets(24, 24, 24, 24);
        add(shellCard, rootGbc);

        showLoginCard(null, null);

        getContentPane().addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                int availW = Math.max(360, getContentPane().getWidth() - 48);
                int availH = Math.max(460, getContentPane().getHeight() - 48);

                boolean compact = availW < 760;
                brandSidePanel.setVisible(!compact);
                loginMobileBrand.setVisible(compact);
                registerMobileBrand.setVisible(compact);

                int targetW = compact ? Math.min(460, availW) : Math.min(900, availW);
                int targetH = Math.min(560, availH);

                Dimension locked = new Dimension(targetW, targetH);
                shellCard.setPreferredSize(locked);
                shellCard.setMinimumSize(locked);
                shellCard.setMaximumSize(locked);

                getContentPane().revalidate();
                getContentPane().repaint();
            }
        });
    }

    private JPanel buildLoginView() {
        JPanel panel = new JPanel(new GridBagLayout());
        panel.setOpaque(false);
        panel.setBorder(BorderFactory.createEmptyBorder(30, 38, 30, 38));

        int row = 0;

        loginMobileBrand = createCompactLogoLabel();
        addFormRow(panel, loginMobileBrand, row++, 0, 12);

        JLabel title = new JLabel("Tekrar Hoş Geldin");
        title.setFont(LunenTheme.FONT_H1);
        title.setForeground(LunenTheme.TEXT_PRIMARY);
        addFormRow(panel, title, row++, 0, 4);

        JLabel subtitle = new JLabel("LUNEN hesabına giriş yap ve alışverişe devam et.");
        subtitle.setFont(LunenTheme.FONT_BODY);
        subtitle.setForeground(LunenTheme.TEXT_SECONDARY);
        addFormRow(panel, subtitle, row++, 0, 22);

        addFormRow(panel, createFieldLabel("E-posta Adresi"), row++, 0, 6);
        loginEmailField = createCompactTextField("ornek@lunen.com");
        addFormRow(panel, loginEmailField, row++, 0, 14);

        addFormRow(panel, createFieldLabel("Şifre"), row++, 0, 6);
        loginPasswordField = createCompactPasswordField("••••••••");
        addFormRow(panel, loginPasswordField, row++, 0, 8);

        loginStatusLabel = new JLabel(" ");
        loginStatusLabel.setFont(LunenTheme.FONT_SMALL_BOLD);
        loginStatusLabel.setForeground(LunenTheme.DANGER);
        addFormRow(panel, loginStatusLabel, row++, 0, 10);

        loginSubmitBtn = LunenComponents.createPrimaryButton("Giriş Yap");
        loginSubmitBtn.setPreferredSize(new Dimension(120, 42));
        loginSubmitBtn.addActionListener(e -> handleLogin());
        addFormRow(panel, loginSubmitBtn, row++, 0, 18);

        JSeparator sep = new JSeparator();
        sep.setForeground(LunenTheme.BORDER);
        addFormRow(panel, sep, row++, 0, 16);

        JButton goToRegisterBtn = LunenComponents.createSecondaryButton("Hesabın yok mu? Yeni Hesap Oluştur");
        goToRegisterBtn.setPreferredSize(new Dimension(120, 40));
        goToRegisterBtn.addActionListener(e -> showRegisterCard());
        addFormRow(panel, goToRegisterBtn, row++, 0, 0);

        return panel;
    }

    private JPanel buildRegisterView() {
        JPanel panel = new JPanel(new GridBagLayout());
        panel.setOpaque(false);
        panel.setBorder(BorderFactory.createEmptyBorder(24, 38, 24, 38));

        int row = 0;

        JPanel topRow = new JPanel(new BorderLayout());
        topRow.setOpaque(false);
        JButton backBtn = LunenComponents.createBackButton("Giriş ekranına dön");
        backBtn.addActionListener(e -> showLoginCard(null, null));
        registerMobileBrand = createCompactLogoLabel();
        topRow.add(backBtn, BorderLayout.WEST);
        topRow.add(registerMobileBrand, BorderLayout.EAST);
        addFormRow(panel, topRow, row++, 0, 8);

        JLabel title = new JLabel("Yeni Hesap Oluştur");
        title.setFont(LunenTheme.FONT_H2);
        title.setForeground(LunenTheme.TEXT_PRIMARY);
        addFormRow(panel, title, row++, 0, 2);

        JLabel subtitle = new JLabel("Favorilerini kaydet, siparişlerini takip et ve kendi PC'ni topla.");
        subtitle.setFont(LunenTheme.FONT_SMALL);
        subtitle.setForeground(LunenTheme.TEXT_SECONDARY);
        addFormRow(panel, subtitle, row++, 0, 14);

        addFormRow(panel, createFieldLabel("Ad Soyad *"), row++, 0, 5);
        regFullNameField = createCompactTextField("Adınız ve soyadınız");
        addFormRow(panel, regFullNameField, row++, 0, 10);

        addFormRow(panel, createFieldLabel("E-posta *"), row++, 0, 5);
        regEmailField = createCompactTextField("ornek@eposta.com");
        addFormRow(panel, regEmailField, row++, 0, 10);

        addFormRow(panel, createFieldLabel("Telefon"), row++, 0, 5);
        regPhoneField = createCompactTextField("05XX XXX XX XX");
        addFormRow(panel, regPhoneField, row++, 0, 10);

        // Yan yana 2 sütunlu şifre alanı (GridLayout ile taşma yapmaz)
        JPanel passRow = new JPanel(new GridLayout(1, 2, 12, 0));
        passRow.setOpaque(false);

        JPanel p1Col = new JPanel(new BorderLayout(0, 5));
        p1Col.setOpaque(false);
        p1Col.add(createFieldLabel("Şifre *"), BorderLayout.NORTH);
        regPasswordField = createCompactPasswordField("En az 6 karakter");
        p1Col.add(regPasswordField, BorderLayout.CENTER);

        JPanel p2Col = new JPanel(new BorderLayout(0, 5));
        p2Col.setOpaque(false);
        p2Col.add(createFieldLabel("Şifre Tekrar *"), BorderLayout.NORTH);
        regConfirmField = createCompactPasswordField("Şifreyi tekrar girin");
        p2Col.add(regConfirmField, BorderLayout.CENTER);

        passRow.add(p1Col);
        passRow.add(p2Col);
        addFormRow(panel, passRow, row++, 0, 8);

        regErrorLabel = new JLabel(" ");
        regErrorLabel.setFont(LunenTheme.FONT_SMALL_BOLD);
        regErrorLabel.setForeground(LunenTheme.DANGER);
        addFormRow(panel, regErrorLabel, row++, 0, 10);

        regSubmitBtn = LunenComponents.createPrimaryButton("Kayıt Ol");
        regSubmitBtn.setPreferredSize(new Dimension(120, 42));
        regSubmitBtn.addActionListener(e -> handleRegister());
        addFormRow(panel, regSubmitBtn, row++, 0, 0);

        return panel;
    }

    private void showLoginCard(String prefillEmail, String successMessage) {
        setTitle("LUNEN — Giriş Yap");
        rightCards.show(rightCardHost, CARD_LOGIN);
        getRootPane().setDefaultButton(loginSubmitBtn);

        if (prefillEmail != null) {
            loginEmailField.setText(prefillEmail);
            loginPasswordField.setText("");
            loginPasswordField.requestFocusInWindow();
        }
        if (successMessage != null) {
            loginStatusLabel.setForeground(LunenTheme.SUCCESS);
            loginStatusLabel.setText(successMessage);
        } else {
            loginStatusLabel.setForeground(LunenTheme.DANGER);
            loginStatusLabel.setText(" ");
        }
    }

    private void showRegisterCard() {
        setTitle("LUNEN — Yeni Hesap Oluştur");
        regErrorLabel.setText(" ");
        regPasswordField.setText("");
        regConfirmField.setText("");
        rightCards.show(rightCardHost, CARD_REGISTER);
        getRootPane().setDefaultButton(regSubmitBtn);
        regFullNameField.requestFocusInWindow();
    }

    private JPanel buildBrandShowcase() {
        LunenComponents.RoundedPanel panel = new LunenComponents.RoundedPanel(
                new BorderLayout(0, 20), LunenTheme.RADIUS_LG, LunenTheme.PRIMARY, null
        );
        panel.setBorder(BorderFactory.createEmptyBorder(36, 34, 32, 34));

        JLabel brand = new JLabel("LUNEN", LunenIcons.logo(28, LunenTheme.ACCENT), JLabel.LEFT);
        brand.setFont(new Font("Segoe UI", Font.BOLD, 24));
        brand.setForeground(Color.WHITE);
        brand.setIconTextGap(10);

        JPanel middle = new JPanel();
        middle.setOpaque(false);
        middle.setLayout(new BoxLayout(middle, BoxLayout.Y_AXIS));

        JLabel headline = new JLabel("<html><body style='width:250px'>Oyuncu Ekipmanları ve Özel Sistem Toplama</body></html>");
        headline.setFont(new Font("Segoe UI", Font.BOLD, 20));
        headline.setForeground(Color.WHITE);
        headline.setAlignmentX(LEFT_ALIGNMENT);

        JLabel desc = new JLabel("<html><body style='width:250px'>Dinamik ürün varyantları, 6 bileşenli PC toplama motoru ve şeffaf sipariş takibi tek uygulamada.</body></html>");
        desc.setFont(LunenTheme.FONT_BODY);
        desc.setForeground(new Color(0xD4, 0xD4, 0xD8));
        desc.setBorder(BorderFactory.createEmptyBorder(12, 0, 22, 0));
        desc.setAlignmentX(LEFT_ALIGNMENT);

        middle.add(headline);
        middle.add(desc);
        middle.add(createFeatureBullet("1.500 TL ve üzeri siparişlerde ücretsiz kargo"));
        middle.add(Box.createVerticalStrut(8));
        middle.add(createFeatureBullet("6 temel parçayla anlık özel PC konfigürasyonu"));
        middle.add(Box.createVerticalStrut(8));
        middle.add(createFeatureBullet("Kayıtlı adres defteri ve doğrulanmış yorumlar"));

        JLabel footerNote = new JLabel("LUNEN Desktop Store · v1.0");
        footerNote.setFont(LunenTheme.FONT_SMALL);
        footerNote.setForeground(new Color(0xA1, 0xA1, 0xAA));

        panel.add(brand, BorderLayout.NORTH);
        panel.add(middle, BorderLayout.CENTER);
        panel.add(footerNote, BorderLayout.SOUTH);
        return panel;
    }

    private void handleLogin() {
        loginStatusLabel.setForeground(LunenTheme.DANGER);
        loginStatusLabel.setText(" ");

        String email = loginEmailField.getText().trim();
        String password = new String(loginPasswordField.getPassword());

        if (email.isEmpty() || password.isEmpty()) {
            loginStatusLabel.setText("Lütfen e-posta ve şifre alanlarını doldurun.");
            return;
        }

        try {
            User user = userDAO.authenticate(email, password);
            if (user == null) {
                loginStatusLabel.setText("E-posta veya şifre hatalı.");
                loginPasswordField.setText("");
                loginPasswordField.requestFocusInWindow();
                return;
            }

            SessionManager.getInstance().login(user);
            dispose();
            if (onLoginSuccess != null) {
                onLoginSuccess.accept(user);
            }
        } catch (Exception ex) {
            loginStatusLabel.setText("Giriş yapılırken beklenmeyen bir sorun oluştu.");
        }
    }

    private void handleRegister() {
        regErrorLabel.setText(" ");
        String fullName = regFullNameField.getText().trim();
        String email = regEmailField.getText().trim();
        String phone = regPhoneField.getText().trim();
        String pass = new String(regPasswordField.getPassword());
        String confirm = new String(regConfirmField.getPassword());

        if (!pass.equals(confirm)) {
            regErrorLabel.setText("Girilen şifreler birbiriyle eşleşmiyor.");
            return;
        }

        try {
            Customer created = userDAO.registerCustomer(fullName, email, pass, phone, "");
            regFullNameField.setText("");
            regEmailField.setText("");
            regPhoneField.setText("");
            regPasswordField.setText("");
            regConfirmField.setText("");
            showLoginCard(created.getEmail(), "Hesabınız oluşturuldu! Şimdi şifrenizle giriş yapabilirsiniz.");
        } catch (IllegalArgumentException ex) {
            regErrorLabel.setText(ex.getMessage());
        } catch (Exception ex) {
            regErrorLabel.setText("Kayıt işlemi tamamlanamadı. Lütfen tekrar deneyin.");
        }
    }

    private void addFormRow(JPanel panel, JComponent comp, int row, int topGap, int bottomGap) {
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridx = 0;
        gbc.gridy = row;
        gbc.weightx = 1.0;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.anchor = GridBagConstraints.NORTHWEST;
        gbc.insets = new Insets(topGap, 0, bottomGap, 0);
        panel.add(comp, gbc);
    }

    private JTextField createCompactTextField(String placeholder) {
        JTextField f = LunenComponents.createTextField(placeholder);
        f.setPreferredSize(new Dimension(100, 38));
        f.setMinimumSize(new Dimension(80, 38));
        return f;
    }

    private JPasswordField createCompactPasswordField(String placeholder) {
        JPasswordField f = LunenComponents.createPasswordField(placeholder);
        f.setPreferredSize(new Dimension(100, 38));
        f.setMinimumSize(new Dimension(80, 38));
        return f;
    }

    private JLabel createCompactLogoLabel() {
        JLabel lbl = new JLabel("LUNEN", LunenIcons.logo(20, LunenTheme.PRIMARY), JLabel.LEFT);
        lbl.setFont(LunenTheme.FONT_H3);
        lbl.setForeground(LunenTheme.PRIMARY);
        lbl.setIconTextGap(8);
        lbl.setVisible(false);
        return lbl;
    }

    private JLabel createFeatureBullet(String text) {
        JLabel lbl = new JLabel(text, LunenIcons.chevronRight(12, new Color(0xA5, 0xB4, 0xFC)), JLabel.LEFT);
        lbl.setIconTextGap(8);
        lbl.setFont(LunenTheme.FONT_SMALL);
        lbl.setForeground(new Color(0xE4, 0xE4, 0xE7));
        lbl.setAlignmentX(LEFT_ALIGNMENT);
        return lbl;
    }

    private JLabel createFieldLabel(String text) {
        JLabel lbl = new JLabel(text);
        lbl.setFont(LunenTheme.FONT_SMALL_BOLD);
        lbl.setForeground(LunenTheme.TEXT_PRIMARY);
        return lbl;
    }
}