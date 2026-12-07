package com.lunen;

import com.lunen.dao.AddressDAO;
import com.lunen.dao.CartDAO;
import com.lunen.dao.FavoriteDAO;
import com.lunen.dao.ReviewDAO;
import com.lunen.dao.UserDAO;
import com.lunen.db.DatabaseInitializer;
import com.lunen.model.Category;
import com.lunen.model.Product;
import com.lunen.model.ProductOption;
import com.lunen.model.ProductOptionValue;
import com.lunen.model.ProductVariant;
import com.lunen.model.User;
import com.lunen.security.SessionManager;
import com.lunen.ui.auth.LoginFrame;
import com.lunen.ui.customer.AccountPanel;
import com.lunen.ui.customer.AddressFormPanel;
import com.lunen.ui.customer.CartPanel;
import com.lunen.ui.customer.CheckoutPanel;
import com.lunen.ui.customer.ProductDetailPanel;
import com.lunen.ui.theme.LunenCategoryStrip;
import com.lunen.ui.theme.LunenComponents;
import com.lunen.ui.theme.LunenFooter;
import com.lunen.ui.theme.LunenHeader;
import com.lunen.ui.theme.LunenHeroBanner;
import com.lunen.ui.theme.LunenProductCard;
import com.lunen.ui.theme.LunenProductShelf;
import com.lunen.ui.theme.LunenTheme;

import javax.swing.JFrame;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Dimension;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

public class Main {

    public static void main(String[] args) {
        LunenTheme.apply();
        DatabaseInitializer.initialize();
        SwingUtilities.invokeLater(Main::openLogin);
    }

    private static void openLogin() {
        LoginFrame loginFrame = new LoginFrame(user -> {
            if (user.canAccessAdminPanel()) {
                JOptionPane.showMessageDialog(
                        null,
                        "Yönetici girişi başarılı: " + user.getFullName()
                                + "\n(Taraf B AdminMainFrame eklediğinde doğrudan admin paneline yönlenecek.)",
                        "LUNEN — Yönetici Oturumu",
                        JOptionPane.INFORMATION_MESSAGE
                );
                SessionManager.getInstance().logout();
                openLogin();
            } else {
                openCustomerShell(user);
            }
        });
        loginFrame.setVisible(true);
    }

    /**
     * Taraf A'nın tüm ekranlarını tek pencere (CardLayout) içinde gerçek SQLite veritabanıyla çalıştıran kabuk.
     * Perşembe günü Taraf B'nin CategoryDAO / ProductDAO / OrderDAO sınıfları geldiğinde
     * bu kabuğun yerini gerçek CustomerMainFrame alacaktır.
     */
    private static void openCustomerShell(User user) {
        UserDAO userDAO = new UserDAO();
        CartDAO cartDAO = new CartDAO();
        AddressDAO addressDAO = new AddressDAO();
        FavoriteDAO favoriteDAO = new FavoriteDAO();
        ReviewDAO reviewDAO = new ReviewDAO();

        JFrame frame = new JFrame("LUNEN — Müşteri Uygulaması");
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.setMinimumSize(new Dimension(820, 620));
        frame.setSize(1280, 820);
        frame.setLocationRelativeTo(null);
        frame.setLayout(new BorderLayout());

        CardLayout pageCards = new CardLayout();
        JPanel pageHost = new JPanel(pageCards);

        // 1. Ortak Header
        LunenHeader header = new LunenHeader();
        header.setUserTooltip(user.getFullName());
        header.setCartCount(cartDAO.getTotalItemCount(user.getId()));
        header.setCategories(demoCategories());
        header.setBrands(List.of(
                "8BitDo", "AMD", "ASUS", "Corsair", "G.Skill",
                "Kingston", "Lian Li", "LUNEN", "MSI", "NVIDIA",
                "NZXT", "Samsung", "Wraith"
        ));

        // 2. Ekran Panelleri
        ProductDetailPanel detailPanel = new ProductDetailPanel(cartDAO, favoriteDAO, reviewDAO);
        CartPanel cartPanel = new CartPanel(cartDAO, addressDAO);
        AddressFormPanel addressFormPanel = new AddressFormPanel(addressDAO);
        CheckoutPanel checkoutPanel = new CheckoutPanel();
        AccountPanel accountPanel = new AccountPanel(userDAO, addressDAO, favoriteDAO);

        final String[] addressReturnTarget = {"CART"};

        // 3. Ortak Navigasyon Aksiyonları
        Runnable showHome = () -> {
            header.setCartCount(cartDAO.getTotalItemCount(user.getId()));
            pageCards.show(pageHost, "HOME");
        };

        Runnable showCart = () -> {
            cartPanel.refreshData();
            pageCards.show(pageHost, "CART");
        };

        Runnable showAccount = () -> {
            accountPanel.refreshAll();
            pageCards.show(pageHost, "ACCOUNT");
        };

        Runnable showPcBuilder = () -> JOptionPane.showMessageDialog(
                frame,
                "Kendi PC'ni Topla ekranı (CustomPCPanel) sıradaki adımda tek pencereye eklenecek.",
                "LUNEN — PC Toplama",
                JOptionPane.INFORMATION_MESSAGE
        );

        Runnable showContact = () -> JOptionPane.showMessageDialog(
                frame,
                "LUNEN Destek Merkezi\nE-posta: destek@lunen.com\nTelefon: 0 (288) 000 00 00\nKonum: Kırklareli, Türkiye",
                "İletişim",
                JOptionPane.INFORMATION_MESSAGE
        );

        Consumer<Product> openProductDetail = product -> {
            detailPanel.loadProduct(product, demoOptionsFor(product.getId()), demoVariantsFor(product.getId()));
            pageCards.show(pageHost, "DETAIL");
        };

        // 4. Ana Sayfa
        LunenFooter homeFooter = new LunenFooter();
        JPanel homeView = buildHomeView(user, favoriteDAO, reviewDAO, openProductDetail, showPcBuilder, homeFooter);

        // 5. Header Bağlantıları
        header.setOnHomeClick(showHome);
        header.setOnCartClick(showCart);
        header.setOnProfileClick(showAccount);
        header.setOnPcBuilderClick(showPcBuilder);
        header.setOnContactClick(showContact);
        header.setOnCategorySelect(cat -> JOptionPane.showMessageDialog(frame, "Kategori filtresi (ProductDAO sonrası): " + cat.getName()));
        header.setOnBrandSelect(brand -> JOptionPane.showMessageDialog(frame, "Marka filtresi (ProductDAO sonrası): " + brand));
        header.setOnSearch(query -> JOptionPane.showMessageDialog(frame, "Arama sorgusu (ProductDAO sonrası): " + query));

        // 6. Ürün Detay Bağlantıları
        detailPanel.setOnBack(showHome);
        detailPanel.setOnCartCountChanged(header::setCartCount);

        // 7. Sepet & Tek Pencerede Adres Ekleme/Düzenleme Bağlantıları
        cartPanel.setOnBack(showHome);
        cartPanel.setOnCartCountChanged(header::setCartCount);
        cartPanel.setOnRequestNewAddress(() -> {
            addressReturnTarget[0] = "CART";
            addressFormPanel.loadForCreate("Sepete Dön");
            pageCards.show(pageHost, "ADDRESS_FORM");
        });
        cartPanel.setOnRequestEditAddress(addr -> {
            addressReturnTarget[0] = "CART";
            addressFormPanel.loadForEdit(addr, "Sepete Dön");
            pageCards.show(pageHost, "ADDRESS_FORM");
        });
        cartPanel.setOnProceedToCheckout((address, note) -> {
            checkoutPanel.loadCheckout(address, note, cartDAO.getCartItems(user.getId()));
            pageCards.show(pageHost, "CHECKOUT");
        });
        cartPanel.setOnProductClick(productId -> {
            Product target = switch (productId) {
                case 1 -> createSeedProduct(1, "Wraith", "Wraith W1 Wireless Mouse",
                        "54g ultra hafif kablosuz e-spor faresi, 8000Hz polling rate desteği.",
                        3699.00, "images/mouse_w1_black.png", reviewDAO);
                case 2 -> createSeedProduct(2, "LUNEN", "Lunen Aim Pro Mousepad",
                        "Pürüzsüz hibrit dokuma yüzey, dikişli düşük profil kenar.",
                        849.00, "images/mousepad_black.png", reviewDAO);
                case 3 -> createSeedProduct(3, "LUNEN", "Lunen K65 HE Manyetik Klavye",
                        "%65 kompakt düzen, Rapid Trigger destekli Hall Effect manyetik switch.",
                        4499.00, "images/keyboard_k65.png", reviewDAO);
                default -> null;
            };
            if (target != null) {
                openProductDetail.accept(target);
            }
        });

        // 8. Adres Formu Dönüş Bağlantıları
        addressFormPanel.setOnCancel(() -> {
            if ("ACCOUNT".equals(addressReturnTarget[0])) {
                accountPanel.selectTab(AccountPanel.TAB_ADDRESSES);
                pageCards.show(pageHost, "ACCOUNT");
            } else {
                cartPanel.refreshData();
                pageCards.show(pageHost, "CART");
            }
        });
        addressFormPanel.setOnSaved(savedAddr -> {
            if ("ACCOUNT".equals(addressReturnTarget[0])) {
                accountPanel.selectTab(AccountPanel.TAB_ADDRESSES);
                pageCards.show(pageHost, "ACCOUNT");
            } else {
                cartPanel.refreshData(savedAddr.getId());
                pageCards.show(pageHost, "CART");
            }
        });

        // 9. Ödeme Bağlantıları
        checkoutPanel.setOnBackToCart(showCart);
        checkoutPanel.setOnCheckoutSubmit((payment, address, note, items, sub, ship, grand) -> {
            JOptionPane.showMessageDialog(
                    frame,
                    "Ödeme doğrulaması başarılı!\nYöntem: " + payment.getMethodName()
                            + "\nReferans: " + payment.getPaymentReference()
                            + "\nTeslimat: " + address.getTitle()
                            + "\nToplam: " + LunenTheme.formatPrice(grand)
                            + "\n\n(Perşembe günü OrderDAO + Observer gelince CheckoutFacade siparişi kaydedip stok düşecek.)",
                    "LUNEN — Ödeme Testi",
                    JOptionPane.INFORMATION_MESSAGE
            );
            showHome.run();
        });

        // 10. Hesabım Bağlantıları
        accountPanel.setOnBack(showHome);
        accountPanel.setOnProductClick(openProductDetail);
        accountPanel.setOnProfileNameUpdated(header::setUserTooltip);
        accountPanel.setOnRequestNewAddress(() -> {
            addressReturnTarget[0] = "ACCOUNT";
            addressFormPanel.loadForCreate("Adreslerime Dön");
            pageCards.show(pageHost, "ADDRESS_FORM");
        });
        accountPanel.setOnRequestEditAddress(addr -> {
            addressReturnTarget[0] = "ACCOUNT";
            addressFormPanel.loadForEdit(addr, "Adreslerime Dön");
            pageCards.show(pageHost, "ADDRESS_FORM");
        });
        accountPanel.setOnLogout(() -> {
            SessionManager.getInstance().logout();
            frame.dispose();
            openLogin();
        });

        // 11. Tüm Sayfalardaki Footer Linklerini Tek Seferde Bağla
        for (LunenFooter f : List.of(
                homeFooter,
                detailPanel.getFooter(),
                cartPanel.getFooter(),
                addressFormPanel.getFooter(),
                checkoutPanel.getFooter(),
                accountPanel.getFooter()
        )) {
            f.setOnHomeClick(showHome);
            f.setOnPcBuilderClick(showPcBuilder);
            f.setOnCartClick(showCart);
            f.setOnProfileClick(showAccount);
            f.setOnContactClick(showContact);
        }

        // 12. Sayfaları CardLayout'a Ekle
        pageHost.add(homeView, "HOME");
        pageHost.add(detailPanel, "DETAIL");
        pageHost.add(cartPanel, "CART");
        pageHost.add(addressFormPanel, "ADDRESS_FORM");
        pageHost.add(checkoutPanel, "CHECKOUT");
        pageHost.add(accountPanel, "ACCOUNT");

        frame.add(header, BorderLayout.NORTH);
        frame.add(pageHost, BorderLayout.CENTER);
        frame.setVisible(true);
    }

    private static JPanel buildHomeView(User user, FavoriteDAO favoriteDAO, ReviewDAO reviewDAO,
                                        Consumer<Product> openDetail, Runnable openPcBuilder, LunenFooter footer) {
        LunenComponents.ResponsivePageContainer page = new LunenComponents.ResponsivePageContainer(1280);

        LunenHeroBanner hero = new LunenHeroBanner();
        hero.setSlides(List.of(
                new LunenHeroBanner.HeroSlide(
                        "KENDİ PC'Nİ TOPLA",
                        "6 temel bileşeni özgürce seç, anlık fiyatla kendi oyun sistemini oluştur.",
                        "images/banner_pc.png",
                        openPcBuilder
                ),
                new LunenHeroBanner.HeroSlide(
                        "WRAITH W1 WIRELESS SERİSİ",
                        "54g ultra hafif gövde ve 8000Hz polling rate ile rekabette öne geç.",
                        "images/banner_mouse.png",
                        null
                ),
                new LunenHeroBanner.HeroSlide(
                        "1.500 TL ÜZERİ ÜCRETSİZ KARGO",
                        "Tüm klavye, mouse, monitör ve oyuncu koltuklarında hızlı gönderim.",
                        "images/banner_shipping.png",
                        null
                )
        ));
        page.addSection(hero, 20);

        LunenCategoryStrip catStrip = new LunenCategoryStrip();
        catStrip.setCategories(demoCategories());
        page.addSection(catStrip, 26);

        // seed.sql'deki gerçek ID'lerle (1, 2, 3) kartlar -> Sepet, Favori ve Yorumlar lunen.db'ye gerçek yazılır
        Set<Integer> favIds = favoriteDAO.getFavoriteProductIds(user.getId());
        List<Product> seededPreview = List.of(
                createSeedProduct(1, "Wraith", "Wraith W1 Wireless Mouse", "54g ultra hafif kablosuz e-spor faresi, 8000Hz polling rate desteği.", 3699.00, "images/mouse_w1_black.png", reviewDAO),
                createSeedProduct(2, "LUNEN", "Lunen Aim Pro Mousepad", "Pürüzsüz hibrit dokuma yüzey, dikişli düşük profil kenar.", 849.00, "images/mousepad_black.png", reviewDAO),
                createSeedProduct(3, "LUNEN", "Lunen K65 HE Manyetik Klavye", "%65 kompakt düzen, Rapid Trigger destekli Hall Effect manyetik switch.", 4499.00, "images/keyboard_k65.png", reviewDAO)
        );

        LunenProductShelf shelf = new LunenProductShelf("En Yeni Ürünler (Canlı DB Testi)", null, null);
        List<LunenProductCard> cards = new ArrayList<>();
        for (Product p : seededPreview) {
            cards.add(new LunenProductCard(
                    p,
                    favIds.contains(p.getId()),
                    p.getId() == 3 ? 4 : null,
                    openDetail,
                    (prod, nowFav) -> favoriteDAO.toggleFavorite(user.getId(), prod.getId())
            ));
        }
        shelf.setCards(cards);
        page.addSection(shelf, 28);

        page.setFooter(footer);

        JPanel wrapper = new JPanel(new BorderLayout());
        wrapper.add(LunenComponents.createCleanScrollPane(page), BorderLayout.CENTER);
        return wrapper;
    }

    private static Product createSeedProduct(int id, String brand, String name, String desc,
                                             double minPrice, String img, ReviewDAO reviewDAO) {
        Product p = new Product();
        p.setId(id);
        p.setBrand(brand);
        p.setName(name);
        p.setDescription(desc);
        p.setMinPrice(minPrice);
        p.setImagePath(img);
        p.setAverageRating(reviewDAO.getAverageRating(id));
        p.setReviewCount(reviewDAO.getReviewCount(id));
        return p;
    }

    private static List<Category> demoCategories() {
        return List.of(
                new Category(1, "Mouse", "Hafif kablosuz oyuncu fareleri", "images/cat_mouse.png"),
                new Category(2, "Klavye", "Manyetik ve mekanik klavyeler", "images/cat_keyboard.png"),
                new Category(3, "Kulaklık", "Düşük gecikmeli gaming ses", "images/cat_headset.png"),
                new Category(4, "Mousepad", "E-spor hız ve kontrol yüzeyleri", "images/cat_mousepad.png"),
                new Category(5, "Monitör", "Yüksek Hz IPS gaming paneller", "images/cat_monitor.png"),
                new Category(6, "Gamepad", "Hall Effect kablosuz kollar", "images/cat_gamepad.png"),
                new Category(7, "Koltuk", "Ergonomik oyuncu koltukları", "images/cat_chair.png"),
                new Category(8, "Masaüstü PC", "Hazır sistemler ve PC toplama", "images/cat_pc.png"),
                new Category(9, "PC Bileşenleri", "CPU, GPU, RAM, SSD, Kasa", "images/cat_parts.png")
        );
    }

    private static List<ProductOption> demoOptionsFor(int productId) {
        if (productId == 1) {
            ProductOption renk = new ProductOption(1, 1, "Renk");
            renk.setValues(List.of(
                    new ProductOptionValue(1, 1, "Beyaz - Gri"),
                    new ProductOptionValue(2, 1, "Siyah - Gri"),
                    new ProductOptionValue(3, 1, "Mavi - Beyaz"),
                    new ProductOptionValue(4, 1, "Freestyle [Yan Tuşsuz]"),
                    new ProductOptionValue(5, 1, "Freestyle [Yan Tuşlu]")
            ));
            ProductOption sw = new ProductOption(2, 1, "Switch");
            sw.setValues(List.of(
                    new ProductOptionValue(6, 2, "TTC Optical"),
                    new ProductOptionValue(7, 2, "Omron Optical")
            ));
            return List.of(renk, sw);
        }
        if (productId == 2) {
            ProductOption boyut = new ProductOption(3, 2, "Boyut");
            boyut.setValues(List.of(
                    new ProductOptionValue(8, 3, "XL (490x420 mm)"),
                    new ProductOptionValue(9, 3, "XXL (900x400 mm)")
            ));
            ProductOption renk = new ProductOption(4, 2, "Renk");
            renk.setValues(List.of(
                    new ProductOptionValue(10, 4, "Siyah"),
                    new ProductOptionValue(11, 4, "Beyaz")
            ));
            return List.of(boyut, renk);
        }
        ProductOption renk = new ProductOption(5, 3, "Renk");
        renk.setValues(List.of(
                new ProductOptionValue(12, 5, "Karbon Siyah"),
                new ProductOptionValue(13, 5, "Ay Beyazı")
        ));
        return List.of(renk);
    }

    private static List<ProductVariant> demoVariantsFor(int productId) {
        if (productId == 1) {
            return List.of(
                    variant(1, 1, "Beyaz - Gri / TTC Optical", 3699, 15, "images/mouse_w1_white.png", Map.of("Renk", "Beyaz - Gri", "Switch", "TTC Optical")),
                    variant(2, 1, "Siyah - Gri / TTC Optical", 3699, 8, "images/mouse_w1_black.png", Map.of("Renk", "Siyah - Gri", "Switch", "TTC Optical")),
                    variant(3, 1, "Mavi - Beyaz / TTC Optical", 3799, 12, "images/mouse_w1_blue.png", Map.of("Renk", "Mavi - Beyaz", "Switch", "TTC Optical")),
                    variant(4, 1, "Freestyle [Yan Tuşsuz] / TTC Optical", 3899, 5, "images/mouse_w1_freestyle.png", Map.of("Renk", "Freestyle [Yan Tuşsuz]", "Switch", "TTC Optical")),
                    variant(5, 1, "Freestyle [Yan Tuşlu] / TTC Optical", 3999, 0, "images/mouse_w1_freestyle.png", Map.of("Renk", "Freestyle [Yan Tuşlu]", "Switch", "TTC Optical")),
                    variant(6, 1, "Freestyle [Yan Tuşsuz] / Omron Optical", 4099, 0, "images/mouse_w1_freestyle.png", Map.of("Renk", "Freestyle [Yan Tuşsuz]", "Switch", "Omron Optical"))
            );
        }
        if (productId == 2) {
            return List.of(
                    variant(7, 2, "XL (490x420 mm) / Siyah", 849, 20, "images/mousepad_black.png", Map.of("Boyut", "XL (490x420 mm)", "Renk", "Siyah")),
                    variant(8, 2, "XL (490x420 mm) / Beyaz", 899, 6, "images/mousepad_white.png", Map.of("Boyut", "XL (490x420 mm)", "Renk", "Beyaz")),
                    variant(9, 2, "XXL (900x400 mm) / Siyah", 1099, 14, "images/mousepad_black.png", Map.of("Boyut", "XXL (900x400 mm)", "Renk", "Siyah")),
                    variant(10, 2, "XXL (900x400 mm) / Beyaz", 1149, 0, "images/mousepad_white.png", Map.of("Boyut", "XXL (900x400 mm)", "Renk", "Beyaz"))
            );
        }
        return List.of(
                variant(11, 3, "Karbon Siyah", 4499, 11, "images/keyboard_k65.png", Map.of("Renk", "Karbon Siyah")),
                variant(12, 3, "Ay Beyazı", 4699, 4, "images/keyboard_k65_white.png", Map.of("Renk", "Ay Beyazı"))
        );
    }

    private static ProductVariant variant(int id, int prodId, String name, double price, int stock,
                                          String img, Map<String, String> opts) {
        ProductVariant v = new ProductVariant();
        v.setId(id);
        v.setProductId(prodId);
        v.setDisplayName(name);
        v.setPrice(price);
        v.setStock(stock);
        v.setImagePath(img);
        v.setActive(true);
        v.setOptions(new LinkedHashMap<>(opts));
        return v;
    }
}