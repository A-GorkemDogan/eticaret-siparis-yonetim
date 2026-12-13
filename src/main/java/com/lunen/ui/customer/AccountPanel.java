package com.lunen.ui.customer;

import com.lunen.dao.AddressDAO;
import com.lunen.dao.FavoriteDAO;
import com.lunen.dao.UserDAO;
import com.lunen.model.Notification;
import com.lunen.model.Order;
import com.lunen.model.OrderItem;
import com.lunen.model.OrderStatus;
import com.lunen.model.OrderStatusHistory;
import com.lunen.model.Product;
import com.lunen.model.User;
import com.lunen.model.UserAddress;
import com.lunen.security.SessionManager;
import com.lunen.ui.theme.LunenComponents;
import com.lunen.ui.theme.LunenFooter;
import com.lunen.ui.theme.LunenProductCard;
import com.lunen.ui.theme.LunenTheme;
import com.lunen.ui.theme.ResponsiveSplitPanel;
import com.lunen.ui.theme.ResponsiveWrapPanel;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.DefaultComboBoxModel;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * 4 sekmeli responsive Hesabım sayfası: Profilim, Adreslerim, Favorilerim, Siparişlerim.
 */
public class AccountPanel extends JPanel {

    /**
     * Taraf B OrderDAO + State + Observer sınıflarını eklediğinde Siparişlerim sekmesini bağlamak için köprü.
     */
    public interface OrdersBridge {
        List<Order> getOrdersForUser(int userId);
        List<OrderStatusHistory> getStatusHistory(int orderId);
        void cancelOrder(Order order);
        void updateShippingAddress(Order order, UserAddress newAddress);
    }

    /**
     * Taraf B NotificationDAO / Observer çıktılarını Bildirimlerim sekmesine bağlamak için köprü.
     */
    @FunctionalInterface
    public interface NotificationsBridge {
        List<Notification> getNotificationsForUser(int userId);
    }

    public static final String TAB_PROFILE = "PROFILE";
    public static final String TAB_ADDRESSES = "ADDRESSES";
    public static final String TAB_FAVORITES = "FAVORITES";
    public static final String TAB_ORDERS = "ORDERS";
    public static final String TAB_NOTIFICATIONS = "NOTIFICATIONS";

    private final UserDAO userDAO;
    private final AddressDAO addressDAO;
    private final FavoriteDAO favoriteDAO;

    private final LunenComponents.ResponsivePageContainer page;
    private final CardLayout tabCards;
    private final JPanel tabHost;
    private final Map<String, JButton> tabButtons = new LinkedHashMap<>();
    private final LunenFooter footer;

    // Profil sekmesi alanları
    private JTextField profileNameField;
    private JTextField profileEmailField;
    private JTextField profilePhoneField;
    private JTextField profileAddressField;
    private JLabel profileStatusLabel;

    private JPasswordField currentPassField;
    private JPasswordField newPassField;
    private JPasswordField confirmPassField;
    private JLabel passStatusLabel;

    // Adresler, Favoriler, Siparişler alanları
    private ResponsiveWrapPanel addressesGrid;
    private ResponsiveWrapPanel favoritesGrid;
    private JPanel ordersListHost;
    private JPanel notificationsListHost;

    private String currentTabKey = TAB_PROFILE;
    private Integer inlineAddressOrderId;
    private Integer preselectedAddressId;
    private Integer addressUpdatedOrderId;
    private String addressUpdatedMessage;

    private OrdersBridge ordersBridge;
    private NotificationsBridge notificationsBridge;
    private Runnable onBack;
    private Runnable onLogout;
    private Consumer<Product> onProductClick;
    private Consumer<String> onProfileNameUpdated;
    private Runnable onRequestNewAddress;
    private Consumer<UserAddress> onRequestEditAddress;

    public AccountPanel(UserDAO userDAO, AddressDAO addressDAO, FavoriteDAO favoriteDAO) {
        super(new BorderLayout());
        this.userDAO = userDAO;
        this.addressDAO = addressDAO;
        this.favoriteDAO = favoriteDAO;
        setBackground(LunenTheme.BG_PAGE);

        page = new LunenComponents.ResponsivePageContainer(1280);

        // 1. Üst Geri Tuşu + Başlık + Çıkış Yap
        JPanel topHeader = new JPanel(new BorderLayout(12, 6));
        topHeader.setOpaque(false);

        JButton backBtn = LunenComponents.createBackButton("Alışverişe Dön");
        backBtn.addActionListener(e -> {
            if (onBack != null) onBack.run();
        });
        JPanel backWrap = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        backWrap.setOpaque(false);
        backWrap.add(backBtn);

        JLabel titleLbl = new JLabel("Hesabım");
        titleLbl.setFont(LunenTheme.FONT_H1);
        titleLbl.setForeground(LunenTheme.TEXT_PRIMARY);

        JButton logoutBtn = LunenComponents.createSecondaryButton("Çıkış Yap");
        logoutBtn.addActionListener(e -> {
            int res = JOptionPane.showConfirmDialog(this, "Oturumunuzu kapatmak istiyor musunuz?",
                    "Çıkış Yap", JOptionPane.YES_NO_OPTION);
            if (res == JOptionPane.YES_OPTION && onLogout != null) {
                onLogout.run();
            }
        });
        JPanel logoutWrap = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 4));
        logoutWrap.setOpaque(false);
        logoutWrap.add(logoutBtn);

        topHeader.add(backWrap, BorderLayout.NORTH);
        topHeader.add(titleLbl, BorderLayout.WEST);
        topHeader.add(logoutWrap, BorderLayout.EAST);
        page.addSection(topHeader, 16);

        // 2. Yatay Sekme Çubuğu (ResponsiveWrapPanel ile dar pencerede alt satıra sarar)
        ResponsiveWrapPanel tabBar = new ResponsiveWrapPanel(FlowLayout.LEFT, 10, 8);
        addTabButton(tabBar, TAB_PROFILE, "Profilim & Şifre");
        addTabButton(tabBar, TAB_ADDRESSES, "Adreslerim");
        addTabButton(tabBar, TAB_FAVORITES, "Favorilerim");
        addTabButton(tabBar, TAB_ORDERS, "Siparişlerim");
        addTabButton(tabBar, TAB_NOTIFICATIONS, "Bildirimlerim");
        page.addSection(tabBar, 18);

        // 3. Sekme İçerikleri
        tabCards = new ActiveOnlyCardLayout();
        tabHost = new JPanel(tabCards);
        tabHost.setOpaque(false);
        tabHost.add(buildProfileTab(), TAB_PROFILE);
        tabHost.add(buildAddressesTab(), TAB_ADDRESSES);
        tabHost.add(buildFavoritesTab(), TAB_FAVORITES);
        tabHost.add(buildOrdersTab(), TAB_ORDERS);
        tabHost.add(buildNotificationsTab(), TAB_NOTIFICATIONS);
        page.addSection(tabHost, 28);

        footer = new LunenFooter();
        page.setFooter(footer);

        add(LunenComponents.createCleanScrollPane(page), BorderLayout.CENTER);
        selectTab(TAB_PROFILE);
    }

    public void refreshAll() {
        loadProfileFields();
        refreshAddresses();
        refreshFavorites();
        refreshOrders();
        refreshNotifications();
    }

    public void selectTab(String tabKey) {
        this.currentTabKey = tabKey;
        if (!TAB_ORDERS.equals(tabKey)) {
            addressUpdatedOrderId = null;
            addressUpdatedMessage = null;
        }
        tabCards.show(tabHost, tabKey);
        for (Map.Entry<String, JButton> entry : tabButtons.entrySet()) {
            boolean active = entry.getKey().equals(tabKey);
            JButton btn = entry.getValue();
            btn.setBackground(active ? LunenTheme.PRIMARY : LunenTheme.BG_CARD);
            btn.setForeground(active ? Color.WHITE : LunenTheme.TEXT_PRIMARY);
            btn.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(active ? LunenTheme.PRIMARY : LunenTheme.BORDER_STRONG, 1, true),
                    BorderFactory.createEmptyBorder(8, 16, 8, 16)
            ));
        }

        if (TAB_PROFILE.equals(tabKey)) loadProfileFields();
        else if (TAB_ADDRESSES.equals(tabKey)) refreshAddresses();
        else if (TAB_FAVORITES.equals(tabKey)) refreshFavorites();
        else if (TAB_ORDERS.equals(tabKey)) refreshOrders();
        else if (TAB_NOTIFICATIONS.equals(tabKey)) refreshNotifications();

        tabHost.revalidate();
        page.revalidate();
        page.repaint();
    }

    private void addTabButton(JPanel bar, String key, String label) {
        JButton btn = new JButton(label);
        btn.setFont(LunenTheme.FONT_BODY_BOLD);
        btn.setFocusPainted(false);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        btn.addActionListener(e -> selectTab(key));
        tabButtons.put(key, btn);
        bar.add(btn);
    }

    // =========================================================================
    // SEKME 1: PROFİL & ŞİFRE GÜNCELLEME
    // =========================================================================
    private JPanel buildProfileTab() {
        // Sol Kart: Kişisel Bilgiler
        JPanel infoCard = LunenComponents.createCardPanel(new GridBagLayout(), 24);
        int r = 0;

        JLabel h1 = new JLabel("Kişisel Bilgiler");
        h1.setFont(LunenTheme.FONT_H2);
        h1.setForeground(LunenTheme.TEXT_PRIMARY);
        addRow(infoCard, h1, r++, 0, 14);

        addRow(infoCard, createLabel("Ad Soyad *"), r++, 0, 5);
        profileNameField = createInput("Adınız ve soyadınız");
        addRow(infoCard, profileNameField, r++, 0, 12);

        addRow(infoCard, createLabel("E-posta (Değiştirilemez)"), r++, 0, 5);
        profileEmailField = createInput("");
        profileEmailField.setEditable(false);
        profileEmailField.setBackground(LunenTheme.BG_SUBTLE);
        addRow(infoCard, profileEmailField, r++, 0, 12);

        addRow(infoCard, createLabel("Telefon"), r++, 0, 5);
        profilePhoneField = createInput("05XX XXX XX XX");
        addRow(infoCard, profilePhoneField, r++, 0, 12);

        addRow(infoCard, createLabel("Kısa Adres Notu"), r++, 0, 5);
        profileAddressField = createInput("Ör. Merkez / Kırklareli");
        addRow(infoCard, profileAddressField, r++, 0, 10);

        profileStatusLabel = new JLabel(" ");
        profileStatusLabel.setFont(LunenTheme.FONT_SMALL_BOLD);
        profileStatusLabel.setPreferredSize(new Dimension(10, 22));
        addRow(infoCard, profileStatusLabel, r++, 0, 10);

        JButton saveProfileBtn = LunenComponents.createPrimaryButton("Bilgileri Güncelle");
        saveProfileBtn.addActionListener(e -> handleProfileSave());
        addRow(infoCard, saveProfileBtn, r++, 0, 0);

        // Sağ Kart: Şifre Değiştirme (Mevcut Şifre Doğrulamalı)
        JPanel passCard = LunenComponents.createCardPanel(new GridBagLayout(), 24);
        int p = 0;

        JLabel h2 = new JLabel("Şifre Değiştir");
        h2.setFont(LunenTheme.FONT_H2);
        h2.setForeground(LunenTheme.TEXT_PRIMARY);
        addRow(passCard, h2, p++, 0, 14);

        addRow(passCard, createLabel("Mevcut Şifre *"), p++, 0, 5);
        currentPassField = createPassInput("Mevcut şifreniz");
        addRow(passCard, currentPassField, p++, 0, 12);

        addRow(passCard, createLabel("Yeni Şifre *"), p++, 0, 5);
        newPassField = createPassInput("En az 6 karakter");
        addRow(passCard, newPassField, p++, 0, 12);

        addRow(passCard, createLabel("Yeni Şifre Tekrar *"), p++, 0, 5);
        confirmPassField = createPassInput("Yeni şifreyi tekrar girin");
        addRow(passCard, confirmPassField, p++, 0, 10);

        passStatusLabel = new JLabel(" ");
        passStatusLabel.setFont(LunenTheme.FONT_SMALL_BOLD);
        passStatusLabel.setPreferredSize(new Dimension(10, 22));
        addRow(passCard, passStatusLabel, p++, 0, 10);

        JButton savePassBtn = LunenComponents.createPrimaryButton("Şifreyi Güncelle");
        savePassBtn.addActionListener(e -> handlePasswordChange());
        addRow(passCard, savePassBtn, p++, 0, 0);

        return new ResponsiveSplitPanel(infoCard, passCard, 0.52, 0.48, 820, 20);
    }

    private void loadProfileFields() {
        User u = SessionManager.getInstance().getCurrentUser();
        if (u == null) return;
        profileNameField.setText(u.getFullName() != null ? u.getFullName() : "");
        profileEmailField.setText(u.getEmail() != null ? u.getEmail() : "");
        profilePhoneField.setText(u.getPhone() != null ? u.getPhone() : "");
        profileAddressField.setText(u.getAddress() != null ? u.getAddress() : "");
        profileStatusLabel.setText(" ");
        passStatusLabel.setText(" ");
    }

    private void handleProfileSave() {
        User u = SessionManager.getInstance().getCurrentUser();
        if (u == null) return;
        profileStatusLabel.setText(" ");
        try {
            userDAO.updateProfile(
                    u.getId(),
                    profileNameField.getText().trim(),
                    profilePhoneField.getText().trim(),
                    profileAddressField.getText().trim()
            );
            profileStatusLabel.setForeground(LunenTheme.SUCCESS);
            profileStatusLabel.setText("Profil bilgileriniz güncellendi.");
            if (onProfileNameUpdated != null) {
                onProfileNameUpdated.accept(u.getFullName());
            }
        } catch (IllegalArgumentException ex) {
            profileStatusLabel.setForeground(LunenTheme.DANGER);
            profileStatusLabel.setText(ex.getMessage());
        } catch (Exception ex) {
            profileStatusLabel.setForeground(LunenTheme.DANGER);
            profileStatusLabel.setText("Profil güncellenemedi.");
        }
    }

    private void handlePasswordChange() {
        User u = SessionManager.getInstance().getCurrentUser();
        if (u == null) return;
        passStatusLabel.setText(" ");

        String cur = new String(currentPassField.getPassword());
        String next = new String(newPassField.getPassword());
        String conf = new String(confirmPassField.getPassword());

        if (!next.equals(conf)) {
            passStatusLabel.setForeground(LunenTheme.DANGER);
            passStatusLabel.setText("Yeni şifreler birbiriyle eşleşmiyor.");
            return;
        }
        try {
            userDAO.changePassword(u.getId(), cur, next);
            currentPassField.setText("");
            newPassField.setText("");
            confirmPassField.setText("");
            passStatusLabel.setForeground(LunenTheme.SUCCESS);
            passStatusLabel.setText("Şifreniz başarıyla değiştirildi.");
        } catch (IllegalArgumentException ex) {
            passStatusLabel.setForeground(LunenTheme.DANGER);
            passStatusLabel.setText(ex.getMessage());
        } catch (Exception ex) {
            passStatusLabel.setForeground(LunenTheme.DANGER);
            passStatusLabel.setText("Şifre güncellenemedi.");
        }
    }

    // =========================================================================
    // SEKME 2: KAYITLI ADRESLERİM
    // =========================================================================
    private JPanel buildAddressesTab() {
        JPanel panel = new JPanel(new BorderLayout(0, 14));
        panel.setOpaque(false);

        JPanel head = new JPanel(new BorderLayout());
        head.setOpaque(false);
        JLabel title = new JLabel("Kayıtlı Adreslerim");
        title.setFont(LunenTheme.FONT_H2);
        title.setForeground(LunenTheme.TEXT_PRIMARY);

        JButton addBtn = LunenComponents.createPrimaryButton("+ Yeni Adres Ekle");
        addBtn.addActionListener(e -> {
        if (onRequestNewAddress != null) onRequestNewAddress.run();
    });

        head.add(title, BorderLayout.WEST);
        head.add(addBtn, BorderLayout.EAST);

        addressesGrid = new ResponsiveWrapPanel(FlowLayout.LEFT, 16, 16);

        panel.add(head, BorderLayout.NORTH);
        panel.add(addressesGrid, BorderLayout.CENTER);
        return panel;
    }

    public void refreshAddresses() {
        addressesGrid.removeAll();
        User u = SessionManager.getInstance().getCurrentUser();
        if (u == null) return;

        List<UserAddress> list = addressDAO.getAddressesByUserId(u.getId());
        if (list.isEmpty()) {
            JPanel empty = LunenComponents.createCardPanel(new BorderLayout(), 24);
            empty.setPreferredSize(new Dimension(420, 96));
            JLabel lbl = new JLabel("Henüz kayıtlı adresiniz yok. '+ Yeni Adres Ekle' butonuyla ekleyebilirsiniz.");
            lbl.setFont(LunenTheme.FONT_BODY);
            lbl.setForeground(LunenTheme.TEXT_SECONDARY);
            empty.add(lbl, BorderLayout.CENTER);
            addressesGrid.add(empty);
        } else {
            for (UserAddress addr : list) {
                addressesGrid.add(createAddressCard(addr));
            }
        }
        addressesGrid.revalidate();
        addressesGrid.repaint();
    }

    private JPanel createAddressCard(UserAddress addr) {
        JPanel card = LunenComponents.createCardPanel(new BorderLayout(0, 10), 18);
        card.setPreferredSize(new Dimension(350, 200));

        JPanel top = new JPanel(new BorderLayout(8, 0));
        top.setOpaque(false);
        JLabel title = new JLabel(addr.getTitle());
        title.setFont(LunenTheme.FONT_H3);
        title.setForeground(LunenTheme.TEXT_PRIMARY);
        top.add(title, BorderLayout.WEST);

        if (addr.isDefaultAddress()) {
            JLabel defBadge = new JLabel("Varsayılan");
            defBadge.setFont(new java.awt.Font("Segoe UI", java.awt.Font.BOLD, 10));
            defBadge.setForeground(LunenTheme.SUCCESS);
            defBadge.setBackground(LunenTheme.SUCCESS_SOFT);
            defBadge.setOpaque(true);
            defBadge.setBorder(BorderFactory.createEmptyBorder(3, 8, 3, 8));
            top.add(defBadge, BorderLayout.EAST);
        }

        JLabel body = new JLabel(
                "<html><body style='width:290px'><b>" + escapeHtml(addr.getRecipientFullName()) + "</b><br>"
                        + escapeHtml(addr.getPhone()) + " · " + escapeHtml(addr.getEmail()) + "<br><br>"
                        + escapeHtml(addr.getFormattedAddress()) + "</body></html>"
        );
        body.setFont(LunenTheme.FONT_SMALL);
        body.setForeground(LunenTheme.TEXT_SECONDARY);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        actions.setOpaque(false);

       if (!addr.isDefaultAddress()) {
            JButton defBtn = createSmallTextBtn("Varsayılan Yap", LunenTheme.ACCENT);
            defBtn.addActionListener(e -> {
                addressDAO.setDefaultAddress(addr.getUserId(), addr.getId());
                refreshAddresses();
            });
            actions.add(defBtn);
        }

        JButton editBtn = createSmallTextBtn("Düzenle", LunenTheme.TEXT_PRIMARY);
editBtn.addActionListener(e -> {
    if (onRequestEditAddress != null) onRequestEditAddress.accept(addr);
});
        JButton delBtn = createSmallTextBtn("Sil", LunenTheme.DANGER);
        delBtn.addActionListener(e -> {
            int res = JOptionPane.showConfirmDialog(this,
                    "\"" + addr.getTitle() + "\" adresini silmek istiyor musunuz?",
                    "Adresi Sil", JOptionPane.YES_NO_OPTION);
            if (res == JOptionPane.YES_OPTION) {
                addressDAO.deleteAddress(addr.getUserId(), addr.getId());
                refreshAddresses();
            }
        });

        actions.add(editBtn);
        actions.add(delBtn);

        card.add(top, BorderLayout.NORTH);
        card.add(body, BorderLayout.CENTER);
        card.add(actions, BorderLayout.SOUTH);
        return card;
    }

    // =========================================================================
    // SEKME 3: FAVORİLERİM
    // =========================================================================
    private JPanel buildFavoritesTab() {
        JPanel panel = new JPanel(new BorderLayout(0, 14));
        panel.setOpaque(false);

        JLabel title = new JLabel("Favori Ürünlerim");
        title.setFont(LunenTheme.FONT_H2);
        title.setForeground(LunenTheme.TEXT_PRIMARY);

        favoritesGrid = new ResponsiveWrapPanel(FlowLayout.LEFT, 16, 16);

        panel.add(title, BorderLayout.NORTH);
        panel.add(favoritesGrid, BorderLayout.CENTER);
        return panel;
    }

    public void refreshFavorites() {
        favoritesGrid.removeAll();
        User u = SessionManager.getInstance().getCurrentUser();
        if (u == null) return;

        List<Product> favs = favoriteDAO.getFavoriteProducts(u.getId());
        if (favs.isEmpty()) {
            JPanel empty = LunenComponents.createCardPanel(new BorderLayout(), 24);
            empty.setPreferredSize(new Dimension(420, 96));
            JLabel lbl = new JLabel("Henüz favorilerinize eklediğiniz bir ürün yok.");
            lbl.setFont(LunenTheme.FONT_BODY);
            lbl.setForeground(LunenTheme.TEXT_SECONDARY);
            empty.add(lbl, BorderLayout.CENTER);
            favoritesGrid.add(empty);
        } else {
            for (Product p : favs) {
                LunenProductCard card = new LunenProductCard(
                        p,
                        true,
                        null,
                        clicked -> {
                            if (onProductClick != null) onProductClick.accept(clicked);
                        },
                        (product, nowFav) -> {
                            if (!nowFav) {
                                favoriteDAO.removeFavorite(u.getId(), product.getId());
                                refreshFavorites();
                            }
                        }
                );
                favoritesGrid.add(card);
            }
        }
        favoritesGrid.revalidate();
        favoritesGrid.repaint();
    }

    // =========================================================================
    // SEKME 4: SİPARİŞLERİM (Zaman Çizelgesi + İptal Kuralı)
    // =========================================================================
    private JPanel buildOrdersTab() {
        JPanel panel = new JPanel(new BorderLayout(0, 14));
        panel.setOpaque(false);

        JLabel title = new JLabel("Siparişlerim");
        title.setFont(LunenTheme.FONT_H2);
        title.setForeground(LunenTheme.TEXT_PRIMARY);

        ordersListHost = new JPanel(new GridBagLayout());
        ordersListHost.setOpaque(false);

        JPanel topAligned = new JPanel(new BorderLayout());
        topAligned.setOpaque(false);
        topAligned.add(ordersListHost, BorderLayout.NORTH);

        panel.add(title, BorderLayout.NORTH);
        panel.add(topAligned, BorderLayout.CENTER);
        return panel;
    }

    public void refreshOrders() {
        ordersListHost.removeAll();
        User u = SessionManager.getInstance().getCurrentUser();
        if (u == null) return;

        if (ordersBridge == null) {
            JPanel infoCard = LunenComponents.createCardPanel(new BorderLayout(), 24);
            JLabel lbl = new JLabel("Sipariş geçmişi ve canlı durum zaman çizelgesi OrderDAO bağlandığında burada listelenecektir.");
            lbl.setFont(LunenTheme.FONT_BODY);
            lbl.setForeground(LunenTheme.TEXT_SECONDARY);
            infoCard.add(lbl, BorderLayout.CENTER);
            addRow(ordersListHost, infoCard, 0, 0, 0);
        } else {
            List<Order> orders = ordersBridge.getOrdersForUser(u.getId());
            if (orders == null || orders.isEmpty()) {
                JPanel emptyCard = LunenComponents.createCardPanel(new BorderLayout(), 24);
                JLabel lbl = new JLabel("Henüz oluşturulmuş bir siparişiniz bulunmuyor.");
                lbl.setFont(LunenTheme.FONT_BODY);
                lbl.setForeground(LunenTheme.TEXT_SECONDARY);
                emptyCard.add(lbl, BorderLayout.CENTER);
                addRow(ordersListHost, emptyCard, 0, 0, 0);
            } else {
                for (int i = 0; i < orders.size(); i++) {
                    addRow(ordersListHost, createOrderCard(orders.get(i)), i, 0, 16);
                }
            }
        }
        ordersListHost.revalidate();
        ordersListHost.repaint();
    }

    private JPanel createOrderCard(Order order) {
        JPanel card = LunenComponents.createCardPanel(new BorderLayout(0, 12), 20);

        // Üst Satır: Sipariş No + Tarih + Durum Rozeti
        JPanel top = new JPanel(new BorderLayout(10, 0));
        top.setOpaque(false);
        JLabel num = new JLabel("Sipariş #" + order.getId() + "  ·  " + (order.getCreatedAt() != null ? order.getCreatedAt() : ""));
        num.setFont(LunenTheme.FONT_H3);
        num.setForeground(LunenTheme.TEXT_PRIMARY);
        top.add(num, BorderLayout.WEST);
        top.add(LunenComponents.createStatusBadge(order.getStatus()), BorderLayout.EAST);

        // Orta: Kalemler + Adres + Sipariş Notu + Durum Geçmişi
        JPanel body = new JPanel();
        body.setOpaque(false);
        body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));

        for (OrderItem item : order.getItems()) {
            String bundleTag = (item.getBundleName() != null && !item.getBundleName().isBlank())
                    ? "[" + item.getBundleName() + "] " : "";
            JLabel line = new JLabel(bundleTag + item.getProductName() + " (" + item.getVariantName() + ") × "
                    + item.getQuantity() + " — " + LunenTheme.formatPrice(item.getLineTotal()));
            line.setFont(LunenTheme.FONT_BODY);
            line.setForeground(LunenTheme.TEXT_PRIMARY);
            line.setAlignmentX(LEFT_ALIGNMENT);
            body.add(line);
            body.add(Box.createVerticalStrut(4));
        }

        body.add(Box.createVerticalStrut(6));
        JLabel addrLbl = new JLabel("Teslimat (" + (order.getShippingAddressTitle() != null ? order.getShippingAddressTitle() : "Adres")
                + "): " + order.getShippingAddress());
        addrLbl.setFont(LunenTheme.FONT_SMALL);
        addrLbl.setForeground(LunenTheme.TEXT_SECONDARY);
        addrLbl.setAlignmentX(LEFT_ALIGNMENT);
        body.add(addrLbl);

        if (order.getOrderNote() != null && !order.getOrderNote().isBlank()) {
            JLabel noteLbl = new JLabel("Sipariş Notu: " + order.getOrderNote());
            noteLbl.setFont(LunenTheme.FONT_SMALL);
            noteLbl.setForeground(LunenTheme.TEXT_SECONDARY);
            noteLbl.setAlignmentX(LEFT_ALIGNMENT);
            body.add(Box.createVerticalStrut(3));
            body.add(noteLbl);
        }

        if (addressUpdatedOrderId != null && addressUpdatedOrderId == order.getId()
                && addressUpdatedMessage != null && !addressUpdatedMessage.isBlank()) {
            body.add(Box.createVerticalStrut(8));
            JPanel okBanner = new JPanel(new BorderLayout());
            okBanner.setOpaque(true);
            okBanner.setBackground(LunenTheme.SUCCESS_SOFT);
            okBanner.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(LunenTheme.SUCCESS, 1, true),
                    BorderFactory.createEmptyBorder(7, 12, 7, 12)
            ));
            okBanner.setAlignmentX(LEFT_ALIGNMENT);
            JLabel okLbl = new JLabel(addressUpdatedMessage);
            okLbl.setFont(LunenTheme.FONT_SMALL_BOLD);
            okLbl.setForeground(LunenTheme.SUCCESS);
            okBanner.add(okLbl, BorderLayout.CENTER);
            body.add(okBanner);
        }

        List<OrderStatusHistory> history = ordersBridge.getStatusHistory(order.getId());
        if (history != null && !history.isEmpty()) {
            body.add(Box.createVerticalStrut(10));
            JLabel histHead = new JLabel("Durum Zaman Çizelgesi:");
            histHead.setFont(LunenTheme.FONT_SMALL_BOLD);
            histHead.setForeground(LunenTheme.TEXT_PRIMARY);
            histHead.setAlignmentX(LEFT_ALIGNMENT);
            body.add(histHead);
            for (OrderStatusHistory h : history) {
                String statusName = OrderStatus.fromString(h.getNewStatus()).getDisplayName();
                String actor = (h.getChangedByName() != null && !h.getChangedByName().isBlank())
                        ? " · " + h.getChangedByName()
                        : "";
                JLabel hLine = new JLabel("• " + statusName + " (" + h.getChangedAt() + actor + ")");
                hLine.setFont(LunenTheme.FONT_SMALL);
                hLine.setForeground(LunenTheme.TEXT_MUTED);
                hLine.setAlignmentX(LEFT_ALIGNMENT);
                body.add(hLine);
            }
        }

        boolean canChangeAddress = order.getStatus() == OrderStatus.CREATED
                || order.getStatus() == OrderStatus.APPROVED
                || order.getStatus() == OrderStatus.PREPARING;

        if (canChangeAddress && inlineAddressOrderId != null && inlineAddressOrderId == order.getId()) {
            body.add(Box.createVerticalStrut(12));
            body.add(buildInlineAddressEditor(order));
        }

        // Alt Satır: Ödeme + Toplam + Kargo Öncesi Adres Değiştirme + CREATED/APPROVED İptal Butonu
        JPanel bottom = new JPanel(new BorderLayout(12, 0));
        bottom.setOpaque(false);
        bottom.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, LunenTheme.BORDER),
                BorderFactory.createEmptyBorder(10, 0, 0, 0)
        ));

        String shippingText = order.getShippingFee() == 0 ? "Ücretsiz Kargo" : ("Kargo: " + LunenTheme.formatPrice(order.getShippingFee()));
        JLabel totalsLbl = new JLabel(order.getPaymentMethod() + " · " + shippingText + " · Toplam: " + LunenTheme.formatPrice(order.getTotalAmount()));
        totalsLbl.setFont(LunenTheme.FONT_BODY_BOLD);
        totalsLbl.setForeground(LunenTheme.PRIMARY);
        bottom.add(totalsLbl, BorderLayout.WEST);

        boolean canCancel = order.getStatus() == OrderStatus.CREATED || order.getStatus() == OrderStatus.APPROVED;
        if (canChangeAddress || canCancel) {
            JPanel rightActions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
            rightActions.setOpaque(false);

            if (canChangeAddress) {
                boolean editorOpen = inlineAddressOrderId != null && inlineAddressOrderId == order.getId();
                JButton changeAddrBtn = LunenComponents.createSecondaryButton("Adresi Değiştir");
                changeAddrBtn.addActionListener(e -> {
                    addressUpdatedOrderId = null;
                    addressUpdatedMessage = null;
                    preselectedAddressId = null;
                    inlineAddressOrderId = editorOpen ? null : order.getId();
                    refreshOrders();
                    tabHost.revalidate();
                    page.revalidate();
                    page.repaint();
                });
                rightActions.add(changeAddrBtn);
            }

            if (canCancel) {
                JButton cancelBtn = LunenComponents.createDangerButton("Siparişi İptal Et");
                cancelBtn.addActionListener(e -> {
                    int res = JOptionPane.showConfirmDialog(this,
                            "Sipariş #" + order.getId() + " iptal edilsin mi? Ürün stokları iade edilecektir.",
                            "Sipariş İptali", JOptionPane.YES_NO_OPTION);
                    if (res == JOptionPane.YES_OPTION) {
                        try {
                            inlineAddressOrderId = null;
                            addressUpdatedOrderId = null;
                            ordersBridge.cancelOrder(order);
                            refreshOrders();
                            refreshNotifications();
                        } catch (Exception ex) {
                            JOptionPane.showMessageDialog(this,
                                    ex.getMessage() != null ? ex.getMessage() : "Sipariş iptal edilemedi.",
                                    "İptal Hatası", JOptionPane.WARNING_MESSAGE);
                        }
                    }
                });
                rightActions.add(cancelBtn);
            }

            bottom.add(rightActions, BorderLayout.EAST);
        }

        card.add(top, BorderLayout.NORTH);
        card.add(body, BorderLayout.CENTER);
        card.add(bottom, BorderLayout.SOUTH);
        return card;
    }

    private JPanel buildInlineAddressEditor(Order order) {
        JPanel box = new JPanel();
        box.setOpaque(true);
        box.setBackground(LunenTheme.BG_SUBTLE);
        box.setLayout(new BoxLayout(box, BoxLayout.Y_AXIS));
        box.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(LunenTheme.BORDER_STRONG, 1, true),
                BorderFactory.createEmptyBorder(12, 14, 12, 14)
        ));
        box.setAlignmentX(LEFT_ALIGNMENT);

        JLabel headLbl = new JLabel("Teslimat Adresini Güncelle (Kargo Öncesi)");
        headLbl.setFont(LunenTheme.FONT_SMALL_BOLD);
        headLbl.setForeground(LunenTheme.TEXT_PRIMARY);
        headLbl.setAlignmentX(LEFT_ALIGNMENT);
        box.add(headLbl);
        box.add(Box.createVerticalStrut(8));

        User currentUser = SessionManager.getInstance().getCurrentUser();
        List<UserAddress> addresses = currentUser != null
                ? addressDAO.getAddressesByUserId(currentUser.getId())
                : List.of();

        DefaultComboBoxModel<UserAddress> comboModel = new DefaultComboBoxModel<>();
        UserAddress toSelect = null;
        for (UserAddress addr : addresses) {
            comboModel.addElement(addr);
            if (preselectedAddressId != null && preselectedAddressId == addr.getId()) {
                toSelect = addr;
            } else if (toSelect == null && order.getShippingAddress() != null
                    && order.getShippingAddress().trim().equalsIgnoreCase(addr.getFormattedAddress().trim())) {
                toSelect = addr;
            } else if (toSelect == null && addr.isDefaultAddress()) {
                toSelect = addr;
            }
        }
        if (toSelect == null && comboModel.getSize() > 0) {
            toSelect = comboModel.getElementAt(0);
        }

        JComboBox<UserAddress> addressCombo = new JComboBox<>(comboModel);
        addressCombo.setFont(LunenTheme.FONT_BODY);
        addressCombo.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
        addressCombo.setAlignmentX(LEFT_ALIGNMENT);
        if (toSelect != null) {
            addressCombo.setSelectedItem(toSelect);
        }

        JLabel previewLbl = new JLabel();
        previewLbl.setFont(LunenTheme.FONT_SMALL);
        previewLbl.setForeground(LunenTheme.TEXT_SECONDARY);
        previewLbl.setAlignmentX(LEFT_ALIGNMENT);

        Runnable updatePreview = () -> {
            UserAddress sel = (UserAddress) addressCombo.getSelectedItem();
            if (sel == null) {
                previewLbl.setText("Kayıtlı adresiniz bulunmuyor. 'Yeni Adres Ekle' kısayolunu kullanarak adres ekleyebilirsiniz.");
            } else {
                previewLbl.setText("Seçili Adres: [" + sel.getTitle() + "] " + sel.getFormattedAddress());
            }
        };
        addressCombo.addActionListener(e -> updatePreview.run());
        updatePreview.run();

        if (!addresses.isEmpty()) {
            box.add(addressCombo);
            box.add(Box.createVerticalStrut(6));
        }
        box.add(previewLbl);

        JLabel errorLbl = new JLabel(" ");
        errorLbl.setFont(LunenTheme.FONT_SMALL_BOLD);
        errorLbl.setForeground(LunenTheme.DANGER);
        errorLbl.setAlignmentX(LEFT_ALIGNMENT);
        errorLbl.setVisible(false);
        box.add(Box.createVerticalStrut(6));
        box.add(errorLbl);

        ResponsiveWrapPanel btnRow = new ResponsiveWrapPanel(FlowLayout.LEFT, 8, 6);
        btnRow.setOpaque(false);
        btnRow.setAlignmentX(LEFT_ALIGNMENT);

        JButton updateBtn = LunenComponents.createPrimaryButton("Adresi Güncelle");
        updateBtn.setEnabled(!addresses.isEmpty());
        updateBtn.addActionListener(e -> {
            UserAddress chosen = (UserAddress) addressCombo.getSelectedItem();
            if (chosen == null) {
                errorLbl.setText("Lütfen geçerli bir teslimat adresi seçin.");
                errorLbl.setVisible(true);
                box.revalidate();
                return;
            }
            try {
                ordersBridge.updateShippingAddress(order, chosen);
                inlineAddressOrderId = null;
                preselectedAddressId = null;
                addressUpdatedOrderId = order.getId();
                addressUpdatedMessage = "✓ Teslimat adresi [" + chosen.getTitle()
                        + "] olarak güncellendi ve operasyon yetkililerine bildirildi.";
                refreshOrders();
                tabHost.revalidate();
                page.revalidate();
                page.repaint();
            } catch (Exception ex) {
                errorLbl.setText(ex.getMessage() != null ? ex.getMessage() : "Teslimat adresi güncellenemedi.");
                errorLbl.setVisible(true);
                box.revalidate();
                ordersListHost.revalidate();
                page.revalidate();
            }
        });

        JButton newAddrBtn = LunenComponents.createSecondaryButton("Yeni Adres Ekle");
        newAddrBtn.addActionListener(e -> {
            inlineAddressOrderId = order.getId();
            if (onRequestNewAddress != null) {
                onRequestNewAddress.run();
            }
        });

        JButton cancelInlineBtn = LunenComponents.createSecondaryButton("Vazgeç");
        cancelInlineBtn.addActionListener(e -> {
            inlineAddressOrderId = null;
            preselectedAddressId = null;
            refreshOrders();
            tabHost.revalidate();
            page.revalidate();
            page.repaint();
        });

        btnRow.add(updateBtn);
        btnRow.add(newAddrBtn);
        btnRow.add(cancelInlineBtn);

        box.add(Box.createVerticalStrut(6));
        box.add(btnRow);
        return box;
    }

    // =========================================================================
    // SEKME 5: BİLDİRİMLERİM (NotificationDAO / Observer Çıktıları)
    // =========================================================================
    private JPanel buildNotificationsTab() {
        JPanel panel = new JPanel(new BorderLayout(0, 14));
        panel.setOpaque(false);

        JLabel title = new JLabel("Bildirimlerim");
        title.setFont(LunenTheme.FONT_H2);
        title.setForeground(LunenTheme.TEXT_PRIMARY);

        notificationsListHost = new JPanel(new GridBagLayout());
        notificationsListHost.setOpaque(false);

        JPanel topAligned = new JPanel(new BorderLayout());
        topAligned.setOpaque(false);
        topAligned.add(notificationsListHost, BorderLayout.NORTH);

        panel.add(title, BorderLayout.NORTH);
        panel.add(topAligned, BorderLayout.CENTER);
        return panel;
    }

    public void refreshNotifications() {
        if (notificationsListHost == null) return;
        notificationsListHost.removeAll();
        User u = SessionManager.getInstance().getCurrentUser();
        if (u == null || u.isGuest()) return;

        List<Notification> list = notificationsBridge != null
                ? notificationsBridge.getNotificationsForUser(u.getId())
                : null;

        if (list == null || list.isEmpty()) {
            JPanel emptyCard = LunenComponents.createCardPanel(new BorderLayout(), 24);
            JLabel lbl = new JLabel("Henüz hesabınıza ait bir sipariş bildirimi bulunmuyor.");
            lbl.setFont(LunenTheme.FONT_BODY);
            lbl.setForeground(LunenTheme.TEXT_SECONDARY);
            emptyCard.add(lbl, BorderLayout.CENTER);
            addRow(notificationsListHost, emptyCard, 0, 0, 0);
        } else {
            for (int i = 0; i < list.size(); i++) {
                Notification n = list.get(i);
                JPanel card = LunenComponents.createCardPanel(new BorderLayout(0, 6), 18);

                JPanel top = new JPanel(new BorderLayout(8, 0));
                top.setOpaque(false);
                JLabel badge = new JLabel("Sipariş #" + n.getOrderId());
                badge.setFont(LunenTheme.FONT_SMALL_BOLD);
                badge.setForeground(LunenTheme.ACCENT);

                JLabel dateLbl = new JLabel(n.getCreatedAt() != null ? n.getCreatedAt() : "");
                dateLbl.setFont(LunenTheme.FONT_SMALL);
                dateLbl.setForeground(LunenTheme.TEXT_MUTED);

                top.add(badge, BorderLayout.WEST);
                top.add(dateLbl, BorderLayout.EAST);

                JLabel msgLbl = new JLabel("<html><body style='width:680px'>" + escapeHtml(n.getMessage()) + "</body></html>");
                msgLbl.setFont(LunenTheme.FONT_BODY);
                msgLbl.setForeground(LunenTheme.TEXT_PRIMARY);

                card.add(top, BorderLayout.NORTH);
                card.add(msgLbl, BorderLayout.CENTER);
                addRow(notificationsListHost, card, i, 0, 12);
            }
        }
        notificationsListHost.revalidate();
        notificationsListHost.repaint();
    }

    private JButton createSmallTextBtn(String text, Color color) {
        JButton btn = new JButton(text);
        btn.setFont(LunenTheme.FONT_SMALL_BOLD);
        btn.setForeground(color);
        btn.setContentAreaFilled(false);
        btn.setBorderPainted(false);
        btn.setFocusPainted(false);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return btn;
    }

    private JTextField createInput(String placeholder) {
        JTextField f = LunenComponents.createTextField(placeholder);
        f.setPreferredSize(new Dimension(100, 38));
        f.setMinimumSize(new Dimension(80, 38));
        return f;
    }

    private JPasswordField createPassInput(String placeholder) {
        JPasswordField f = LunenComponents.createPasswordField(placeholder);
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

    private static String escapeHtml(String s) {
        return s == null ? "" : s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    public LunenFooter getFooter() { return footer; }
    public String getCurrentTabKey() { return currentTabKey; }
    public void onNewAddressSavedForAccount(UserAddress savedAddr) {
        if (TAB_ORDERS.equals(currentTabKey) && inlineAddressOrderId != null) {
            preselectedAddressId = savedAddr != null ? savedAddr.getId() : null;
            selectTab(TAB_ORDERS);
        } else {
            selectTab(TAB_ADDRESSES);
        }
    }
    public void setOrdersBridge(OrdersBridge ordersBridge) { this.ordersBridge = ordersBridge; }
    public void setNotificationsBridge(NotificationsBridge notificationsBridge) { this.notificationsBridge = notificationsBridge; }
    public void setOnBack(Runnable onBack) { this.onBack = onBack; }
    public void setOnLogout(Runnable onLogout) { this.onLogout = onLogout; }
    public void setOnProductClick(Consumer<Product> onProductClick) { this.onProductClick = onProductClick; }
    public void setOnProfileNameUpdated(Consumer<String> onProfileNameUpdated) { this.onProfileNameUpdated = onProfileNameUpdated; }
    public void setOnRequestNewAddress(Runnable onRequestNewAddress) { this.onRequestNewAddress = onRequestNewAddress; }
    public void setOnRequestEditAddress(Consumer<UserAddress> onRequestEditAddress) { this.onRequestEditAddress = onRequestEditAddress; }

    private static class ActiveOnlyCardLayout extends CardLayout {
        @Override
        public Dimension preferredLayoutSize(Container parent) {
            synchronized (parent.getTreeLock()) {
                Insets insets = parent.getInsets();
                for (int i = 0; i < parent.getComponentCount(); i++) {
                    Component c = parent.getComponent(i);
                    if (c.isVisible()) {
                        int availW = Math.max(240, parent.getWidth() - insets.left - insets.right);
                        if (c.getWidth() != availW || c.getHeight() <= 0) {
                            c.setSize(availW, Math.max(1, c.getHeight()));
                        }
                        Dimension d = c.getPreferredSize();
                        return new Dimension(
                                d.width + insets.left + insets.right,
                                d.height + insets.top + insets.bottom
                        );
                    }
                }
                return super.preferredLayoutSize(parent);
            }
        }
    }
}