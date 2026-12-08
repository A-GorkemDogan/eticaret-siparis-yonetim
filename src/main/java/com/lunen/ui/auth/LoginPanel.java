package com.lunen.ui.auth;

import com.lunen.dao.UserDAO;
import com.lunen.model.User;
import com.lunen.security.SessionManager;
import com.lunen.ui.theme.LunenComponents;
import com.lunen.ui.theme.LunenFooter;
import com.lunen.ui.theme.LunenTheme;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.RenderingHints;
import java.util.function.Consumer;

/**
 * Tek pencere içinde çalışan Giriş Yap / Kayıt Ol paneli.
 */
public class LoginPanel extends JPanel {

    private final UserDAO userDAO;
    private final LunenFooter footer = new LunenFooter();

    private final JButton backBtn;
    private final JLabel infoBannerLabel;
    private final JLabel statusLabel;

    private final CardLayout modeCards = new CardLayout();
    private final JPanel modeHost = new JPanel(modeCards);
    private final JButton loginTabBtn;
    private final JButton registerTabBtn;

    // Giriş alanları
    private final JTextField loginEmailField = createStyledField();
    private final JPasswordField loginPassField = createStyledPasswordField();

    // Kayıt alanları
    private final JTextField regNameField = createStyledField();
    private final JTextField regEmailField = createStyledField();
    private final JPasswordField regPassField = createStyledPasswordField();
    private final JTextField regPhoneField = createStyledField();
    private final JTextField regAddressField = createStyledField();

    private boolean isLoginMode = true;
    private Runnable onBack;
    private Consumer<User> onAuthSuccess;

    public LoginPanel(UserDAO userDAO) {
        this.userDAO = userDAO;
        setLayout(new BorderLayout());
        setBackground(LunenTheme.BG_PAGE);

        LunenComponents.ResponsivePageContainer page = new LunenComponents.ResponsivePageContainer(1280);

        // Üst geri dön satırı
        JPanel topBar = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        topBar.setOpaque(false);
        backBtn = LunenComponents.createBackButton("Mağazaya Dön");
        backBtn.addActionListener(e -> {
            if (onBack != null) onBack.run();
        });
        topBar.add(backBtn);
        page.addSection(topBar, 14);

        // Ortalanmış Auth Kartı
        JPanel centerWrap = new JPanel(new FlowLayout(FlowLayout.CENTER, 0, 12));
        centerWrap.setOpaque(false);

        JPanel authCard = LunenComponents.createCardPanel(new BorderLayout(0, 16), 28);
        authCard.setPreferredSize(new Dimension(440, 520));

        // Başlık + Bilgi Bandı + Sekme Anahtarı
        JPanel cardHeader = new JPanel();
        cardHeader.setOpaque(false);
        cardHeader.setLayout(new BoxLayout(cardHeader, BoxLayout.Y_AXIS));

        JLabel title = new JLabel("LUNEN Hesabı");
        title.setFont(new Font("Segoe UI", Font.BOLD, 22));
        title.setForeground(LunenTheme.TEXT_PRIMARY);
        title.setAlignmentX(LEFT_ALIGNMENT);

        JLabel subtitle = new JLabel("Siparişlerinize, sepetinize ve favorilerinize erişin.");
        subtitle.setFont(LunenTheme.FONT_SMALL);
        subtitle.setForeground(LunenTheme.TEXT_SECONDARY);
        subtitle.setAlignmentX(LEFT_ALIGNMENT);

        infoBannerLabel = new JLabel();
        infoBannerLabel.setFont(LunenTheme.FONT_SMALL_BOLD);
        infoBannerLabel.setForeground(LunenTheme.ACCENT);
        infoBannerLabel.setBackground(new Color(0xF3, 0xF0, 0xFF));
        infoBannerLabel.setOpaque(true);
        infoBannerLabel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(0xDD, 0xD6, 0xFE)),
                BorderFactory.createEmptyBorder(8, 12, 8, 12)
        ));
        infoBannerLabel.setAlignmentX(LEFT_ALIGNMENT);
        infoBannerLabel.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));
        infoBannerLabel.setVisible(false);

        JPanel tabStrip = new JPanel(new GridLayout(1, 2, 8, 0));
        tabStrip.setOpaque(false);
        tabStrip.setAlignmentX(LEFT_ALIGNMENT);
        tabStrip.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));

        loginTabBtn = createTabButton("Giriş Yap", true);
        registerTabBtn = createTabButton("Kayıt Ol", false);
        loginTabBtn.addActionListener(e -> switchMode(true));
        registerTabBtn.addActionListener(e -> switchMode(false));
        tabStrip.add(loginTabBtn);
        tabStrip.add(registerTabBtn);

        cardHeader.add(title);
        cardHeader.add(Box.createVerticalStrut(4));
        cardHeader.add(subtitle);
        cardHeader.add(Box.createVerticalStrut(12));
        cardHeader.add(infoBannerLabel);
        cardHeader.add(Box.createVerticalStrut(12));
        cardHeader.add(tabStrip);

        // Form içerikleri
        modeHost.setOpaque(false);
        modeHost.add(buildLoginForm(), "LOGIN");
        modeHost.add(buildRegisterForm(), "REGISTER");

        statusLabel = new JLabel(" ", SwingConstants.CENTER);
        statusLabel.setFont(LunenTheme.FONT_SMALL_BOLD);
        statusLabel.setForeground(LunenTheme.DANGER);

        authCard.add(cardHeader, BorderLayout.NORTH);
        authCard.add(modeHost, BorderLayout.CENTER);
        authCard.add(statusLabel, BorderLayout.SOUTH);

        centerWrap.add(authCard);
        page.addSection(centerWrap, 24);
        page.setFooter(footer);

        add(LunenComponents.createCleanScrollPane(page), BorderLayout.CENTER);
    }

    private JPanel buildLoginForm() {
        JPanel form = new JPanel();
        form.setOpaque(false);
        form.setLayout(new BoxLayout(form, BoxLayout.Y_AXIS));

        form.add(createFieldGroup("E-posta", loginEmailField));
        form.add(Box.createVerticalStrut(12));
        form.add(createFieldGroup("Şifre", loginPassField));
        form.add(Box.createVerticalStrut(20));

        JButton submitBtn = createAccentSubmitButton("Giriş Yap");
        submitBtn.addActionListener(e -> handleLogin());
        loginPassField.addActionListener(e -> handleLogin());
        form.add(submitBtn);

        form.add(Box.createVerticalStrut(18));
        JLabel demoHint = new JLabel(
                "<html><body style='color:#71717A;font-size:10px;'>"
                        + "Test hesapları: musteri@lunen.com · admin@lunen.com · editor@lunen.com · "
                        + "katalog@lunen.com · operasyon@lunen.com"
                        + "</body></html>"
        );
        demoHint.setAlignmentX(LEFT_ALIGNMENT);
        form.add(demoHint);
        form.add(Box.createVerticalGlue());
        return form;
    }

    private JPanel buildRegisterForm() {
        JPanel form = new JPanel();
        form.setOpaque(false);
        form.setLayout(new BoxLayout(form, BoxLayout.Y_AXIS));

        form.add(createFieldGroup("Ad Soyad", regNameField));
        form.add(Box.createVerticalStrut(8));
        form.add(createFieldGroup("E-posta", regEmailField));
        form.add(Box.createVerticalStrut(8));
        form.add(createFieldGroup("Şifre (en az 6 karakter)", regPassField));
        form.add(Box.createVerticalStrut(8));
        form.add(createFieldGroup("Telefon (opsiyonel)", regPhoneField));
        form.add(Box.createVerticalStrut(8));
        form.add(createFieldGroup("Adres (opsiyonel)", regAddressField));
        form.add(Box.createVerticalStrut(14));

        JButton submitBtn = createAccentSubmitButton("Hesap Oluştur");
        submitBtn.addActionListener(e -> handleRegister());
        form.add(submitBtn);
        form.add(Box.createVerticalGlue());
        return form;
    }

    private void handleLogin() {
        String email = loginEmailField.getText().trim();
        String password = new String(loginPassField.getPassword());

        if (email.isEmpty() || password.isEmpty()) {
            showStatus("Lütfen e-posta ve şifrenizi girin.", true);
            return;
        }

        // Not: UserDAO metodun farklı isimdeyse (örn. authenticate) bu tek satırı ona göre uyarla
        User user = userDAO.authenticate(email, password);
        if (user == null) {
            showStatus("E-posta veya şifre hatalı.", true);
            return;
        }

        SessionManager.getInstance().login(user);
        loginPassField.setText("");
        showStatus(" ", false);
        if (onAuthSuccess != null) {
            onAuthSuccess.accept(user);
        }
    }

    private void handleRegister() {
        String fullName = regNameField.getText().trim();
        String email = regEmailField.getText().trim();
        String password = new String(regPassField.getPassword());
        String phone = regPhoneField.getText().trim();
        String address = regAddressField.getText().trim();

        if (fullName.isEmpty() || email.isEmpty() || password.length() < 6) {
            showStatus("Ad soyad, geçerli e-posta ve en az 6 karakterli şifre zorunludur.", true);
            return;
        }

        try {
            // Not: UserDAO.register dönüş tipi projende farklıysa (boolean / User) bu satırı LoginFrame'dekiyle eşleştir
            User created = userDAO.registerCustomer(fullName, email, password, phone, address);
            if (created == null) {
                showStatus("Bu e-posta adresi zaten kayıtlı olabilir.", true);
                return;
            }
            SessionManager.getInstance().login(created);
            regPassField.setText("");
            showStatus(" ", false);
            if (onAuthSuccess != null) {
                onAuthSuccess.accept(created);
            }
        } catch (Exception ex) {
            showStatus(ex.getMessage() != null ? ex.getMessage() : "Kayıt sırasında hata oluştu.", true);
        }
    }

    /** Paneli açarken isteğe bağlı yönlendirme mesajı (örn. "Sepete eklemek için giriş yapın") gösterir. */
    public void prepareForOpen(String infoMessage, String backButtonText) {
        if (infoMessage != null && !infoMessage.isBlank()) {
            infoBannerLabel.setText(infoMessage);
            infoBannerLabel.setVisible(true);
        } else {
            infoBannerLabel.setVisible(false);
        }
        backBtn.setText(backButtonText != null && !backButtonText.isBlank() ? backButtonText : "Mağazaya Dön");
        statusLabel.setText(" ");
        loginPassField.setText("");
        regPassField.setText("");
        switchMode(true);
    }

    private void switchMode(boolean loginMode) {
        this.isLoginMode = loginMode;
        modeCards.show(modeHost, loginMode ? "LOGIN" : "REGISTER");
        statusLabel.setText(" ");
        loginTabBtn.repaint();
        registerTabBtn.repaint();
    }

    private void showStatus(String msg, boolean error) {
        statusLabel.setForeground(error ? LunenTheme.DANGER : LunenTheme.SUCCESS);
        statusLabel.setText(msg);
    }

    private JPanel createFieldGroup(String labelText, JComponent field) {
        JPanel group = new JPanel();
        group.setOpaque(false);
        group.setLayout(new BoxLayout(group, BoxLayout.Y_AXIS));
        group.setAlignmentX(LEFT_ALIGNMENT);

        JLabel lbl = new JLabel(labelText);
        lbl.setFont(LunenTheme.FONT_SMALL_BOLD);
        lbl.setForeground(LunenTheme.TEXT_PRIMARY);
        lbl.setAlignmentX(LEFT_ALIGNMENT);

        field.setAlignmentX(LEFT_ALIGNMENT);
        field.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
        field.setPreferredSize(new Dimension(380, 36));

        group.add(lbl);
        group.add(Box.createVerticalStrut(4));
        group.add(field);
        return group;
    }

    private static JTextField createStyledField() {
        JTextField tf = new JTextField();
        tf.setFont(LunenTheme.FONT_BODY);
        tf.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(LunenTheme.BORDER_STRONG),
                BorderFactory.createEmptyBorder(6, 10, 6, 10)
        ));
        return tf;
    }

    private static JPasswordField createStyledPasswordField() {
        JPasswordField pf = new JPasswordField();
        pf.setFont(LunenTheme.FONT_BODY);
        pf.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(LunenTheme.BORDER_STRONG),
                BorderFactory.createEmptyBorder(6, 10, 6, 10)
        ));
        return pf;
    }

    private JButton createTabButton(String text, boolean forLogin) {
        JButton btn = new JButton(text) {
            @Override
            protected void paintComponent(Graphics g) {
                boolean active = (forLogin == isLoginMode);
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(active ? LunenTheme.PRIMARY : LunenTheme.BG_PAGE);
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 10, 10);
                if (!active) {
                    g2.setColor(LunenTheme.BORDER);
                    g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 10, 10);
                }
                g2.dispose();
                setForeground(active ? Color.WHITE : LunenTheme.TEXT_PRIMARY);
                super.paintComponent(g);
            }
        };
        btn.setFont(LunenTheme.FONT_SMALL_BOLD);
        btn.setOpaque(false);
        btn.setContentAreaFilled(false);
        btn.setBorderPainted(false);
        btn.setFocusPainted(false);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return btn;
    }

    private JButton createAccentSubmitButton(String text) {
        JButton btn = new JButton(text) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(getModel().isRollover() ? LunenTheme.ACCENT.darker() : LunenTheme.ACCENT);
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 10, 10);
                g2.dispose();
                super.paintComponent(g);
            }
        };
        btn.setFont(LunenTheme.FONT_BODY_BOLD);
        btn.setForeground(Color.WHITE);
        btn.setOpaque(false);
        btn.setContentAreaFilled(false);
        btn.setBorderPainted(false);
        btn.setFocusPainted(false);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        btn.setAlignmentX(LEFT_ALIGNMENT);
        btn.setMaximumSize(new Dimension(Integer.MAX_VALUE, 42));
        btn.setPreferredSize(new Dimension(380, 42));
        return btn;
    }

    public LunenFooter getFooter() { return footer; }
    public void setOnBack(Runnable onBack) { this.onBack = onBack; }
    public void setOnAuthSuccess(Consumer<User> onAuthSuccess) { this.onAuthSuccess = onAuthSuccess; }
}