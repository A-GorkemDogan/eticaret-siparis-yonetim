package com.lunen;

import com.lunen.dao.AddressDAO;
import com.lunen.dao.BannerDAO;
import com.lunen.dao.CartDAO;
import com.lunen.dao.CategoryDAO;
import com.lunen.dao.FavoriteDAO;
import com.lunen.dao.NotificationDAO;
import com.lunen.dao.OrderDAO;
import com.lunen.dao.ProductDAO;
import com.lunen.dao.ReviewDAO;
import com.lunen.dao.UserDAO;
import com.lunen.db.DatabaseInitializer;
import com.lunen.model.Banner;
import com.lunen.model.CartItem;
import com.lunen.model.Category;
import com.lunen.model.CreditCardPayment;
import com.lunen.model.Notification;
import com.lunen.model.Order;
import com.lunen.model.OrderItem;
import com.lunen.model.OrderStatus;
import com.lunen.model.OrderStatusHistory;
import com.lunen.model.Product;
import com.lunen.model.ProductVariant;
import com.lunen.model.User;
import com.lunen.patterns.builder.CustomPCBuilder;
import com.lunen.security.Permission;
import com.lunen.security.SessionManager;
import com.lunen.ui.admin.AdminShellPanel;
import com.lunen.ui.auth.LoginPanel;
import com.lunen.ui.customer.AccountPanel;
import com.lunen.ui.customer.AddressFormPanel;
import com.lunen.ui.customer.CartPanel;
import com.lunen.ui.customer.CatalogFilterPanel;
import com.lunen.ui.customer.CheckoutPanel;
import com.lunen.ui.customer.CustomPCPanel;
import com.lunen.ui.customer.LunenSearchOverlay;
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
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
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
        // Taraf A DAO'ları
        UserDAO userDAO = new UserDAO();
        CartDAO cartDAO = new CartDAO();
        AddressDAO addressDAO = new AddressDAO();
        FavoriteDAO favoriteDAO = new FavoriteDAO();
        ReviewDAO reviewDAO = new ReviewDAO();
        BannerDAO bannerDAO = new BannerDAO();

        // Taraf B DAO'ları (Canlı Veritabanı Bağlantısı)
        CategoryDAO categoryDAO = new CategoryDAO();
        ProductDAO productDAO = new ProductDAO();
        OrderDAO orderDAO = new OrderDAO();
        NotificationDAO notificationDAO = new NotificationDAO();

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
        final Integer[] lastViewedProductId = {null};

        // 1. Ortak Header (Kategoriler ve Markalar canlı DAO'lardan beslenir)
        LunenHeader header = new LunenHeader();
        Runnable syncHeaderCatalog = () -> {
            header.setCategories(loadOrderedCategories(categoryDAO));
            header.setBrands(loadActiveBrands(productDAO));
        };
        syncHeaderCatalog.run();

        // 2. Tek Pencere İçindeki Tüm Paneller
        JPanel homeSlot = new JPanel(new BorderLayout());
        LunenFooter homeFooter = new LunenFooter();
        LoginPanel loginPanel = new LoginPanel(userDAO);
        CatalogFilterPanel catalogFilterPanel = new CatalogFilterPanel(categoryDAO, productDAO, favoriteDAO);
        ProductDetailPanel detailPanel = new ProductDetailPanel(cartDAO, favoriteDAO, reviewDAO);
        CartPanel cartPanel = new CartPanel(cartDAO, addressDAO);
        AddressFormPanel addressFormPanel = new AddressFormPanel(addressDAO);
        CheckoutPanel checkoutPanel = new CheckoutPanel();
        AccountPanel accountPanel = new AccountPanel(userDAO, addressDAO, favoriteDAO);
        CustomPCPanel customPCPanel = new CustomPCPanel(cartDAO, () -> loadPcPartsViaProductDAO(productDAO));
        AdminShellPanel adminShellPanel = new AdminShellPanel(bannerDAO);
        LunenSearchOverlay searchOverlay = new LunenSearchOverlay(categoryDAO, productDAO);
        frame.setGlassPane(searchOverlay);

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
            } else if ("CATALOG".equals(target)) {
                catalogFilterPanel.refreshCurrentResults();
            } else if ("PC_BUILDER".equals(target)) {
                customPCPanel.refreshData();
            } else if ("ADMIN".equals(target)) {
                adminShellPanel.refreshForCurrentUser();
            } else if ("DETAIL".equals(target) && lastViewedProductId[0] != null) {
                Product fresh = productDAO.getProductById(lastViewedProductId[0]);
                if (fresh != null) {
                    detailPanel.loadProduct(
                            fresh,
                            productDAO.getOptionsWithValues(fresh.getId()),
                            productDAO.getVariantsByProductId(fresh.getId(), true)
                    );
                }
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
                case "CATALOG" -> "Kataloğa Dön";
                case "PC_BUILDER" -> "PC Toplamaya Dön";
                default -> "Mağazaya Dön";
            };
            loginPanel.prepareForOpen(infoMsg, backLabel);
            navigateTo.accept("AUTH", true);
        };

        Runnable showHome = () -> {
            navHistory.clear();
            syncHeaderCatalog.run();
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

        Consumer<Category> openCatalogByCategory = cat -> {
            catalogFilterPanel.openWithCategory(cat);
            navigateTo.accept("CATALOG", true);
        };

        Consumer<Product> openProductDetail = product -> {
            if (product == null) return;
            Product fresh = productDAO.getProductById(product.getId());
            if (fresh == null) return;

            searchOverlay.recordViewedProduct(fresh);
            lastViewedProductId[0] = fresh.getId();
            String backLabel = switch (currentPage[0]) {
                case "CART" -> "Sepete Dön";
                case "ACCOUNT" -> "Hesabıma Dön";
                case "CATALOG" -> "Kataloğa Dön";
                default -> "Ana Sayfaya Dön";
            };
            detailPanel.setBackButtonText(backLabel);
            detailPanel.loadProduct(
                    fresh,
                    productDAO.getOptionsWithValues(fresh.getId()),
                    productDAO.getVariantsByProductId(fresh.getId(), true)
            );
            navigateTo.accept("DETAIL", true);
        };

        Runnable[] rebuildHomeRef = new Runnable[1];
        rebuildHomeRef[0] = () -> {
            syncHeaderCatalog.run();
            homeSlot.removeAll();
            homeSlot.add(
                    buildHomeView(
                            frame, bannerDAO, categoryDAO, productDAO, favoriteDAO,
                            openProductDetail, openCatalogByCategory, showPcBuilder,
                            msg -> {
                                openAuth.accept(msg, null);
                                rebuildHomeRef[0].run();
                            },
                            homeFooter
                    ),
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
        header.setOnCategorySelect(openCatalogByCategory);
        header.setOnBrandSelect(brand -> {
            catalogFilterPanel.openWithBrand(brand);
            navigateTo.accept("CATALOG", true);
        });
        header.setOnSearchBarOpen(seedText -> searchOverlay.showOverlay(seedText));
        header.setOnSearch(query -> {
            searchOverlay.recordSearchQuery(query);
            catalogFilterPanel.openWithSearch(query);
            header.clearSearch();
            navigateTo.accept("CATALOG", true);
        });

        // 4a. Tek Pencere Spotlight Arama Katmanı (LunenSearchOverlay) Bağlantıları
        searchOverlay.setOnProductSelect(openProductDetail);
        searchOverlay.setOnSubmitCriteria(criteria -> {
            catalogFilterPanel.openWithCriteria(criteria);
            navigateTo.accept("CATALOG", true);
        });

        // 4b. Katalog Arama & Filtreleme Bağlantıları
        catalogFilterPanel.setOnBack(goBack);
        catalogFilterPanel.setOnProductSelect(openProductDetail);
        catalogFilterPanel.setOnFavoriteChanged(rebuildHomeRef[0]);
        catalogFilterPanel.setOnAuthRequired(msg -> openAuth.accept(msg, "CATALOG"));
        catalogFilterPanel.setOnSearchRecorded(searchOverlay::recordSearchQuery);

        // 5. Ürün Detay Bağlantıları
        detailPanel.setOnBack(goBack);
        detailPanel.setOnCartCountChanged(header::setCartCount);
        detailPanel.setOnFavoriteChanged(rebuildHomeRef[0]);
        detailPanel.setOnAuthRequired(msg -> openAuth.accept(msg, null));

        // 6. Sepet & Adres Formu Bağlantıları
        cartPanel.setOnBack(goBack);
        cartPanel.setOnCartCountChanged(header::setCartCount);
        cartPanel.setOnProductClick(productId -> {
            Product target = productDAO.getProductById(productId);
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

        // 7. Canlı Ödeme & Sipariş Oluşturma (Taraf B CheckoutFacade eklendiğinde tek satırla devredilebilir)
        checkoutPanel.setOnBackToCart(goBack);
        checkoutPanel.setOnCheckoutSubmit((payment, address, note, items, sub, ship, grand) -> {
            User activeUser = SessionManager.getInstance().getCurrentUser();
            try {
                Order order = new Order();
                order.setUserId(activeUser.getId());
                order.setSubtotalAmount(sub);
                order.setShippingFee(ship);
                order.setTotalAmount(grand);
                order.setShippingAddressTitle(address.getTitle());
                order.setShippingAddress(
                        address.getRecipientFullName() + " (" + address.getPhone() + ") — " + address.getFormattedAddress()
                );
                order.setOrderNote(note);
                order.setPaymentMethod(payment instanceof CreditCardPayment ? "KART" : "IBAN");
                order.setPaymentRef(payment.getPaymentReference());
                order.setStatus(OrderStatus.CREATED);

                List<OrderItem> orderItems = new ArrayList<>();
                for (CartItem ci : items) {
                    OrderItem oi = new OrderItem();
                    oi.setVariantId(ci.getVariantId());
                    oi.setProductName(ci.getProductName());
                    oi.setVariantName(ci.getVariantName());
                    oi.setQuantity(ci.getQuantity());
                    oi.setUnitPrice(ci.getUnitPrice());
                    oi.setBundleName(ci.getBundleName());
                    orderItems.add(oi);
                }

                int orderId = orderDAO.createOrder(order, orderItems);

                // Stok düşümü ve kritik stok (<10) uyarısı
                for (OrderItem oi : orderItems) {
                    productDAO.changeVariantStock(oi.getVariantId(), -oi.getQuantity());
                    ProductVariant updatedVariant = productDAO.getVariantById(oi.getVariantId());
                    if (updatedVariant != null && updatedVariant.getStock() < 10) {
                        notificationDAO.addNotification(new Notification(
                                orderId,
                                null,
                                "STOCK_ALERT",
                                "Kritik stok uyarısı: " + oi.getProductName() + " (" + oi.getVariantName()
                                        + ") kalan stok: " + updatedVariant.getStock()
                        ));
                    }
                }

                // Başlangıç durum geçmişi ve müşteri sipariş bildirimi
                orderDAO.addStatusHistory(new OrderStatusHistory(
                        orderId, null, OrderStatus.CREATED.name(), activeUser.getId()
                ));
                notificationDAO.addNotification(new Notification(
                        orderId,
                        activeUser.getId(),
                        "CUSTOMER",
                        "#" + orderId + " numaralı siparişiniz başarıyla oluşturuldu ("
                                + LunenTheme.formatPrice(grand) + " · Referans: " + payment.getPaymentReference() + ")."
                ));

                cartDAO.clearCart(activeUser.getId());
                syncHeaderWithSession.run();
                rebuildHomeRef[0].run();

                String methodDisplay = (payment instanceof CreditCardPayment)
                        ? "Kredi / Banka Kartı"
                        : "Havale / EFT (IBAN)";
                navHistory.clear();
                checkoutPanel.showOrderSuccess(orderId, grand, methodDisplay);
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(
                        frame,
                        ex.getMessage() != null ? ex.getMessage() : "Sipariş oluşturulurken bir hata oluştu.",
                        "Sipariş Hatası",
                        JOptionPane.WARNING_MESSAGE
                );
            }
        });
        checkoutPanel.setOnGoToOrders(() -> {
            navHistory.clear();
            navigateTo.accept("ACCOUNT", false);
            accountPanel.selectTab(AccountPanel.TAB_ORDERS);
        });
        checkoutPanel.setOnContinueShopping(showHome);

        // 8. Hesabım (Siparişlerim & Bildirimlerim Köprüleri)
        accountPanel.setOrdersBridge(new AccountPanel.OrdersBridge() {
            @Override
            public List<Order> getOrdersForUser(int userId) {
                return orderDAO.getOrdersByUserId(userId);
            }

            @Override
            public List<OrderStatusHistory> getStatusHistory(int orderId) {
                return orderDAO.getStatusHistory(orderId);
            }

            @Override
            public void cancelOrder(Order order) {
                if (order.getStatus() != OrderStatus.CREATED && order.getStatus() != OrderStatus.APPROVED) {
                    throw new IllegalStateException("Bu aşamadaki sipariş iptal edilemez.");
                }
                User active = SessionManager.getInstance().getCurrentUser();
                OrderStatus oldStatus = order.getStatus();

                orderDAO.updateOrderStatus(order.getId(), OrderStatus.CANCELLED);

                // İptal edilen siparişteki tüm varyant stoklarını geri yükle
                List<OrderItem> itemsToRestore = order.getItems() != null && !order.getItems().isEmpty()
                        ? order.getItems()
                        : orderDAO.getOrderItems(order.getId());
                for (OrderItem oi : itemsToRestore) {
                    productDAO.changeVariantStock(oi.getVariantId(), oi.getQuantity());
                }

                orderDAO.addStatusHistory(new OrderStatusHistory(
                        order.getId(), oldStatus.name(), OrderStatus.CANCELLED.name(), active.getId()
                ));
                notificationDAO.addNotification(new Notification(
                        order.getId(),
                        order.getUserId(),
                        "CUSTOMER",
                        "#" + order.getId() + " numaralı siparişiniz iptal edildi ve ürün stokları iade edildi."
                ));
                rebuildHomeRef[0].run();
            }
        });

        accountPanel.setNotificationsBridge(userId -> {
            SessionManager sm = SessionManager.getInstance();
            if (!sm.isLoggedIn() || sm.getCurrentUser().getId() != userId) {
                return Collections.emptyList();
            }
            return notificationDAO.getNotificationsByUserId(userId);
        });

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
                catalogFilterPanel.getFooter(),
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
        pageHost.add(catalogFilterPanel, "CATALOG");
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

    private static JPanel buildHomeView(JFrame frame, BannerDAO bannerDAO,
                                        CategoryDAO categoryDAO, ProductDAO productDAO, FavoriteDAO favoriteDAO,
                                        Consumer<Product> openDetail, Consumer<Category> openCategory,
                                        Runnable openPcBuilder, Consumer<String> onAuthRequired,
                                        LunenFooter footer) {
        LunenComponents.ResponsivePageContainer page = new LunenComponents.ResponsivePageContainer(1280);
        List<Category> categories = loadOrderedCategories(categoryDAO);

        // 1. Canlı Hero Banner (BannerDAO)
        List<Banner> activeBanners = bannerDAO.getActiveBanners();
        List<LunenHeroBanner.HeroSlide> slides = new ArrayList<>();
        for (Banner banner : activeBanners) {
            Runnable slideAction = resolveBannerAction(banner, categories, productDAO, openDetail, openCategory, openPcBuilder);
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

        // 2. Canlı Kategori Şeridi (CategoryDAO)
        LunenCategoryStrip catStrip = new LunenCategoryStrip();
        catStrip.setCategories(categories);
        catStrip.setOnCategorySelect(openCategory);
        page.addSection(catStrip, 26);

        SessionManager sm = SessionManager.getInstance();
        Set<Integer> favIds = (sm.isLoggedIn() && sm.hasPermission(Permission.SHOP_AND_INTERACT))
                ? favoriteDAO.getFavoriteProductIds(sm.getCurrentUser().getId())
                : Collections.emptySet();

        // 3. Canlı Vitrin Rafları (ProductDAO — PC bileşenleri hariç mağaza ürünleri)
        List<Product> newestRaw = productDAO.getNewestActiveProducts(30);
        List<Product> newestStoreProducts = new ArrayList<>();
        for (Product p : newestRaw) {
            if (p.getPcPartType() == null || p.getPcPartType().isBlank()) {
                newestStoreProducts.add(p);
                if (newestStoreProducts.size() == 6) break;
            }
        }
        if (!newestStoreProducts.isEmpty()) {
            LunenProductShelf newestShelf = new LunenProductShelf("En Yeni Ürünler", "Tümünü Gör", () -> openCategory.accept(null));
            newestShelf.setCards(buildCards(frame, productDAO, favoriteDAO, favIds, openDetail, onAuthRequired, newestStoreProducts));
            page.addSection(newestShelf, 28);
        }

        List<Product> allActive = productDAO.getAllProducts(true);
        List<Product> recommended = new ArrayList<>();
        for (Product p : allActive) {
            if (p.getPcPartType() == null || p.getPcPartType().isBlank()) {
                recommended.add(p);
            }
        }
        recommended.sort(Comparator.comparingDouble(Product::getAverageRating).reversed()
                .thenComparingInt(Product::getReviewCount).reversed()
                .thenComparingInt(Product::getId));
        if (recommended.size() > 6) {
            recommended = recommended.subList(0, 6);
        }
        if (!recommended.isEmpty()) {
            LunenProductShelf recommendedShelf = new LunenProductShelf("Sizin İçin Önerilenler", null, null);
            recommendedShelf.setCards(buildCards(frame, productDAO, favoriteDAO, favIds, openDetail, onAuthRequired, recommended));
            page.addSection(recommendedShelf, 30);
        }

        // 4. Kategori Bazlı Canlı Raflar
        for (Category cat : categories) {
            if ("PC Bileşenleri".equalsIgnoreCase(cat.getName())) {
                continue; // PC bileşenleri Kendi PC'ni Topla ve Kategori/Arama kataloğunda gösterilir
            }
            List<Product> catProducts = productDAO.searchActiveProducts(null, cat.getId(), null, null);
            if (catProducts.isEmpty()) continue;
            if (catProducts.size() > 6) {
                catProducts = catProducts.subList(0, 6);
            }
            LunenProductShelf catShelf = new LunenProductShelf(
                    cat.getName(),
                    "Tümünü Gör",
                    () -> openCategory.accept(cat)
            );
            catShelf.setCards(buildCards(frame, productDAO, favoriteDAO, favIds, openDetail, onAuthRequired, catProducts));
            page.addSection(catShelf, 26);
        }

        page.setFooter(footer);

        JPanel wrapper = new JPanel(new BorderLayout());
        wrapper.add(LunenComponents.createCleanScrollPane(page), BorderLayout.CENTER);
        return wrapper;
    }

    private static List<LunenProductCard> buildCards(JFrame frame, ProductDAO productDAO, FavoriteDAO favoriteDAO,
                                                     Set<Integer> favIds, Consumer<Product> openDetail,
                                                     Consumer<String> onAuthRequired, List<Product> products) {
        List<LunenProductCard> cards = new ArrayList<>();
        for (Product p : products) {
            if (p == null) continue;
            Integer lowStock = computeMinPositiveVariantStock(productDAO, p.getId());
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

    private static Integer computeMinPositiveVariantStock(ProductDAO productDAO, int productId) {
        List<ProductVariant> variants = productDAO.getVariantsByProductId(productId, true);
        int totalStock = 0;
        int minStock = Integer.MAX_VALUE;
        for (ProductVariant v : variants) {
            totalStock += Math.max(0, v.getStock());
            if (v.getStock() > 0 && v.getStock() < minStock) {
                minStock = v.getStock();
            }
        }
        if (!variants.isEmpty() && totalStock == 0) {
            return 0;
        }
        return (minStock > 0 && minStock < 10) ? minStock : null;
    }

    private static Runnable resolveBannerAction(Banner banner, List<Category> categories, ProductDAO productDAO,
                                                Consumer<Product> openDetail, Consumer<Category> openCategory,
                                                Runnable openPcBuilder) {
        if (banner == null || banner.getTargetType() == null) {
            return null;
        }
        return switch (banner.getTargetType()) {
            case Banner.TARGET_PC_BUILDER -> openPcBuilder;
            case Banner.TARGET_PRODUCT -> {
                Integer targetId = banner.getTargetId();
                yield targetId != null ? () -> {
                    Product prod = productDAO.getProductById(targetId);
                    if (prod != null) openDetail.accept(prod);
                } : null;
            }
            case Banner.TARGET_CATEGORY -> {
                Integer targetId = banner.getTargetId();
                Category matched = categories.stream()
                        .filter(c -> targetId != null && c.getId() == targetId)
                        .findFirst()
                        .orElse(null);
                yield matched != null ? () -> openCategory.accept(matched) : null;
            }
            default -> null;
        };
    }

    private static List<Category> loadOrderedCategories(CategoryDAO categoryDAO) {
        List<Category> cats = new ArrayList<>(categoryDAO.getAllCategories());
        cats.sort(Comparator.comparingInt(Category::getId));
        return cats;
    }

    private static List<String> loadActiveBrands(ProductDAO productDAO) {
        Set<String> brands = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        for (Product p : productDAO.getAllProducts(true)) {
            if (p.getBrand() != null && !p.getBrand().isBlank()) {
                brands.add(p.getBrand().trim());
            }
        }
        return new ArrayList<>(brands);
    }

    private static Map<String, List<ProductVariant>> loadPcPartsViaProductDAO(ProductDAO productDAO) {
        Map<String, List<ProductVariant>> grouped = new LinkedHashMap<>();
        for (String partType : CustomPCBuilder.REQUIRED_PARTS) {
            List<ProductVariant> variants = productDAO.getActiveVariantsByPartType(partType);
            for (ProductVariant v : variants) {
                if (v.getImagePath() == null || v.getImagePath().isBlank()) {
                    Product parent = productDAO.getProductById(v.getProductId());
                    if (parent != null) {
                        v.setImagePath(parent.getImagePath());
                    }
                }
            }
            grouped.put(partType, variants);
        }
        return grouped;
    }
}
