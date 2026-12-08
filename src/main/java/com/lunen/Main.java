package com.lunen;

import com.lunen.dao.AddressDAO;
import com.lunen.dao.BannerDAO;
import com.lunen.dao.CartDAO;
import com.lunen.dao.FavoriteDAO;
import com.lunen.dao.ReviewDAO;
import com.lunen.dao.UserDAO;
import com.lunen.db.DatabaseConnection;
import com.lunen.db.DatabaseInitializer;
import com.lunen.model.Banner;
import com.lunen.model.Category;
import com.lunen.model.Product;
import com.lunen.model.ProductOption;
import com.lunen.model.ProductOptionValue;
import com.lunen.model.ProductVariant;
import com.lunen.model.User;
import com.lunen.security.Permission;
import com.lunen.security.SessionManager;
import com.lunen.ui.admin.AdminShellPanel;
import com.lunen.ui.auth.LoginPanel;
import com.lunen.ui.customer.AccountPanel;
import com.lunen.ui.customer.AddressFormPanel;
import com.lunen.ui.customer.CartPanel;
import com.lunen.ui.customer.CheckoutPanel;
import com.lunen.ui.customer.CustomPCPanel;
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
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

public class Main {

    public static void main(String[] args) {
        LunenTheme.apply();
        DatabaseInitializer.initialize();
        SwingUtilities.invokeLater(() -> {
            SessionManager.getInstance().loginAsGuest();
            openAppShell();
        });
    }

    private static void openAppShell() {
        UserDAO userDAO = new UserDAO();
        CartDAO cartDAO = new CartDAO();
        AddressDAO addressDAO = new AddressDAO();
        FavoriteDAO favoriteDAO = new FavoriteDAO();
        ReviewDAO reviewDAO = new ReviewDAO();
        BannerDAO bannerDAO = new BannerDAO();

        JFrame frame = new JFrame("LUNEN — Oyuncu Ekipmanları & PC Mağazası");
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.setMinimumSize(new Dimension(820, 620));
        frame.setSize(1280, 820);
        frame.setLocationRelativeTo(null);
        frame.setLayout(new BorderLayout());

        CardLayout pageCards = new CardLayout();
        JPanel pageHost = new JPanel(pageCards);

        Deque<String> navHistory = new ArrayDeque<>();
        final String[] currentPage = {"HOME"};
        final String[] pendingAfterAuth = {null};
        final Product[] lastViewedProduct = {null};

        // 1. Ortak Header
        LunenHeader header = new LunenHeader();
        header.setCategories(demoCategories());
        header.setBrands(List.of(
                "8BitDo", "AMD", "ASUS", "Corsair", "G.Skill",
                "Kingston", "Lian Li", "LUNEN", "MSI", "NVIDIA",
                "NZXT", "Samsung", "Wraith"
        ));

        // 2. Tek Pencere İçindeki Tüm Paneller
        JPanel homeSlot = new JPanel(new BorderLayout());
        LunenFooter homeFooter = new LunenFooter();
        LoginPanel loginPanel = new LoginPanel(userDAO);
        ProductDetailPanel detailPanel = new ProductDetailPanel(cartDAO, favoriteDAO, reviewDAO);
        CartPanel cartPanel = new CartPanel(cartDAO, addressDAO);
        AddressFormPanel addressFormPanel = new AddressFormPanel(addressDAO);
        CheckoutPanel checkoutPanel = new CheckoutPanel();
        AccountPanel accountPanel = new AccountPanel(userDAO, addressDAO, favoriteDAO);
        CustomPCPanel customPCPanel = new CustomPCPanel(cartDAO, Main::loadPcPartsFromDb);
        AdminShellPanel adminShellPanel = new AdminShellPanel(bannerDAO);

        Map<Integer, Product> seedCatalog = buildSeedCatalog(reviewDAO);

        Runnable syncHeaderWithSession = () -> {
            SessionManager sm = SessionManager.getInstance();
            if (!sm.isLoggedIn()) {
                header.setGuestMode(true);
                header.setCartCount(0);
            } else {
                User active = sm.getCurrentUser();
                header.setGuestMode(false);
                header.setUserTooltip(active.getFullName() + " (" + active.getRoleDisplayName() + ")");
                int count = active.hasPermission(Permission.SHOP_AND_INTERACT)
                        ? cartDAO.getTotalItemCount(active.getId())
                        : 0;
                header.setCartCount(count);
            }
        };

        BiConsumer<String, Boolean> navigateTo = (target, pushCurrent) -> {
            if (pushCurrent && !target.equals(currentPage[0])) {
                navHistory.push(currentPage[0]);
            }
            if ("CART".equals(target)) {
                cartPanel.refreshData();
            } else if ("ACCOUNT".equals(target)) {
                accountPanel.refreshAll();
            } else if ("PC_BUILDER".equals(target)) {
                customPCPanel.refreshData();
            } else if ("ADMIN".equals(target)) {
                adminShellPanel.refreshForCurrentUser();
            } else if ("DETAIL".equals(target) && lastViewedProduct[0] != null) {
                Product p = lastViewedProduct[0];
                detailPanel.loadProduct(p, demoOptionsFor(p.getId()), demoVariantsFor(p.getId()));
            }
            syncHeaderWithSession.run();
            currentPage[0] = target;
            pageCards.show(pageHost, target);
        };

        Runnable goBack = () -> {
            String prev = navHistory.isEmpty() ? "HOME" : navHistory.pop();
            navigateTo.accept(prev, false);
        };

        BiConsumer<String, String> openAuth = (infoMsg, afterTarget) -> {
            pendingAfterAuth[0] = afterTarget;
            String backLabel = switch (currentPage[0]) {
                case "DETAIL" -> "Ürüne Dön";
                case "PC_BUILDER" -> "PC Toplamaya Dön";
                default -> "Mağazaya Dön";
            };
            loginPanel.prepareForOpen(infoMsg, backLabel);
            navigateTo.accept("AUTH", true);
        };

        Runnable showHome = () -> {
            navHistory.clear();
            navigateTo.accept("HOME", false);
        };

        Runnable showCart = () -> {
            SessionManager sm = SessionManager.getInstance();
            if (!sm.isLoggedIn()) {
                openAuth.accept("Sepetinizi görüntülemek için giriş yapmanız gerekiyor.", "CART");
                return;
            }
            if (!sm.hasPermission(Permission.SHOP_AND_INTERACT)) {
                JOptionPane.showMessageDialog(frame, "Sepet yalnızca müşteri hesaplarına açıktır.");
                return;
            }
            navigateTo.accept("CART", true);
        };

        Runnable showAccount = () -> {
            SessionManager sm = SessionManager.getInstance();
            if (!sm.isLoggedIn()) {
                openAuth.accept("Hesabınıza erişmek için giriş yapmanız gerekiyor.", "ACCOUNT");
                return;
            }
            if (sm.isStaff()) {
                navigateTo.accept("ADMIN", true);
                return;
            }
            navigateTo.accept("ACCOUNT", true);
        };

        Runnable showPcBuilder = () -> {
            customPCPanel.prepareForCreate();
            navigateTo.accept("PC_BUILDER", true);
        };

        Runnable showContact = () -> JOptionPane.showMessageDialog(
                frame,
                "LUNEN Destek Merkezi\nE-posta: destek@lunen.com\nTelefon: 0 (288) 000 00 00\nKonum: Kırklareli, Türkiye",
                "İletişim",
                JOptionPane.INFORMATION_MESSAGE
        );

        Consumer<Product> openProductDetail = product -> {
            if (product == null) return;
            lastViewedProduct[0] = product;
            String backLabel = switch (currentPage[0]) {
                case "CART" -> "Sepete Dön";
                case "ACCOUNT" -> "Hesabıma Dön";
                default -> "Ana Sayfaya Dön";
            };
            detailPanel.setBackButtonText(backLabel);
            detailPanel.loadProduct(product, demoOptionsFor(product.getId()), demoVariantsFor(product.getId()));
            navigateTo.accept("DETAIL", true);
        };

        Runnable[] rebuildHomeRef = new Runnable[1];
        rebuildHomeRef[0] = () -> {
            homeSlot.removeAll();
            homeSlot.add(
                    buildHomeView(frame, bannerDAO, favoriteDAO, seedCatalog, openProductDetail, showPcBuilder,
                            msg -> {
                                openAuth.accept(msg, null);
                                rebuildHomeRef[0].run();
                            },
                            homeFooter),
                    BorderLayout.CENTER
            );
            homeSlot.revalidate();
            homeSlot.repaint();
        };

        // 3. LoginPanel Bağlantıları
        loginPanel.setOnBack(goBack);
        loginPanel.setOnAuthSuccess(loggedInUser -> {
            syncHeaderWithSession.run();
            rebuildHomeRef[0].run();

            if (loggedInUser.canAccessAdminPanel()) {
                pendingAfterAuth[0] = null;
                navHistory.clear();
                navigateTo.accept("ADMIN", false);
                return;
            }

            if (pendingAfterAuth[0] != null) {
                String target = pendingAfterAuth[0];
                pendingAfterAuth[0] = null;
                navigateTo.accept(target, false);
            } else {
                goBack.run();
            }
        });

        // 4. Header Bağlantıları
        header.setOnHomeClick(showHome);
        header.setOnCartClick(showCart);
        header.setOnProfileClick(showAccount);
        header.setOnLoginClick(() -> openAuth.accept(null, null));
        header.setOnPcBuilderClick(showPcBuilder);
        header.setOnContactClick(showContact);
        header.setOnCategorySelect(cat -> JOptionPane.showMessageDialog(frame, "Kategori sayfası (ProductDAO sonrası): " + cat.getName()));
        header.setOnBrandSelect(brand -> JOptionPane.showMessageDialog(frame, "Marka ürünleri (ProductDAO sonrası): " + brand));
        header.setOnSearch(query -> JOptionPane.showMessageDialog(frame, "Arama sorgusu (ProductDAO sonrası): " + query));

        // 5. Ürün Detay Bağlantıları
        detailPanel.setOnBack(goBack);
        detailPanel.setOnCartCountChanged(header::setCartCount);
        detailPanel.setOnFavoriteChanged(rebuildHomeRef[0]);
        detailPanel.setOnAuthRequired(msg -> openAuth.accept(msg, null));

        // 6. Sepet & Adres Formu Bağlantıları
        cartPanel.setOnBack(goBack);
        cartPanel.setOnCartCountChanged(header::setCartCount);
        cartPanel.setOnProductClick(productId -> {
            Product target = seedCatalog.get(productId);
            if (target != null) {
                openProductDetail.accept(target);
            }
        });
        cartPanel.setOnEditBundle((bundleName, bundleItems) -> {
            customPCPanel.loadBundleForEdit(bundleName, bundleItems);
            navigateTo.accept("PC_BUILDER", true);
        });
        cartPanel.setOnRequestNewAddress(() -> {
            addressFormPanel.loadForCreate("Sepete Dön");
            navigateTo.accept("ADDRESS_FORM", true);
        });
        cartPanel.setOnRequestEditAddress(addr -> {
            addressFormPanel.loadForEdit(addr, "Sepete Dön");
            navigateTo.accept("ADDRESS_FORM", true);
        });
        cartPanel.setOnProceedToCheckout((address, note) -> {
            User active = SessionManager.getInstance().getCurrentUser();
            checkoutPanel.loadCheckout(address, note, cartDAO.getCartItems(active.getId()));
            navigateTo.accept("CHECKOUT", true);
        });

        addressFormPanel.setOnCancel(goBack);
        addressFormPanel.setOnSaved(savedAddr -> {
            String prev = navHistory.isEmpty() ? "CART" : navHistory.pop();
            if ("ACCOUNT".equals(prev)) {
                accountPanel.selectTab(AccountPanel.TAB_ADDRESSES);
                currentPage[0] = "ACCOUNT";
                pageCards.show(pageHost, "ACCOUNT");
            } else {
                cartPanel.refreshData(savedAddr.getId());
                currentPage[0] = "CART";
                pageCards.show(pageHost, "CART");
            }
        });

        // 7. Ödeme Bağlantıları
        checkoutPanel.setOnBackToCart(goBack);
        checkoutPanel.setOnCheckoutSubmit((payment, address, note, items, sub, ship, grand) -> {
            JOptionPane.showMessageDialog(
                    frame,
                    "Ödeme doğrulaması başarılı!\nYöntem: " + payment.getMethodName()
                            + "\nReferans: " + payment.getPaymentReference()
                            + "\nTeslimat: " + address.getTitle()
                            + "\nToplam: " + LunenTheme.formatPrice(grand),
                    "LUNEN — Ödeme Testi",
                    JOptionPane.INFORMATION_MESSAGE
            );
            showHome.run();
        });

        // 8. Hesabım Bağlantıları
        accountPanel.setOnBack(goBack);
        accountPanel.setOnProductClick(openProductDetail);
        accountPanel.setOnProfileNameUpdated(newName -> syncHeaderWithSession.run());
        accountPanel.setOnRequestNewAddress(() -> {
            addressFormPanel.loadForCreate("Adreslerime Dön");
            navigateTo.accept("ADDRESS_FORM", true);
        });
        accountPanel.setOnRequestEditAddress(addr -> {
            addressFormPanel.loadForEdit(addr, "Adreslerime Dön");
            navigateTo.accept("ADDRESS_FORM", true);
        });
        accountPanel.setOnLogout(() -> {
            SessionManager.getInstance().loginAsGuest();
            syncHeaderWithSession.run();
            rebuildHomeRef[0].run();
            showHome.run();
        });

        // 8b. Kendi PC'ni Topla (CustomPCPanel) Bağlantıları
        customPCPanel.setOnBack(goBack);
        customPCPanel.setOnBundleSaved(() -> {
            if (!navHistory.isEmpty() && "CART".equals(navHistory.peek())) {
                navHistory.pop();
            }
            navigateTo.accept("CART", false);
        });
        customPCPanel.setOnCartCountChanged(header::setCartCount);
        customPCPanel.setOnAuthRequired(msg -> openAuth.accept(msg, "PC_BUILDER"));

        // 8c. Tek Pencere Personel Yönetim Kabuğu (AdminShellPanel) Bağlantıları
        adminShellPanel.setOnBackToStore(showHome);
        adminShellPanel.setOnBannersChanged(rebuildHomeRef[0]);
        adminShellPanel.setOnLogout(() -> {
            SessionManager.getInstance().loginAsGuest();
            syncHeaderWithSession.run();
            rebuildHomeRef[0].run();
            showHome.run();
        });

        // 9. Tüm Footer Linkleri
        for (LunenFooter f : List.of(
                homeFooter,
                loginPanel.getFooter(),
                detailPanel.getFooter(),
                cartPanel.getFooter(),
                addressFormPanel.getFooter(),
                checkoutPanel.getFooter(),
                accountPanel.getFooter(),
                customPCPanel.getFooter(),
                adminShellPanel.getFooter()
        )) {
            f.setOnHomeClick(showHome);
            f.setOnPcBuilderClick(showPcBuilder);
            f.setOnCartClick(showCart);
            f.setOnProfileClick(showAccount);
            f.setOnContactClick(showContact);
        }

        // 10. Başlat
        rebuildHomeRef[0].run();
        syncHeaderWithSession.run();

        pageHost.add(homeSlot, "HOME");
        pageHost.add(loginPanel, "AUTH");
        pageHost.add(detailPanel, "DETAIL");
        pageHost.add(cartPanel, "CART");
        pageHost.add(addressFormPanel, "ADDRESS_FORM");
        pageHost.add(checkoutPanel, "CHECKOUT");
        pageHost.add(accountPanel, "ACCOUNT");
        pageHost.add(customPCPanel, "PC_BUILDER");
        pageHost.add(adminShellPanel, "ADMIN");

        frame.add(header, BorderLayout.NORTH);
        frame.add(pageHost, BorderLayout.CENTER);
        frame.setVisible(true);
    }

    private static JPanel buildHomeView(JFrame frame, BannerDAO bannerDAO, FavoriteDAO favoriteDAO,
                                        Map<Integer, Product> catalog,
                                        Consumer<Product> openDetail, Runnable openPcBuilder,
                                        Consumer<String> onAuthRequired, LunenFooter footer) {
        LunenComponents.ResponsivePageContainer page = new LunenComponents.ResponsivePageContainer(1280);

        // Hero Banner: banners tablosundan BannerDAO ile canlı beslenir
        List<Banner> activeBanners = bannerDAO.getActiveBanners();
        List<LunenHeroBanner.HeroSlide> slides = new ArrayList<>();
        for (Banner banner : activeBanners) {
            Runnable slideAction = resolveBannerAction(frame, banner, catalog, openDetail, openPcBuilder);
            slides.add(new LunenHeroBanner.HeroSlide(
                    banner.getTitle(),
                    banner.getSubtitle(),
                    banner.getImagePath(),
                    slideAction
            ));
        }
        if (slides.isEmpty()) {
            slides.add(new LunenHeroBanner.HeroSlide(
                    "LUNEN OYUNCU MAĞAZASI",
                    "Aktif kampanya banner'ı eklemek için Editör veya Admin hesabıyla Yönetim Paneline giriş yapabilirsiniz.",
                    null,
                    openPcBuilder
            ));
        }

        LunenHeroBanner hero = new LunenHeroBanner();
        hero.setSlides(slides);
        page.addSection(hero, 20);

        LunenCategoryStrip catStrip = new LunenCategoryStrip();
        catStrip.setCategories(demoCategories());
        catStrip.setOnCategorySelect(cat -> JOptionPane.showMessageDialog(frame, "Kategori sayfası (ProductDAO sonrası): " + cat.getName()));
        page.addSection(catStrip, 26);

        SessionManager sm = SessionManager.getInstance();
        Set<Integer> favIds = (sm.isLoggedIn() && sm.hasPermission(Permission.SHOP_AND_INTERACT))
                ? favoriteDAO.getFavoriteProductIds(sm.getCurrentUser().getId())
                : Collections.emptySet();

        LunenProductShelf newestShelf = new LunenProductShelf("En Yeni Ürünler", null, null);
        newestShelf.setCards(buildCards(frame, favoriteDAO, favIds, openDetail, onAuthRequired, List.of(
                catalog.get(20), catalog.get(19), catalog.get(3),
                catalog.get(6), catalog.get(1), catalog.get(2)
        )));
        page.addSection(newestShelf, 28);

        LunenProductShelf recommendedShelf = new LunenProductShelf("Sizin İçin Önerilenler", null, null);
        recommendedShelf.setCards(buildCards(frame, favoriteDAO, favIds, openDetail, onAuthRequired, List.of(
                catalog.get(1), catalog.get(3), catalog.get(4),
                catalog.get(5), catalog.get(19), catalog.get(20)
        )));
        page.addSection(recommendedShelf, 30);

        Map<String, List<Product>> shelvesByCategory = new LinkedHashMap<>();
        shelvesByCategory.put("Mouse", List.of(catalog.get(1)));
        shelvesByCategory.put("Klavye", List.of(catalog.get(3)));
        shelvesByCategory.put("Kulaklık", List.of(catalog.get(4)));
        shelvesByCategory.put("Mousepad", List.of(catalog.get(2)));
        shelvesByCategory.put("Monitör", List.of(catalog.get(5)));
        shelvesByCategory.put("Gamepad", List.of(catalog.get(19)));
        shelvesByCategory.put("Koltuk", List.of(catalog.get(20)));
        shelvesByCategory.put("Masaüstü PC", List.of(catalog.get(6)));

        for (Map.Entry<String, List<Product>> entry : shelvesByCategory.entrySet()) {
            String catName = entry.getKey();
            LunenProductShelf catShelf = new LunenProductShelf(
                    catName,
                    "Tümünü Gör",
                    () -> JOptionPane.showMessageDialog(frame, catName + " kategorisinin tüm ürünleri (ProductDAO sonrası) listelenecek.")
            );
            catShelf.setCards(buildCards(frame, favoriteDAO, favIds, openDetail, onAuthRequired, entry.getValue()));
            page.addSection(catShelf, 26);
        }

        page.setFooter(footer);

        JPanel wrapper = new JPanel(new BorderLayout());
        wrapper.add(LunenComponents.createCleanScrollPane(page), BorderLayout.CENTER);
        return wrapper;
    }

    private static List<LunenProductCard> buildCards(JFrame frame, FavoriteDAO favoriteDAO, Set<Integer> favIds,
                                                     Consumer<Product> openDetail, Consumer<String> onAuthRequired,
                                                     List<Product> products) {
        List<LunenProductCard> cards = new ArrayList<>();
        for (Product p : products) {
            if (p == null) continue;
            Integer lowStock = switch (p.getId()) {
                case 3 -> 4;
                case 5 -> 5;
                case 6 -> 6;
                case 20 -> 5;
                default -> null;
            };
            cards.add(new LunenProductCard(
                    p,
                    favIds.contains(p.getId()),
                    lowStock,
                    openDetail,
                    (prod, nowFav) -> {
                        SessionManager sm = SessionManager.getInstance();
                        if (!sm.isLoggedIn()) {
                            onAuthRequired.accept("Ürünleri favorilerinize eklemek için giriş yapmanız gerekiyor.");
                            return;
                        }
                        if (!sm.hasPermission(Permission.SHOP_AND_INTERACT)) {
                            JOptionPane.showMessageDialog(frame, "Favori işlemleri yalnızca müşteri hesaplarına açıktır.");
                            return;
                        }
                        favoriteDAO.toggleFavorite(sm.getCurrentUser().getId(), prod.getId());
                    }
            ));
        }
        return cards;
    }

    private static Map<Integer, Product> buildSeedCatalog(ReviewDAO reviewDAO) {
        Map<Integer, Product> map = new LinkedHashMap<>();
        map.put(1, createSeedProduct(1, "Wraith", "Wraith W1 Wireless Mouse", "54g ultra hafif kablosuz e-spor faresi, 8000Hz polling rate desteği.", 3699.00, "images/mouse_w1_black.png", reviewDAO));
        map.put(2, createSeedProduct(2, "LUNEN", "Lunen Aim Pro Mousepad", "Pürüzsüz hibrit dokuma yüzey, dikişli düşük profil kenar.", 849.00, "images/mousepad_black.png", reviewDAO));
        map.put(3, createSeedProduct(3, "LUNEN", "Lunen K65 HE Manyetik Klavye", "%65 kompakt düzen, Rapid Trigger destekli Hall Effect manyetik switch.", 4499.00, "images/keyboard_k65.png", reviewDAO));
        map.put(4, createSeedProduct(4, "LUNEN", "Lunen Pulse Wireless Kulaklık", "2.4GHz düşük gecikmeli kablosuz bağlantı, 50mm sürücü ve çıkarılabilir mikrofon.", 3299.00, "images/headset_pulse.png", reviewDAO));
        map.put(5, createSeedProduct(5, "LUNEN", "Lunen Vision 27\" Gaming Monitör", "27 inç QHD Fast IPS panel, 1ms GtG tepki süresi.", 7999.00, "images/monitor_27.png", reviewDAO));
        map.put(6, createSeedProduct(6, "LUNEN", "LUNEN Nova Ready-1 Hazır Sistem", "Ryzen 5 7500F, RTX 4060 Ti, 16GB DDR5 RAM, 1TB NVMe SSD kurulu hazır sistem.", 42999.00, "images/pc_nova.png", reviewDAO));
        map.put(19, createSeedProduct(19, "8BitDo", "8BitDo Ultimate 2C Wireless Gamepad", "Drift önleyici Hall Effect analoglar, 1000Hz kablosuz dongle ve ekstra omuz tuşları.", 2199.00, "images/gamepad_black.png", reviewDAO));
        map.put(20, createSeedProduct(20, "LUNEN", "Lunen Aero Ergonomik Oyuncu Koltuğu", "4D ayarlanabilir kolçak, terletmeyen nefes alan kumaş ve bel desteği.", 8999.00, "images/chair_anthracite.png", reviewDAO));
        return map;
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
        return switch (productId) {
            case 1 -> {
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
                yield List.of(renk, sw);
            }
            case 2 -> {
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
                yield List.of(boyut, renk);
            }
            case 3 -> {
                ProductOption renk = new ProductOption(5, 3, "Renk");
                renk.setValues(List.of(
                        new ProductOptionValue(12, 5, "Karbon Siyah"),
                        new ProductOptionValue(13, 5, "Ay Beyazı")
                ));
                yield List.of(renk);
            }
            case 5 -> {
                ProductOption hz = new ProductOption(6, 5, "Yenileme Hızı");
                hz.setValues(List.of(
                        new ProductOptionValue(14, 6, "180 Hz IPS"),
                        new ProductOptionValue(15, 6, "240 Hz IPS")
                ));
                yield List.of(hz);
            }
            case 19 -> {
                ProductOption renk = new ProductOption(7, 19, "Renk");
                renk.setValues(List.of(
                        new ProductOptionValue(16, 7, "Mat Siyah"),
                        new ProductOptionValue(17, 7, "Buz Beyazı")
                ));
                yield List.of(renk);
            }
            case 20 -> {
                ProductOption kaplama = new ProductOption(8, 20, "Kaplama");
                kaplama.setValues(List.of(
                        new ProductOptionValue(18, 8, "Kumaş - Antrasit"),
                        new ProductOptionValue(19, 8, "Suni Deri - Siyah")
                ));
                yield List.of(kaplama);
            }
            default -> List.of();
        };
    }

    private static List<ProductVariant> demoVariantsFor(int productId) {
        return switch (productId) {
            case 1 -> List.of(
                    variant(1, 1, "Beyaz - Gri / TTC Optical", 3699, 15, "images/mouse_w1_white.png", Map.of("Renk", "Beyaz - Gri", "Switch", "TTC Optical")),
                    variant(2, 1, "Siyah - Gri / TTC Optical", 3699, 8, "images/mouse_w1_black.png", Map.of("Renk", "Siyah - Gri", "Switch", "TTC Optical")),
                    variant(3, 1, "Mavi - Beyaz / TTC Optical", 3799, 12, "images/mouse_w1_blue.png", Map.of("Renk", "Mavi - Beyaz", "Switch", "TTC Optical")),
                    variant(4, 1, "Freestyle [Yan Tuşsuz] / TTC Optical", 3899, 5, "images/mouse_w1_freestyle.png", Map.of("Renk", "Freestyle [Yan Tuşsuz]", "Switch", "TTC Optical")),
                    variant(5, 1, "Freestyle [Yan Tuşlu] / TTC Optical", 3999, 0, "images/mouse_w1_freestyle.png", Map.of("Renk", "Freestyle [Yan Tuşlu]", "Switch", "TTC Optical")),
                    variant(6, 1, "Freestyle [Yan Tuşsuz] / Omron Optical", 4099, 0, "images/mouse_w1_freestyle.png", Map.of("Renk", "Freestyle [Yan Tuşsuz]", "Switch", "Omron Optical"))
            );
            case 2 -> List.of(
                    variant(7, 2, "XL (490x420 mm) / Siyah", 849, 20, "images/mousepad_black.png", Map.of("Boyut", "XL (490x420 mm)", "Renk", "Siyah")),
                    variant(8, 2, "XL (490x420 mm) / Beyaz", 899, 6, "images/mousepad_white.png", Map.of("Boyut", "XL (490x420 mm)", "Renk", "Beyaz")),
                    variant(9, 2, "XXL (900x400 mm) / Siyah", 1099, 14, "images/mousepad_black.png", Map.of("Boyut", "XXL (900x400 mm)", "Renk", "Siyah")),
                    variant(10, 2, "XXL (900x400 mm) / Beyaz", 1149, 0, "images/mousepad_white.png", Map.of("Boyut", "XXL (900x400 mm)", "Renk", "Beyaz"))
            );
            case 3 -> List.of(
                    variant(11, 3, "Karbon Siyah", 4499, 11, "images/keyboard_k65.png", Map.of("Renk", "Karbon Siyah")),
                    variant(12, 3, "Ay Beyazı", 4699, 4, "images/keyboard_k65_white.png", Map.of("Renk", "Ay Beyazı"))
            );
            case 4 -> List.of(variant(13, 4, "Standart", 3299, 18, "images/headset_pulse.png", Map.of()));
            case 5 -> List.of(
                    variant(14, 5, "180 Hz IPS", 7999, 9, "images/monitor_27.png", Map.of("Yenileme Hızı", "180 Hz IPS")),
                    variant(15, 5, "240 Hz IPS", 10499, 5, "images/monitor_27.png", Map.of("Yenileme Hızı", "240 Hz IPS"))
            );
            case 6 -> List.of(variant(16, 6, "Standart", 42999, 6, "images/pc_nova.png", Map.of()));
            case 19 -> List.of(
                    variant(29, 19, "Mat Siyah", 2199, 14, "images/gamepad_black.png", Map.of("Renk", "Mat Siyah")),
                    variant(30, 19, "Buz Beyazı", 2299, 7, "images/gamepad_white.png", Map.of("Renk", "Buz Beyazı"))
            );
            case 20 -> List.of(
                    variant(31, 20, "Kumaş - Antrasit", 8999, 8, "images/chair_anthracite.png", Map.of("Kaplama", "Kumaş - Antrasit")),
                    variant(32, 20, "Suni Deri - Siyah", 9499, 5, "images/chair_black.png", Map.of("Kaplama", "Suni Deri - Siyah"))
            );
            default -> List.of();
        };
    }

    private static Runnable resolveBannerAction(JFrame frame, Banner banner, Map<Integer, Product> catalog,
                                                Consumer<Product> openDetail, Runnable openPcBuilder) {
        if (banner == null || banner.getTargetType() == null) {
            return null;
        }
        return switch (banner.getTargetType()) {
            case Banner.TARGET_PC_BUILDER -> openPcBuilder;
            case Banner.TARGET_PRODUCT -> {
                Integer targetId = banner.getTargetId();
                Product prod = targetId != null ? catalog.get(targetId) : null;
                yield prod != null ? () -> openDetail.accept(prod) : null;
            }
            case Banner.TARGET_CATEGORY -> {
                Integer targetId = banner.getTargetId();
                Category matched = demoCategories().stream()
                        .filter(c -> targetId != null && c.getId() == targetId)
                        .findFirst()
                        .orElse(null);
                String catLabel = matched != null ? matched.getName() : ("Kategori #" + targetId);
                yield () -> JOptionPane.showMessageDialog(frame, "Kategori sayfası (ProductDAO sonrası): " + catLabel);
            }
            default -> null;
        };
    }

    /**
     * CustomPCPanel için geçici veritabanı köprüsü:
     * Taraf B ProductDAO'yu tamamladığında bu metot yerine doğrudan ProductDAO bağlanacaktır.
     */
    private static Map<String, List<ProductVariant>> loadPcPartsFromDb() {
        Map<String, List<ProductVariant>> grouped = new LinkedHashMap<>();
        String sql = "SELECT p.pc_part_type, p.id AS product_id, p.name AS product_name, "
                   + "pv.id AS variant_id, pv.display_name, pv.price, pv.stock, "
                   + "COALESCE(NULLIF(pv.image_path, ''), p.image_path) AS image_path, pv.is_active "
                   + "FROM products p "
                   + "JOIN product_variants pv ON pv.product_id = p.id "
                   + "WHERE p.pc_part_type IS NOT NULL AND p.is_active = 1 AND pv.is_active = 1 "
                   + "ORDER BY pv.price ASC, p.id ASC";
        try {
            Connection conn = DatabaseConnection.getInstance().getConnection();
            try (PreparedStatement ps = conn.prepareStatement(sql);
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String partType = rs.getString("pc_part_type");
                    ProductVariant v = new ProductVariant();
                    v.setId(rs.getInt("variant_id"));
                    v.setProductId(rs.getInt("product_id"));
                    v.setProductName(rs.getString("product_name"));
                    v.setDisplayName(rs.getString("display_name"));
                    v.setPrice(rs.getDouble("price"));
                    v.setStock(rs.getInt("stock"));
                    v.setImagePath(rs.getString("image_path"));
                    v.setActive(rs.getInt("is_active") == 1);
                    grouped.computeIfAbsent(partType, k -> new ArrayList<>()).add(v);
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("PC bileşenleri veritabanından yüklenemedi.", e);
        }
        return grouped;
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