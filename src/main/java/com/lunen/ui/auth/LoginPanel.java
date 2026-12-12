package com.lunen.ui.auth;

import com.lunen.dao.UserDAO;
import com.lunen.model.Customer;
import com.lunen.model.User;
import com.lunen.security.SessionManager;
import com.lunen.ui.theme.LunenComponents;
import com.lunen.ui.theme.LunenFooter;
import com.lunen.ui.theme.LunenIcons;
import com.lunen.ui.theme.LunenTheme;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JScrollPane;
import javax.swing.JSeparator;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Tek pencere (SPA / CardLayout) içinde çalışan iki sütunlu Giriş Yap / Kayıt Ol paneli.
 * Sol sütunda koyu LUNEN marka vitrini (dar pencerede otomatik gizlenir),
 * sağ sütunda sekmesiz CardLayout ile geçiş yapan Giriş ve Kayıt formları yer alır.
 */
public class LoginPanel extends JPanel {

    private static final String CARD_LOGIN = "LOGIN";
    private static final String CARD_REGISTER = "REGISTER";
    private static final int COMPACT_BREAKPOINT = 760;

    private final UserDAO userDAO;
    private final LunenFooter footer = new LunenFooter();
    private final LunenComponents.ResponsivePageContainer page;
    private final JScrollPane scrollPane;
    private final JPanel topBar;

    private final JButton backBtn;
    private final JPanel infoBannerBox;
    private final JTextArea infoBannerText;

    private final AuthCardHost centerSection;
    private final LunenComponents.RoundedPanel shellCard;
    private final JPanel brandSidePanel;
    private final JPanel rightColumn;
    private final CardLayout rightCards;
    private final JPanel rightCardHost;

    private VerticalFormPanel loginFormPanel;
    private VerticalFormPanel registerFormPanel;

    // Giriş görünümü bileşenleri
    private JLabel loginMobileBrand;
    private JTextField loginEmailField;
    private JPasswordField loginPasswordField;
    private JTextArea loginStatusArea;
    private JButton loginSubmitBtn;

    // Kayıt görünümü bileşenleri
    private JLabel registerMobileBrand;
    private JTextField regFullNameField;
    private JTextField regEmailField;
    private JTextField regPhoneField;
    private JPasswordField regPasswordField;
    private JPasswordField regConfirmField;
    private JTextArea regErrorArea;
    private JButton regSubmitBtn;

    private Runnable onBack;
    private Consumer<User> onAuthSuccess;

    public LoginPanel(UserDAO userDAO) {
        this.userDAO = userDAO;
        setLayout(new BorderLayout());
        setBackground(LunenTheme.BG_PAGE);

        page = new LunenComponents.ResponsivePageContainer(1280);

        // 1. Üst "Mağazaya Dön" geri satırı
        topBar = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        topBar.setOpaque(false);
        backBtn = LunenComponents.createBackButton("Mağazaya Dön");
        backBtn.addActionListener(e -> {
            if (onBack != null) {
                onBack.run();
            }
        });
        topBar.add(backBtn);
        page.addSection(topBar, 14);

        // 2. Misafir yönlendirme bilgi bandı (yalnızca yönlendirme mesajı varken görünür)
        infoBannerText = createWrappingTextArea(LunenTheme.FONT_SMALL_BOLD, LunenTheme.ACCENT);

        LunenComponents.RoundedPanel bannerInner = new LunenComponents.RoundedPanel(
                new BorderLayout(), LunenTheme.RADIUS_SM,
                new Color(0xF3, 0xF0, 0xFF), new Color(0xDD, 0xD6, 0xFE)
        );
        bannerInner.setBorder(BorderFactory.createEmptyBorder(9, 12, 9, 12));
        bannerInner.add(infoBannerText, BorderLayout.CENTER);

        infoBannerBox = new JPanel(new BorderLayout());
        infoBannerBox.setOpaque(false);
        infoBannerBox.setBorder(BorderFactory.createEmptyBorder(22, 38, 0, 38));
        infoBannerBox.add(bannerInner, BorderLayout.CENTER);
        infoBannerBox.setVisible(false);

        // 3. Sol koyu marka vitrini + sağ dinamik CardLayout form alanı
        brandSidePanel = buildBrandShowcase();

        rightCards = new ActiveOnlyCardLayout();
        rightCardHost = new JPanel(rightCards);
        rightCardHost.setOpaque(false);
        loginFormPanel = buildLoginView();
        registerFormPanel = buildRegisterView();
        rightCardHost.add(loginFormPanel, CARD_LOGIN);
        rightCardHost.add(registerFormPanel, CARD_REGISTER);

        rightColumn = new JPanel(new BorderLayout(0, 0));
        rightColumn.setOpaque(false);
        rightColumn.add(infoBannerBox, BorderLayout.NORTH);
        rightColumn.add(rightCardHost, BorderLayout.CENTER);

        shellCard = new LunenComponents.RoundedPanel(
                null, LunenTheme.RADIUS_LG, LunenTheme.BG_CARD, LunenTheme.BORDER
        );
        shellCard.add(brandSidePanel);
        shellCard.add(rightColumn);

        centerSection = new AuthCardHost();
        centerSection.add(shellCard);
        page.addSection(centerSection, 28);

        // 4. Alt Footer
        page.setFooter(footer);

        scrollPane = LunenComponents.createCleanScrollPane(page);
        scrollPane.getViewport().addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                refreshLayout();
            }
        });
        add(scrollPane, BorderLayout.CENTER);
        showLoginCard(null, null);
    }

    private VerticalFormPanel buildLoginView() {
        VerticalFormPanel panel = new VerticalFormPanel(true);
        panel.setBorder(BorderFactory.createEmptyBorder(28, 38, 28, 38));

        loginMobileBrand = createCompactLogoLabel();
        panel.addRow(loginMobileBrand, 12);

        JLabel title = new JLabel("Tekrar Hoş Geldin");
        title.setFont(LunenTheme.FONT_H1);
        title.setForeground(LunenTheme.TEXT_PRIMARY);
        panel.addRow(title, 4);

        JTextArea subtitle = createWrappingTextArea(LunenTheme.FONT_BODY, LunenTheme.TEXT_SECONDARY);
        subtitle.setText("LUNEN hesabına giriş yap ve alışverişe devam et.");
        panel.addRow(subtitle, 20);

        panel.addRow(createFieldLabel("E-posta Adresi"), 6);
        loginEmailField = createCompactTextField("ornek@lunen.com");
        loginEmailField.addActionListener(e -> loginPasswordField.requestFocusInWindow());
        panel.addRow(loginEmailField, 14);

        panel.addRow(createFieldLabel("Şifre"), 6);
        loginPasswordField = createCompactPasswordField("••••••••");
        loginPasswordField.addActionListener(e -> handleLogin());
        panel.addRow(loginPasswordField, 10);

        loginStatusArea = createWrappingTextArea(LunenTheme.FONT_SMALL_BOLD, LunenTheme.DANGER);
        loginStatusArea.setVisible(false);
        panel.addRow(loginStatusArea, 10);

        loginSubmitBtn = LunenComponents.createPrimaryButton("Giriş Yap");
        loginSubmitBtn.setPreferredSize(new Dimension(120, 42));
        loginSubmitBtn.setMinimumSize(new Dimension(120, 42));
        loginSubmitBtn.addActionListener(e -> handleLogin());
        panel.addRow(loginSubmitBtn, 12);

        JTextArea demoHint = createWrappingTextArea(new Font("Segoe UI", Font.PLAIN, 11), LunenTheme.TEXT_MUTED);
        demoHint.setText("Test hesapları: musteri@lunen.com · admin@lunen.com · editor@lunen.com · katalog@lunen.com · operasyon@lunen.com");
        panel.addRow(demoHint, 16);

        JSeparator sep = new JSeparator();
        sep.setForeground(LunenTheme.BORDER);
        sep.setPreferredSize(new Dimension(100, 1));
        panel.addRow(sep, 16);

        JButton goToRegisterBtn = LunenComponents.createSecondaryButton("Hesabın yok mu? Yeni Hesap Oluştur");
        goToRegisterBtn.setPreferredSize(new Dimension(120, 40));
        goToRegisterBtn.setMinimumSize(new Dimension(120, 40));
        goToRegisterBtn.addActionListener(e -> showRegisterCard());
        panel.addRow(goToRegisterBtn, 0);

        return panel;
    }

    private VerticalFormPanel buildRegisterView() {
        VerticalFormPanel panel = new VerticalFormPanel(true);
        panel.setBorder(BorderFactory.createEmptyBorder(24, 38, 28, 38));

        JPanel topRow = new JPanel(new BorderLayout());
        topRow.setOpaque(false);
        JButton backToLoginBtn = LunenComponents.createBackButton("Giriş ekranına dön");
        backToLoginBtn.addActionListener(e -> showLoginCard(null, null));
        registerMobileBrand = createCompactLogoLabel();
        topRow.add(backToLoginBtn, BorderLayout.WEST);
        topRow.add(registerMobileBrand, BorderLayout.EAST);
        panel.addRow(topRow, 10);

        JLabel title = new JLabel("Yeni Hesap Oluştur");
        title.setFont(LunenTheme.FONT_H2);
        title.setForeground(LunenTheme.TEXT_PRIMARY);
        panel.addRow(title, 3);

        JTextArea subtitle = createWrappingTextArea(LunenTheme.FONT_SMALL, LunenTheme.TEXT_SECONDARY);
        subtitle.setText("Favorilerini kaydet, siparişlerini takip et ve kendi PC'ni topla.");
        panel.addRow(subtitle, 16);

        panel.addRow(createFieldLabel("Ad Soyad *"), 5);
        regFullNameField = createCompactTextField("Adınız ve soyadınız");
        panel.addRow(regFullNameField, 11);

        panel.addRow(createFieldLabel("E-posta *"), 5);
        regEmailField = createCompactTextField("ornek@eposta.com");
        panel.addRow(regEmailField, 11);

        panel.addRow(createFieldLabel("Telefon (opsiyonel)"), 5);
        regPhoneField = createCompactTextField("05XX XXX XX XX");
        panel.addRow(regPhoneField, 11);

        // Yan yana 2 sütunlu şifre alanı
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
        regConfirmField.addActionListener(e -> handleRegister());
        p2Col.add(regConfirmField, BorderLayout.CENTER);

        passRow.add(p1Col);
        passRow.add(p2Col);
        panel.addRow(passRow, 12);

        regErrorArea = createWrappingTextArea(LunenTheme.FONT_SMALL_BOLD, LunenTheme.DANGER);
        regErrorArea.setVisible(false);
        panel.addRow(regErrorArea, 10);

        regSubmitBtn = LunenComponents.createPrimaryButton("Hesap Oluştur");
        regSubmitBtn.setPreferredSize(new Dimension(120, 42));
        regSubmitBtn.setMinimumSize(new Dimension(120, 42));
        regSubmitBtn.addActionListener(e -> handleRegister());
        panel.addRow(regSubmitBtn, 0);

        return panel;
    }

    private JPanel buildBrandShowcase() {
        LunenComponents.RoundedPanel panel = new LunenComponents.RoundedPanel(
                new BorderLayout(0, 20), LunenTheme.RADIUS_LG, LunenTheme.PRIMARY, null
        );
        panel.setBorder(BorderFactory.createEmptyBorder(34, 30, 30, 30));

        JComponent brandHeader;
        Icon showcaseLogo = LunenIcons.brandLogo(32);
        if (showcaseLogo != null) {
            LunenComponents.RoundedPanel logoBadge = new LunenComponents.RoundedPanel(
                    new BorderLayout(), 14, new Color(0xF8, 0xFA, 0xFC), new Color(0xE2, 0xE8, 0xF0)
            );
            logoBadge.setBorder(BorderFactory.createEmptyBorder(8, 14, 8, 16));
            logoBadge.add(new JLabel(showcaseLogo, JLabel.LEFT), BorderLayout.CENTER);

            JPanel badgeRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
            badgeRow.setOpaque(false);
            badgeRow.add(logoBadge);
            brandHeader = badgeRow;
        } else {
            JLabel brand = new JLabel("LUNEN", LunenIcons.logo(28, LunenTheme.ACCENT), JLabel.LEFT);
            brand.setFont(new Font("Segoe UI", Font.BOLD, 24));
            brand.setForeground(Color.WHITE);
            brand.setIconTextGap(10);
            brandHeader = brand;
        }

        JPanel middle = new JPanel();
        middle.setOpaque(false);
        middle.setLayout(new BoxLayout(middle, BoxLayout.Y_AXIS));

        JLabel headline = new JLabel("<html><body style='width:240px'>Oyuncu Ekipmanları ve Özel Sistem Toplama</body></html>");
        headline.setFont(new Font("Segoe UI", Font.BOLD, 20));
        headline.setForeground(Color.WHITE);
        headline.setAlignmentX(LEFT_ALIGNMENT);

        JLabel desc = new JLabel("<html><body style='width:240px'>Dinamik ürün varyantları, 6 bileşenli PC toplama motoru ve şeffaf sipariş takibi tek uygulamada.</body></html>");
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

        panel.add(brandHeader, BorderLayout.NORTH);
        panel.add(middle, BorderLayout.CENTER);
        panel.add(footerNote, BorderLayout.SOUTH);
        return panel;
    }

    private void showLoginCard(String prefillEmail, String successMessage) {
        rightCards.show(rightCardHost, CARD_LOGIN);

        if (prefillEmail != null) {
            loginEmailField.setText(prefillEmail);
            loginPasswordField.setText("");
            SwingUtilities.invokeLater(() -> loginPasswordField.requestFocusInWindow());
        }
        if (successMessage != null && !successMessage.isBlank()) {
            setStatusMessage(loginStatusArea, successMessage, LunenTheme.SUCCESS);
        } else {
            setStatusMessage(loginStatusArea, null, LunenTheme.DANGER);
        }
        refreshLayout();
    }

    private void showRegisterCard() {
        setStatusMessage(regErrorArea, null, LunenTheme.DANGER);
        regPasswordField.setText("");
        regConfirmField.setText("");
        rightCards.show(rightCardHost, CARD_REGISTER);
        refreshLayout();
        SwingUtilities.invokeLater(() -> regFullNameField.requestFocusInWindow());
    }

    private void handleLogin() {
        setStatusMessage(loginStatusArea, null, LunenTheme.DANGER);

        String email = loginEmailField.getText().trim();
        String password = new String(loginPasswordField.getPassword());

        if (email.isEmpty() || password.isEmpty()) {
            setStatusMessage(loginStatusArea, "Lütfen e-posta ve şifre alanlarını doldurun.", LunenTheme.DANGER);
            refreshLayout();
            return;
        }

        try {
            User user = userDAO.authenticate(email, password);
            if (user == null) {
                setStatusMessage(loginStatusArea, "E-posta veya şifre hatalı.", LunenTheme.DANGER);
                loginPasswordField.setText("");
                loginPasswordField.requestFocusInWindow();
                refreshLayout();
                return;
            }

            SessionManager.getInstance().login(user);
            loginPasswordField.setText("");
            setStatusMessage(loginStatusArea, null, LunenTheme.DANGER);
            if (onAuthSuccess != null) {
                onAuthSuccess.accept(user);
            }
        } catch (Exception ex) {
            setStatusMessage(loginStatusArea, "Giriş yapılırken beklenmeyen bir sorun oluştu.", LunenTheme.DANGER);
            refreshLayout();
        }
    }

    private void handleRegister() {
        setStatusMessage(regErrorArea, null, LunenTheme.DANGER);

        String fullName = regFullNameField.getText().trim();
        String email = regEmailField.getText().trim();
        String phone = regPhoneField.getText().trim();
        String pass = new String(regPasswordField.getPassword());
        String confirm = new String(regConfirmField.getPassword());

        if (!pass.equals(confirm)) {
            setStatusMessage(regErrorArea, "Girilen şifreler birbiriyle eşleşmiyor.", LunenTheme.DANGER);
            refreshLayout();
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
            setStatusMessage(regErrorArea, ex.getMessage(), LunenTheme.DANGER);
            refreshLayout();
        } catch (Exception ex) {
            setStatusMessage(regErrorArea, "Kayıt işlemi tamamlanamadı. Lütfen tekrar deneyin.", LunenTheme.DANGER);
            refreshLayout();
        }
    }

    /**
     * Paneli açarken isteğe bağlı yönlendirme mesajı (örn. "Sepetinizi görüntülemek için giriş yapmanız gerekiyor.")
     * ve dinamik geri butonu metnini ayarlar.
     */
    public void prepareForOpen(String infoMessage, String backButtonText) {
        boolean hasBanner = infoMessage != null && !infoMessage.isBlank();
        if (hasBanner) {
            infoBannerText.setText(infoMessage.trim());
            infoBannerBox.setVisible(true);
        } else {
            infoBannerText.setText("");
            infoBannerBox.setVisible(false);
        }

        loginFormPanel.setBorder(BorderFactory.createEmptyBorder(hasBanner ? 14 : 28, 38, 28, 38));
        registerFormPanel.setBorder(BorderFactory.createEmptyBorder(hasBanner ? 14 : 24, 38, 28, 38));

        backBtn.setText(backButtonText != null && !backButtonText.isBlank() ? backButtonText : "Mağazaya Dön");
        loginPasswordField.setText("");
        regPasswordField.setText("");
        regConfirmField.setText("");
        showLoginCard(null, null);
    }

    private void refreshLayout() {
        loginFormPanel.revalidate();
        registerFormPanel.revalidate();
        rightCardHost.revalidate();
        rightColumn.revalidate();
        shellCard.revalidate();
        centerSection.revalidate();
        page.revalidate();
        revalidate();
        repaint();
    }

    private static void setStatusMessage(JTextArea area, String text, Color color) {
        area.setForeground(color);
        if (text == null || text.isBlank()) {
            area.setText("");
            area.setVisible(false);
        } else {
            area.setText(text.trim());
            area.setVisible(true);
        }
    }

    private static JTextArea createWrappingTextArea(Font font, Color fg) {
        JTextArea area = new JTextArea();
        area.setEditable(false);
        area.setFocusable(false);
        area.setOpaque(false);
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        area.setFont(font);
        area.setForeground(fg);
        area.setHighlighter(null);
        area.setBorder(BorderFactory.createEmptyBorder());
        return area;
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
        Icon compactLogo = LunenIcons.brandLogo(26);
        JLabel lbl;
        if (compactLogo != null) {
            lbl = new JLabel(compactLogo, JLabel.LEFT);
        } else {
            lbl = new JLabel("LUNEN", LunenIcons.logo(20, LunenTheme.PRIMARY), JLabel.LEFT);
            lbl.setFont(LunenTheme.FONT_H3);
            lbl.setForeground(LunenTheme.PRIMARY);
            lbl.setIconTextGap(8);
        }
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

    public LunenFooter getFooter() {
        return footer;
    }

    public void setOnBack(Runnable onBack) {
        this.onBack = onBack;
    }

    public void setOnAuthSuccess(Consumer<User> onAuthSuccess) {
        this.onAuthSuccess = onAuthSuccess;
    }

    /**
     * Dikey form satırlarını hedef genişliğe göre asla kırpmadan ve GridBagLayout minimumSize çökmesine
     * girmeden dizen, görünmeyen bileşenlerin boşluklarını sıfırlayan özel form konteyneri.
     */
    private static class VerticalFormPanel extends JPanel {
        private final List<JComponent> rows = new ArrayList<>();
        private final List<Integer> bottomGaps = new ArrayList<>();
        private final boolean centerVerticallyWhenExtraSpace;

        VerticalFormPanel(boolean centerVerticallyWhenExtraSpace) {
            super(null);
            this.centerVerticallyWhenExtraSpace = centerVerticallyWhenExtraSpace;
            setOpaque(false);
        }

        void addRow(JComponent comp, int bottomGap) {
            rows.add(comp);
            bottomGaps.add(bottomGap);
            add(comp);
        }

        private int resolveInnerWidth() {
            Insets in = getInsets();
            int w = getWidth();
            if (w <= 0 && getParent() != null) {
                w = getParent().getWidth();
            }
            if (w <= 0) {
                w = 480;
            }
            return Math.max(120, w - in.left - in.right);
        }

        private int computeContentHeight(int innerW) {
            int total = 0;
            int lastVisibleIndex = -1;
            for (int i = 0; i < rows.size(); i++) {
                if (rows.get(i).isVisible()) {
                    lastVisibleIndex = i;
                }
            }
            for (int i = 0; i < rows.size(); i++) {
                JComponent comp = rows.get(i);
                if (!comp.isVisible()) {
                    continue;
                }
                if (comp.getWidth() != innerW || comp.getHeight() <= 0) {
                    comp.setSize(innerW, Math.max(1, comp.getHeight()));
                }
                int ch = Math.max(comp.getPreferredSize().height, comp.getMinimumSize().height);
                total += ch;
                if (i != lastVisibleIndex) {
                    total += bottomGaps.get(i);
                }
            }
            return total;
        }

        @Override
        public Dimension getPreferredSize() {
            Insets in = getInsets();
            int innerW = resolveInnerWidth();
            int contentH = computeContentHeight(innerW);
            return new Dimension(innerW + in.left + in.right, contentH + in.top + in.bottom);
        }

        @Override
        public Dimension getMinimumSize() {
            return getPreferredSize();
        }

        @Override
        public void doLayout() {
            Insets in = getInsets();
            int innerW = resolveInnerWidth();
            int contentH = computeContentHeight(innerW);
            int availContentH = getHeight() - in.top - in.bottom;
            int extraOffset = (centerVerticallyWhenExtraSpace && availContentH > contentH)
                    ? (availContentH - contentH) / 2
                    : 0;

            int y = in.top + extraOffset;
            for (int i = 0; i < rows.size(); i++) {
                JComponent comp = rows.get(i);
                if (!comp.isVisible()) {
                    continue;
                }
                if (comp.getWidth() != innerW || comp.getHeight() <= 0) {
                    comp.setSize(innerW, Math.max(1, comp.getHeight()));
                }
                int ch = Math.max(comp.getPreferredSize().height, comp.getMinimumSize().height);
                comp.setBounds(in.left, y, innerW, ch);
                comp.doLayout();
                y += ch + bottomGaps.get(i);
            }
        }
    }

    /**
     * Yalnızca o an görünür olan (LOGIN veya REGISTER) kartın yüksekliğini baz alan CardLayout.
     */
    private static class ActiveOnlyCardLayout extends CardLayout {
        @Override
        public Dimension preferredLayoutSize(Container parent) {
            synchronized (parent.getTreeLock()) {
                Insets insets = parent.getInsets();
                Component active = findVisibleChild(parent);
                if (active != null) {
                    active.setSize(Math.max(120, parent.getWidth() - insets.left - insets.right), active.getHeight());
                    Dimension d = active.getPreferredSize();
                    return new Dimension(
                            d.width + insets.left + insets.right,
                            d.height + insets.top + insets.bottom
                    );
                }
                return super.preferredLayoutSize(parent);
            }
        }

        @Override
        public Dimension minimumLayoutSize(Container parent) {
            return preferredLayoutSize(parent);
        }

        private Component findVisibleChild(Container parent) {
            for (int i = 0; i < parent.getComponentCount(); i++) {
                Component c = parent.getComponent(i);
                if (c.isVisible()) {
                    return c;
                }
            }
            return parent.getComponentCount() > 0 ? parent.getComponent(0) : null;
        }
    }

    /**
     * İki sütunlu giriş/kayıt kartını geniş ekranda max 900px, dar ekranda (<760px) sol vitrini gizleyerek
     * max 460px genişlikte ortalayan ve yüksekliği içeriğe göre kırpılmasız hesaplayan responsive sarmalayıcı.
     */
    private class AuthCardHost extends JPanel {

        AuthCardHost() {
            super(null);
            setOpaque(false);
        }

        private void syncCompactVisibility(boolean compact) {
            if (brandSidePanel.isVisible() == compact) {
                brandSidePanel.setVisible(!compact);
            }
            if (loginMobileBrand.isVisible() != compact) {
                loginMobileBrand.setVisible(compact);
            }
            if (registerMobileBrand.isVisible() != compact) {
                registerMobileBrand.setVisible(compact);
            }
        }

        private int computeRightColumnHeight(int rightWidth) {
            int totalH = 0;
            if (infoBannerBox.isVisible()) {
                int textAvailW = Math.max(120, rightWidth - 76 - 24);
                if (infoBannerText.getWidth() != textAvailW || infoBannerText.getHeight() <= 0) {
                    infoBannerText.setSize(textAvailW, Math.max(1, infoBannerText.getHeight()));
                }
                infoBannerBox.setSize(rightWidth, Math.max(1, infoBannerBox.getHeight()));
                totalH += infoBannerBox.getPreferredSize().height;
            }
            rightCardHost.setSize(rightWidth, Math.max(1, rightCardHost.getHeight()));
            totalH += rightCardHost.getPreferredSize().height;
            return totalH;
        }

        private int resolveStageHeight(int cardH) {
            int minStageH = cardH + 24;
            if (scrollPane == null || scrollPane.getViewport() == null) {
                return minStageH;
            }
            int viewportH = scrollPane.getViewport().getHeight();
            if (viewportH <= 0) {
                return minStageH;
            }
            // ResponsivePageContainer: 20px üst boşluk + topBar + 14px + centerSection + 28px + 24px + footer
            int topOverhead = 20 + topBar.getPreferredSize().height + 14;
            int bottomOverhead = 28 + 24 + footer.getPreferredSize().height;
            int availStageH = viewportH - topOverhead - bottomOverhead;
            return Math.max(minStageH, availStageH);
        }

        @Override
        public Dimension getPreferredSize() {
            int availW = getWidth();
            if (availW <= 0 && getParent() != null) {
                availW = getParent().getWidth();
            }
            if (availW <= 0) {
                availW = 960;
            }

            boolean compact = availW < COMPACT_BREAKPOINT;
            syncCompactVisibility(compact);

            int cardW = compact ? Math.min(460, availW) : Math.min(900, availW);
            int cardH;

            if (compact) {
                cardH = computeRightColumnHeight(cardW);
            } else {
                int leftW = (int) Math.round(cardW * 0.44);
                int rightW = cardW - leftW;
                brandSidePanel.setSize(leftW, Math.max(1, brandSidePanel.getHeight()));
                int leftH = Math.max(520, brandSidePanel.getPreferredSize().height);
                int rightH = computeRightColumnHeight(rightW);
                cardH = Math.max(leftH, rightH);
            }

            return new Dimension(availW, resolveStageHeight(cardH));
        }

        @Override
        public Dimension getMinimumSize() {
            return getPreferredSize();
        }

        @Override
        public void doLayout() {
            int availW = getWidth();
            if (availW <= 0) {
                return;
            }

            boolean compact = availW < COMPACT_BREAKPOINT;
            syncCompactVisibility(compact);

            int cardW = compact ? Math.min(460, availW) : Math.min(900, availW);
            int cardX = Math.max(0, (availW - cardW) / 2);

            if (compact) {
                int cardH = computeRightColumnHeight(cardW);
                int cardY = Math.max(12, (getHeight() - cardH) / 2);
                shellCard.setBounds(cardX, cardY, cardW, cardH);
                rightColumn.setBounds(0, 0, cardW, cardH);
                rightColumn.doLayout();
                shellCard.validate();
            } else {
                int leftW = (int) Math.round(cardW * 0.44);
                int rightW = cardW - leftW;
                brandSidePanel.setSize(leftW, Math.max(1, brandSidePanel.getHeight()));
                int leftH = Math.max(520, brandSidePanel.getPreferredSize().height);
                int rightH = computeRightColumnHeight(rightW);
                int cardH = Math.max(leftH, rightH);
                int cardY = Math.max(12, (getHeight() - cardH) / 2);

                shellCard.setBounds(cardX, cardY, cardW, cardH);
                brandSidePanel.setBounds(0, 0, leftW, cardH);
                brandSidePanel.doLayout();
                rightColumn.setBounds(leftW, 0, rightW, cardH);
                rightColumn.doLayout();
                shellCard.validate();
            }
        }
    }
}
