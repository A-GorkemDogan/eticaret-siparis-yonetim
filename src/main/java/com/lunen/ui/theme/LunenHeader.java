package com.lunen.ui.theme;

import com.lunen.model.Category;
import com.lunen.security.SessionManager;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.LayoutManager;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Tüm müşteri sayfalarında ortak duran responsive LUNEN üst çubuğu:
 * - Navigasyon bağlantıları logo ile arama çubuğu arasında her zaman tam orta noktada kalır.
 * - Taşma yapmayan dinamik Kategoriler mega-menüsü ve A-Z filtreli Markalar mega-menüsü içerir.
 */
public class LunenHeader extends JPanel {

    private final JButton brandBtn;
    private final JPanel navPanel;
    private final JPanel rightGroup;
    private final JTextField searchField;
    private final LunenSplitCapsule cartCapsule;
    private final JButton categoriesBtn;
    private final JButton brandsBtn;
    private final JButton profileBtn;

    private final JPopupMenu categoriesPopup;
    private final JPopupMenu brandsPopup;

    private final CardLayout authSlotLayout = new CardLayout();
    private final JPanel authSlot = new JPanel(authSlotLayout);
    private final JButton loginBtn;
    private final JButton returnToAdminBtn;
    private boolean guestMode = false;
    private boolean staffPreviewMode = false;
    private Runnable onLoginClick;
    private Runnable onReturnToAdminClick;

    private List<Category> currentCategories = new ArrayList<>();
    private List<String> currentBrands = new ArrayList<>();

    private Runnable onHomeClick;
    private Consumer<Category> onCategorySelect;
    private Consumer<String> onBrandSelect;
    private Runnable onPcBuilderClick;
    private Runnable onContactClick;
    private Consumer<String> onSearch;
    private Consumer<String> onSearchBarOpen;
    private Runnable onCartClick;
    private Runnable onProfileClick;

    public LunenHeader() {
        setBackground(LunenTheme.BG_CARD);
        setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, LunenTheme.BORDER),
                BorderFactory.createEmptyBorder(12, 24, 12, 24)
        ));
        setLayout(new ExactCenterHeaderLayout());

        Icon logoIcon = LunenIcons.brandLogo(36);
        if (logoIcon != null) {
            brandBtn = new JButton(logoIcon);
            brandBtn.setToolTipText("LUNEN — Anasayfa");
        } else {
            brandBtn = new JButton("LUNEN", LunenIcons.logo(22, LunenTheme.PRIMARY));
            brandBtn.setFont(LunenTheme.FONT_BRAND);
            brandBtn.setForeground(LunenTheme.PRIMARY);
            brandBtn.setIconTextGap(9);
        }
        brandBtn.setContentAreaFilled(false);
        brandBtn.setBorderPainted(false);
        brandBtn.setFocusPainted(false);
        brandBtn.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 0));
        brandBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        brandBtn.addActionListener(e -> {
            if (onHomeClick != null) onHomeClick.run();
        });

        navPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 10, 0));
        navPanel.setOpaque(false);

        JButton homeBtn = createNavLink("Anasayfa");
        homeBtn.addActionListener(e -> {
            if (onHomeClick != null) onHomeClick.run();
        });

        categoriesBtn = createDropdownNavLink("Kategoriler");
        categoriesPopup = createCleanPopup();
        categoriesBtn.addActionListener(e -> showCategoriesMegaMenu());

        brandsBtn = createDropdownNavLink("Markalar");
        brandsPopup = createCleanPopup();
        brandsBtn.addActionListener(e -> showBrandsMegaMenu());

        JButton pcBuilderBtn = createNavLink("Kendi PC'ni Topla");
        pcBuilderBtn.addActionListener(e -> {
            if (onPcBuilderClick != null) onPcBuilderClick.run();
        });

        JButton contactBtn = createNavLink("İletişim");
        contactBtn.addActionListener(e -> {
            if (onContactClick != null) onContactClick.run();
        });

        navPanel.add(homeBtn);
        navPanel.add(categoriesBtn);
        navPanel.add(brandsBtn);
        navPanel.add(pcBuilderBtn);
        navPanel.add(contactBtn);

        rightGroup = new JPanel();
        rightGroup.setOpaque(false);
        rightGroup.setLayout(new BoxLayout(rightGroup, BoxLayout.X_AXIS));

        searchField = LunenComponents.createTextField("Ürün, marka ara...");
        searchField.putClientProperty("JTextField.trailingIcon", LunenIcons.search(15, LunenTheme.TEXT_SECONDARY));
        searchField.putClientProperty("Component.arc", 16);
        searchField.setPreferredSize(new Dimension(210, 36));
        searchField.setMaximumSize(new Dimension(230, 36));
        searchField.setCursor(Cursor.getPredefinedCursor(Cursor.TEXT_CURSOR));
        searchField.addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                if (onSearchBarOpen != null) {
                    String current = searchField.getText().trim();
                    searchField.setText("");
                    onSearchBarOpen.accept(current);
                }
            }
        });
        searchField.addKeyListener(new java.awt.event.KeyAdapter() {
            @Override
            public void keyTyped(java.awt.event.KeyEvent e) {
                if (onSearchBarOpen != null && !Character.isISOControl(e.getKeyChar())) {
                    String seed = String.valueOf(e.getKeyChar());
                    e.consume();
                    searchField.setText("");
                    onSearchBarOpen.accept(seed);
                }
            }
        });
        searchField.addActionListener(e -> {
            if (onSearchBarOpen != null) {
                String current = searchField.getText().trim();
                searchField.setText("");
                onSearchBarOpen.accept(current);
            } else if (onSearch != null) {
                onSearch.accept(searchField.getText().trim());
            }
        });

        cartCapsule = new LunenSplitCapsule("Sepetim", "0", 0.58, 132, 136, 36, 16);
        cartCapsule.setRightIcon(LunenIcons.bag(14, Color.WHITE));
        cartCapsule.setOnClick(() -> {
            if (onCartClick != null) onCartClick.run();
        });

        profileBtn = createCircleProfileButton();
        profileBtn.setToolTipText("Hesabım");
        profileBtn.addActionListener(e -> {
            if (onProfileClick != null) onProfileClick.run();
        });

        loginBtn = new JButton("Giriş Yap") {
            private boolean hover = false;

            {
                addMouseListener(new java.awt.event.MouseAdapter() {
                    @Override public void mouseEntered(java.awt.event.MouseEvent e) { hover = true; repaint(); }
                    @Override public void mouseExited(java.awt.event.MouseEvent e) { hover = false; repaint(); }
                });
            }

            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(hover ? LunenTheme.ACCENT.darker() : LunenTheme.ACCENT);
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 18, 18);
                g2.dispose();
                super.paintComponent(g);
            }
        };
        loginBtn.setFont(LunenTheme.FONT_SMALL_BOLD);
        loginBtn.setForeground(Color.WHITE);
        loginBtn.setOpaque(false);
        loginBtn.setContentAreaFilled(false);
        loginBtn.setBorderPainted(false);
        loginBtn.setFocusPainted(false);
        loginBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        loginBtn.setPreferredSize(new Dimension(96, 36));
        loginBtn.setMinimumSize(new Dimension(96, 36));
        loginBtn.setMaximumSize(new Dimension(96, 36));
        loginBtn.addActionListener(e -> {
            if (onLoginClick != null) onLoginClick.run();
        });

        returnToAdminBtn = new JButton("Yönetim Paneline Dön", LunenIcons.grid(14, Color.WHITE)) {
            private boolean hover = false;

            {
                addMouseListener(new java.awt.event.MouseAdapter() {
                    @Override public void mouseEntered(java.awt.event.MouseEvent e) { hover = true; repaint(); }
                    @Override public void mouseExited(java.awt.event.MouseEvent e) { hover = false; repaint(); }
                });
            }

            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(hover ? LunenTheme.ACCENT.darker() : LunenTheme.ACCENT);
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 18, 18);
                g2.dispose();
                super.paintComponent(g);
            }
        };
        returnToAdminBtn.setFont(LunenTheme.FONT_SMALL_BOLD);
        returnToAdminBtn.setForeground(Color.WHITE);
        returnToAdminBtn.setIconTextGap(7);
        returnToAdminBtn.setOpaque(false);
        returnToAdminBtn.setContentAreaFilled(false);
        returnToAdminBtn.setBorderPainted(false);
        returnToAdminBtn.setFocusPainted(false);
        returnToAdminBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        returnToAdminBtn.setBorder(BorderFactory.createEmptyBorder(0, 14, 0, 16));
        returnToAdminBtn.setPreferredSize(new Dimension(184, 36));
        returnToAdminBtn.setMinimumSize(new Dimension(184, 36));
        returnToAdminBtn.setMaximumSize(new Dimension(184, 36));
        returnToAdminBtn.setToolTipText("Mağaza önizlemesinden çıkıp tam ekran Yönetim Paneline dön");
        returnToAdminBtn.addActionListener(e -> {
            if (onReturnToAdminClick != null) onReturnToAdminClick.run();
        });

        authSlot.setOpaque(false);
        authSlot.add(profileBtn, "PROFILE");
        authSlot.add(loginBtn, "LOGIN");
        setGuestMode(false);

        add(brandBtn);
        add(navPanel);
        add(rightGroup);
    }

    public void setGuestMode(boolean guest) {
        this.guestMode = guest;
        this.staffPreviewMode = SessionManager.getInstance().isStaff();
        rebuildRightActionGroup();
    }

    public void setStaffPreviewMode(boolean staffMode) {
        this.staffPreviewMode = staffMode;
        rebuildRightActionGroup();
    }

    private void rebuildRightActionGroup() {
        boolean showStaffReturn = staffPreviewMode || SessionManager.getInstance().isStaff();

        authSlotLayout.show(authSlot, guestMode ? "LOGIN" : "PROFILE");
        Dimension target = guestMode ? loginBtn.getPreferredSize() : profileBtn.getPreferredSize();
        authSlot.setPreferredSize(target);
        authSlot.setMinimumSize(target);
        authSlot.setMaximumSize(target);

        rightGroup.removeAll();
        rightGroup.add(searchField);
        rightGroup.add(Box.createHorizontalStrut(10));
        if (showStaffReturn) {
            rightGroup.add(returnToAdminBtn);
        } else {
            rightGroup.add(cartCapsule);
            rightGroup.add(Box.createHorizontalStrut(10));
            rightGroup.add(authSlot);
        }

        authSlot.revalidate();
        rightGroup.revalidate();
        revalidate();
        repaint();
    }

    public void setOnLoginClick(Runnable onLoginClick) {
        this.onLoginClick = onLoginClick;
    }

    public void setOnReturnToAdminClick(Runnable onReturnToAdminClick) {
        this.onReturnToAdminClick = onReturnToAdminClick;
    }

    private class ExactCenterHeaderLayout implements LayoutManager {
        @Override public void addLayoutComponent(String name, Component comp) { }
        @Override public void removeLayoutComponent(Component comp) { }

        @Override
        public Dimension preferredLayoutSize(Container parent) {
            Insets in = parent.getInsets();
            int h = Math.max(brandBtn.getPreferredSize().height,
                    Math.max(navPanel.getPreferredSize().height, rightGroup.getPreferredSize().height));
            return new Dimension(960, h + in.top + in.bottom);
        }

        @Override
        public Dimension minimumLayoutSize(Container parent) {
            return new Dimension(760, 60);
        }

        @Override
        public void layoutContainer(Container parent) {
            Insets in = parent.getInsets();
            int w = parent.getWidth();
            int h = parent.getHeight();
            int innerH = h - in.top - in.bottom;

            int targetSearchW = w < 960 ? 115 : (w < 1140 ? 155 : 210);
            if (searchField.getPreferredSize().width != targetSearchW) {
                searchField.setPreferredSize(new Dimension(targetSearchW, 36));
                searchField.setMaximumSize(new Dimension(targetSearchW, 36));
                rightGroup.revalidate();
            }

            Dimension leftDim = brandBtn.getPreferredSize();
            Dimension rightDim = rightGroup.getPreferredSize();
            Dimension navDim = navPanel.getPreferredSize();

            int leftX = in.left;
            int leftY = in.top + (innerH - leftDim.height) / 2;
            brandBtn.setBounds(leftX, leftY, leftDim.width, leftDim.height);

            int rightX = Math.max(leftX + leftDim.width + 16, w - in.right - rightDim.width);
            int rightY = in.top + (innerH - rightDim.height) / 2;
            rightGroup.setBounds(rightX, rightY, rightDim.width, rightDim.height);

            int gapStart = leftX + leftDim.width + 12;
            int gapEnd = rightX - 12;
            int availableW = Math.max(0, gapEnd - gapStart);
            int navW = Math.min(navDim.width, availableW);

            int idealScreenCenterX = (w - navW) / 2;
            int minNavX = gapStart;
            int maxNavX = gapEnd - navW;
            int navX = Math.max(minNavX, Math.min(idealScreenCenterX, maxNavX));

            int navY = in.top + (innerH - navDim.height) / 2;
            navPanel.setBounds(navX, navY, navW, navDim.height);
        }
    }

    private JPopupMenu createCleanPopup() {
        JPopupMenu popup = new JPopupMenu();
        popup.setBackground(LunenTheme.BG_CARD);
        popup.setBorder(BorderFactory.createLineBorder(LunenTheme.BORDER_STRONG, 1, true));
        return popup;
    }

    /** Dinamik Kategoriler Mega Menüsü (Taşma yapmayan çok sütunlu kart düzeni) */
    private void showCategoriesMegaMenu() {
        categoriesPopup.removeAll();
        int popupW = Math.min(880, Math.max(480, getWidth() - 64));

        JPanel root = new JPanel(new BorderLayout(0, 14));
        root.setBackground(LunenTheme.BG_CARD);
        root.setBorder(BorderFactory.createEmptyBorder(20, 24, 22, 24));

        JLabel title = new JLabel("Kategoriler (" + currentCategories.size() + ")");
        title.setFont(LunenTheme.FONT_SMALL_BOLD);
        title.setForeground(LunenTheme.TEXT_MUTED);
        root.add(title, BorderLayout.NORTH);

        int estimatedHeight;
        if (currentCategories.isEmpty()) {
            JLabel empty = new JLabel("Henüz kategori eklenmemiş.");
            empty.setFont(LunenTheme.FONT_BODY);
            empty.setForeground(LunenTheme.TEXT_SECONDARY);
            root.add(empty, BorderLayout.CENTER);
            estimatedHeight = 120;
        } else {
            int cols = popupW >= 740 ? 4 : 3;
            int rows = (int) Math.ceil((double) currentCategories.size() / cols);

            JPanel grid = new JPanel(new GridLayout(0, cols, 14, 12));
            grid.setOpaque(false);

            for (Category cat : currentCategories) {
                LunenComponents.RoundedPanel itemCard = new LunenComponents.RoundedPanel(
                        new BorderLayout(0, 6), 10, LunenTheme.BG_PAGE, LunenTheme.BORDER
                );
                itemCard.setBorder(BorderFactory.createEmptyBorder(12, 14, 12, 14));
                itemCard.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
                itemCard.setPreferredSize(new Dimension(180, 96));

                JLabel nameLbl = new JLabel(cat.getName());
                nameLbl.setFont(LunenTheme.FONT_BODY_BOLD);
                nameLbl.setForeground(LunenTheme.TEXT_PRIMARY);

                String desc = (cat.getDescription() != null && !cat.getDescription().isBlank())
                        ? cat.getDescription().trim()
                        : "Tüm " + cat.getName() + " ürünleri";

                JTextArea descArea = new JTextArea(desc);
                descArea.setFont(LunenTheme.FONT_SMALL);
                descArea.setForeground(LunenTheme.TEXT_SECONDARY);
                descArea.setEditable(false);
                descArea.setFocusable(false);
                descArea.setOpaque(false);
                descArea.setLineWrap(true);
                descArea.setWrapStyleWord(true);
                descArea.setBorder(BorderFactory.createEmptyBorder());
                descArea.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

                itemCard.add(nameLbl, BorderLayout.NORTH);
                itemCard.add(descArea, BorderLayout.CENTER);

                MouseAdapter clicker = new MouseAdapter() {
                    @Override
                    public void mouseEntered(MouseEvent e) {
                        itemCard.setBorderColor(LunenTheme.PRIMARY);
                        itemCard.setFillColor(LunenTheme.BG_CARD);
                    }
                    @Override
                    public void mouseExited(MouseEvent e) {
                        itemCard.setBorderColor(LunenTheme.BORDER);
                        itemCard.setFillColor(LunenTheme.BG_PAGE);
                    }
                    @Override
                    public void mouseClicked(MouseEvent e) {
                        categoriesPopup.setVisible(false);
                        if (onCategorySelect != null) onCategorySelect.accept(cat);
                    }
                };
                itemCard.addMouseListener(clicker);
                nameLbl.addMouseListener(clicker);
                descArea.addMouseListener(clicker);
                grid.add(itemCard);
            }

            JScrollPane gridScroll = new JScrollPane(grid);
            gridScroll.setBorder(BorderFactory.createEmptyBorder());
            gridScroll.getViewport().setBackground(LunenTheme.BG_CARD);
            gridScroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
            gridScroll.getVerticalScrollBar().setUnitIncrement(22);

            root.add(gridScroll, BorderLayout.CENTER);
            estimatedHeight = Math.min(460, rows * 108 + 78);
        }

        root.setPreferredSize(new Dimension(popupW, estimatedHeight));
        categoriesPopup.add(root);
        int x = Math.max(12, (getWidth() - popupW) / 2);
        categoriesPopup.show(this, x, getHeight() + 2);
    }

    /** Dinamik Markalar Mega Menüsü (Arama + Tümü/#/A-Z + Marka Kartları) */
    private void showBrandsMegaMenu() {
        brandsPopup.removeAll();
        int popupW = Math.min(1060, Math.max(600, getWidth() - 48));

        JPanel root = new JPanel(new BorderLayout(0, 12));
        root.setBackground(LunenTheme.BG_CARD);
        root.setBorder(BorderFactory.createEmptyBorder(18, 22, 18, 22));
        root.setPreferredSize(new Dimension(popupW, 420));

        Set<String> availableLetters = new HashSet<>();
        for (String b : currentBrands) {
            if (b != null && !b.isBlank()) {
                char ch = Character.toUpperCase(b.trim().charAt(0));
                availableLetters.add(Character.isDigit(ch) ? "#" : String.valueOf(ch));
            }
        }

        final String[] selectedLetter = {"ALL"};

        JPanel topBar = new JPanel(new BorderLayout(14, 8));
        topBar.setOpaque(false);

        JTextField brandSearchField = LunenComponents.createTextField("Marka ara...");
        brandSearchField.putClientProperty("Component.arc", 12);
        brandSearchField.setPreferredSize(new Dimension(200, 34));

        JPanel lettersBar = new JPanel(new FlowLayout(FlowLayout.RIGHT, 3, 2));
        lettersBar.setOpaque(false);

        JLabel countLabel = new JLabel();
        countLabel.setFont(LunenTheme.FONT_SMALL);
        countLabel.setForeground(LunenTheme.TEXT_MUTED);

        ResponsiveWrapPanel brandGrid = new ResponsiveWrapPanel(FlowLayout.LEFT, 12, 12);
        JScrollPane gridScroll = new JScrollPane(brandGrid);
        gridScroll.setBorder(BorderFactory.createEmptyBorder());
        gridScroll.getViewport().setBackground(LunenTheme.BG_CARD);
        gridScroll.getVerticalScrollBar().setUnitIncrement(18);
        gridScroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);

        List<JButton> letterButtons = new ArrayList<>();

        Runnable renderBrands = () -> {
            String query = brandSearchField.getText().trim().toLowerCase(Locale.of("tr", "TR"));
            brandGrid.removeAll();
            int shown = 0;

            for (String brand : currentBrands) {
                if (brand == null || brand.isBlank()) continue;
                String trimmed = brand.trim();

                if (!"ALL".equals(selectedLetter[0])) {
                    char first = Character.toUpperCase(trimmed.charAt(0));
                    String key = Character.isDigit(first) ? "#" : String.valueOf(first);
                    if (!selectedLetter[0].equals(key)) continue;
                }

                if (!query.isEmpty() && !trimmed.toLowerCase(Locale.of("tr", "TR")).contains(query)) {
                    continue;
                }

                brandGrid.add(createBrandTile(trimmed));
                shown++;
            }

            if (shown == 0) {
                JLabel noMatch = new JLabel("Eşleşen marka bulunamadı.");
                noMatch.setFont(LunenTheme.FONT_BODY);
                noMatch.setForeground(LunenTheme.TEXT_SECONDARY);
                noMatch.setBorder(BorderFactory.createEmptyBorder(24, 8, 24, 8));
                brandGrid.add(noMatch);
            }

            countLabel.setText(shown + " marka · A'dan Z'ye");
            brandGrid.revalidate();
            brandGrid.repaint();
        };

        Runnable updateLetterStyles = () -> {
            for (JButton b : letterButtons) {
                String code = (String) b.getClientProperty("letterCode");
                boolean isSelected = code.equals(selectedLetter[0]);
                if (isSelected) {
                    b.setOpaque(true);
                    b.setBackground(LunenTheme.PRIMARY);
                    b.setForeground(Color.WHITE);
                } else {
                    b.setOpaque(false);
                    b.setForeground(b.isEnabled() ? LunenTheme.TEXT_PRIMARY : LunenTheme.TEXT_MUTED);
                }
            }
        };

        String[] keys = {"ALL", "#", "A", "B", "C", "D", "E", "F", "G", "H", "I", "J", "K", "L", "M",
                "N", "O", "P", "Q", "R", "S", "T", "U", "V", "W", "X", "Y", "Z"};
        for (String key : keys) {
            String label = "ALL".equals(key) ? "Tümü" : key;
            JButton btn = new JButton(label);
            btn.putClientProperty("letterCode", key);
            btn.setFont("ALL".equals(key) ? LunenTheme.FONT_SMALL_BOLD : new Font("Segoe UI", Font.BOLD, 11));
            btn.setFocusPainted(false);
            btn.setBorderPainted(false);
            btn.setContentAreaFilled(false);
            btn.setBorder(BorderFactory.createEmptyBorder(4, "ALL".equals(key) ? 10 : 5, 4, "ALL".equals(key) ? 10 : 5));

            boolean enabled = "ALL".equals(key) || availableLetters.contains(key);
            btn.setEnabled(enabled);
            btn.setCursor(enabled ? Cursor.getPredefinedCursor(Cursor.HAND_CURSOR) : Cursor.getDefaultCursor());
            btn.addActionListener(e -> {
                selectedLetter[0] = key;
                updateLetterStyles.run();
                renderBrands.run();
            });
            letterButtons.add(btn);
            lettersBar.add(btn);
        }

        brandSearchField.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { renderBrands.run(); }
            @Override public void removeUpdate(DocumentEvent e) { renderBrands.run(); }
            @Override public void changedUpdate(DocumentEvent e) { renderBrands.run(); }
        });

        topBar.add(brandSearchField, BorderLayout.WEST);
        topBar.add(lettersBar, BorderLayout.CENTER);

        JPanel headerSection = new JPanel(new BorderLayout(0, 8));
        headerSection.setOpaque(false);
        headerSection.add(topBar, BorderLayout.NORTH);
        headerSection.add(countLabel, BorderLayout.SOUTH);

        root.add(headerSection, BorderLayout.NORTH);
        root.add(gridScroll, BorderLayout.CENTER);

        updateLetterStyles.run();
        renderBrands.run();

        brandsPopup.add(root);
        int x = Math.max(12, (getWidth() - popupW) / 2);
        brandsPopup.show(this, x, getHeight() + 2);
    }

    private JPanel createBrandTile(String brandName) {
        LunenComponents.RoundedPanel tile = new LunenComponents.RoundedPanel(
                new BorderLayout(0, 4), 12, LunenTheme.BG_CARD, LunenTheme.BORDER
        );
        tile.setPreferredSize(new Dimension(132, 82));
        tile.setBorder(BorderFactory.createEmptyBorder(10, 8, 8, 8));
        tile.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

        String slug = brandName.toLowerCase(Locale.ENGLISH).replaceAll("[^a-z0-9]", "");
        String logoPath = "images/brand_" + slug + ".png";
        JLabel markLbl = new JLabel("", SwingConstants.CENTER);
        if (getClass().getResource("/" + logoPath) != null) {
            LunenComponents.setScaledImage(markLbl, logoPath, brandName, 90, 38);
        } else {
            markLbl.setText(brandName.toUpperCase(Locale.ENGLISH));
            markLbl.setFont(new Font("Segoe UI", Font.BOLD, 15));
            markLbl.setForeground(LunenTheme.PRIMARY);
        }

        JLabel nameLbl = new JLabel(brandName, SwingConstants.CENTER);
        nameLbl.setFont(LunenTheme.FONT_SMALL);
        nameLbl.setForeground(LunenTheme.TEXT_SECONDARY);

        tile.add(markLbl, BorderLayout.CENTER);
        tile.add(nameLbl, BorderLayout.SOUTH);

        MouseAdapter interaction = new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                tile.setBorderColor(LunenTheme.PRIMARY);
                tile.setFillColor(LunenTheme.BG_PAGE);
            }
            @Override
            public void mouseExited(MouseEvent e) {
                tile.setBorderColor(LunenTheme.BORDER);
                tile.setFillColor(LunenTheme.BG_CARD);
            }
            @Override
            public void mouseClicked(MouseEvent e) {
                brandsPopup.setVisible(false);
                if (onBrandSelect != null) onBrandSelect.accept(brandName);
            }
        };
        tile.addMouseListener(interaction);
        markLbl.addMouseListener(interaction);
        nameLbl.addMouseListener(interaction);
        return tile;
    }

    private JButton createNavLink(String text) {
        JButton btn = new JButton(text);
        btn.setFont(LunenTheme.FONT_BODY_BOLD);
        btn.setForeground(LunenTheme.TEXT_SECONDARY);
        btn.setContentAreaFilled(false);
        btn.setBorderPainted(false);
        btn.setFocusPainted(false);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        btn.setBorder(BorderFactory.createEmptyBorder(6, 7, 6, 7));
        btn.addMouseListener(new MouseAdapter() {
            @Override public void mouseEntered(MouseEvent e) { btn.setForeground(LunenTheme.PRIMARY); }
            @Override public void mouseExited(MouseEvent e) { btn.setForeground(LunenTheme.TEXT_SECONDARY); }
        });
        return btn;
    }

    private JButton createDropdownNavLink(String text) {
        JButton btn = createNavLink(text);
        btn.setIcon(LunenIcons.chevronDown(12, LunenTheme.TEXT_SECONDARY));
        btn.setHorizontalTextPosition(SwingConstants.LEFT);
        btn.setIconTextGap(5);
        return btn;
    }

    private JButton createCircleProfileButton() {
        JButton btn = new JButton(LunenIcons.user(18, LunenTheme.TEXT_PRIMARY)) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                int d = Math.min(getWidth(), getHeight()) - 2;
                int x = (getWidth() - d) / 2;
                int y = (getHeight() - d) / 2;
                g2.setColor(getModel().isRollover() ? LunenTheme.BG_HOVER : LunenTheme.BG_CARD);
                g2.fillOval(x, y, d, d);
                g2.setColor(LunenTheme.BORDER_STRONG);
                g2.drawOval(x, y, d, d);
                g2.dispose();
                super.paintComponent(g);
            }
        };
        btn.setPreferredSize(new Dimension(36, 36));
        btn.setMinimumSize(new Dimension(36, 36));
        btn.setMaximumSize(new Dimension(36, 36));
        btn.setContentAreaFilled(false);
        btn.setBorderPainted(false);
        btn.setFocusPainted(false);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return btn;
    }

    public void setCategories(List<Category> categories) {
        this.currentCategories = categories != null ? new ArrayList<>(categories) : new ArrayList<>();
    }

    public void setBrands(List<String> brands) {
        this.currentBrands = brands != null ? new ArrayList<>(brands) : new ArrayList<>();
        Collections.sort(this.currentBrands, String.CASE_INSENSITIVE_ORDER);
    }

    public void setCartCount(int count) {
        cartCapsule.setRightText(String.valueOf(Math.max(0, count)));
    }

    public void setUserTooltip(String fullName) {
        profileBtn.setToolTipText(fullName != null && !fullName.isBlank() ? "Hesabım (" + fullName + ")" : "Hesabım");
    }

    public String getSearchText() {
        return searchField.getText().trim();
    }

    public void clearSearch() {
        searchField.setText("");
    }

    public void setOnHomeClick(Runnable onHomeClick) { this.onHomeClick = onHomeClick; }
    public void setOnCategorySelect(Consumer<Category> onCategorySelect) { this.onCategorySelect = onCategorySelect; }
    public void setOnBrandSelect(Consumer<String> onBrandSelect) { this.onBrandSelect = onBrandSelect; }
    public void setOnPcBuilderClick(Runnable onPcBuilderClick) { this.onPcBuilderClick = onPcBuilderClick; }
    public void setOnContactClick(Runnable onContactClick) { this.onContactClick = onContactClick; }
    public void setOnSearch(Consumer<String> onSearch) { this.onSearch = onSearch; }
    public void setOnSearchBarOpen(Consumer<String> onSearchBarOpen) { this.onSearchBarOpen = onSearchBarOpen; }
    public void setOnCartClick(Runnable onCartClick) { this.onCartClick = onCartClick; }
    public void setOnProfileClick(Runnable onProfileClick) { this.onProfileClick = onProfileClick; }
}