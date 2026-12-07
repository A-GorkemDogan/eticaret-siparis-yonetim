package com.lunen;

import com.lunen.db.DatabaseInitializer;
import com.lunen.model.Category;
import com.lunen.model.Product;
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
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.util.ArrayList;
import java.util.List;

public class Main {

    public static void main(String[] args) {
        LunenTheme.apply();
        DatabaseInitializer.initialize();
        SwingUtilities.invokeLater(Main::showHomePreview);
    }

    private static void showHomePreview() {
        JFrame frame = new JFrame("LUNEN — Ana Sayfa Önizleme");
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.setMinimumSize(new Dimension(820, 620));
        frame.setSize(1280, 820);
        frame.setLocationRelativeTo(null);
        frame.setLayout(new BorderLayout());

        List<Category> cats = List.of(
                new Category(1, "Mouse", "Hafif kablosuz oyuncu fareleri", "images/cat_mouse.png"),
                new Category(2, "Klavye", "Manyetik ve mekanik klavyeler", "images/cat_keyboard.png"),
                new Category(3, "Mousepad", "E-spor hız ve kontrol yüzeyleri", "images/cat_mousepad.png"),
                new Category(4, "Masaüstü PC", "Hazır sistemler ve PC toplama", "images/cat_pc.png"),
                new Category(5, "Kulaklık", "Düşük gecikmeli gaming ses", "images/cat_headset.png"),
                new Category(6, "Monitör", "Yüksek Hz IPS gaming paneller", "images/cat_monitor.png"),
                new Category(7, "Gamepad", "Hall Effect kablosuz kollar", "images/cat_gamepad.png"),
                new Category(8, "Koltuk", "Ergonomik oyuncu koltukları", "images/cat_chair.png"),
                new Category(9, "PC Bileşenleri", "CPU, GPU, RAM, SSD, Kasa", "images/cat_parts.png")
        );

        List<String> brands = List.of(
                "8BitDo", "AMD", "ASUS", "Corsair", "G.Skill",
                "Kingston", "Lian Li", "LUNEN", "MSI", "NVIDIA",
                "NZXT", "Samsung", "Wraith"
        );

        // 1. Ortak Header
        LunenHeader header = new LunenHeader();
        header.setUserTooltip("Görkem");
        header.setCartCount(2);
        header.setCategories(cats);
        header.setBrands(brands);
        header.setOnCategorySelect(c -> JOptionPane.showMessageDialog(frame, "Kategori sayfası: " + c.getName()));
        header.setOnBrandSelect(b -> JOptionPane.showMessageDialog(frame, "Marka ürünleri: " + b));
        frame.add(header, BorderLayout.NORTH);

        // 2. Ortalı Responsive Sayfa Konteyneri
        LunenComponents.ResponsivePageContainer page = new LunenComponents.ResponsivePageContainer(1280);

        // 2A. Görsel Destekli Kampanya / Duyuru Banner'ı
        LunenHeroBanner heroBanner = new LunenHeroBanner();
        heroBanner.setSlides(List.of(
                new LunenHeroBanner.HeroSlide(
                        "KENDİ PC'Nİ TOPLA",
                        "6 temel bileşeni özgürce seç, anlık fiyatla kendi oyun sistemini oluştur.",
                        "images/banner_pc.png",
                        () -> JOptionPane.showMessageDialog(frame, "Kendi PC'ni Topla açılacak!")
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
        page.addSection(heroBanner, 20);

        // 2B. Simetrik Kategori Şeridi
        LunenCategoryStrip categoryStrip = new LunenCategoryStrip();
        categoryStrip.setCategories(cats);
        categoryStrip.setOnCategorySelect(c -> JOptionPane.showMessageDialog(frame, "Kategori açılacak: " + c.getName()));
        page.addSection(categoryStrip, 26);

        // 2C. Raf 1: En Yeni Ürünler (6 ürün)
        LunenProductShelf newestShelf = new LunenProductShelf("En Yeni Ürünler", null, null);
        newestShelf.setCards(buildPreviewCards(frame, List.of(
                sampleProduct(1, "Wraith", "Wraith W1 Wireless Mouse", 3699, 5.0, 14),
                sampleProduct(2, "LUNEN", "Lunen K65 HE Klavye", 4499, 4.9, 9),
                sampleProduct(3, "8BitDo", "8BitDo Ultimate 2C Gamepad", 2199, 4.8, 11),
                sampleProduct(4, "LUNEN", "Lunen Aero Oyuncu Koltuğu", 8999, 5.0, 6),
                sampleProduct(5, "LUNEN", "Lunen Aim Pro Mousepad", 849, 5.0, 22),
                sampleProduct(6, "LUNEN", "Lunen Vision 27\" 240Hz", 10499, 4.7, 5)
        )));
        page.addSection(newestShelf, 28);

        // 2D. Raf 2: Sizin İçin Önerilenler (6 ürün)
        LunenProductShelf recommendedShelf = new LunenProductShelf("Sizin İçin Önerilenler", null, null);
        recommendedShelf.setCards(buildPreviewCards(frame, List.of(
                sampleProduct(7, "LUNEN", "LUNEN Nova Ready-1 PC", 42999, 5.0, 4),
                sampleProduct(8, "LUNEN", "Lunen Pulse Wireless Kulaklık", 3299, 4.8, 12),
                sampleProduct(9, "Wraith", "Wraith W1 Freestyle Edition", 3899, 5.0, 7),
                sampleProduct(10, "NVIDIA", "RTX 4070 Super 12GB", 26999, 4.9, 8),
                sampleProduct(11, "AMD", "Ryzen 7 7800X3D İşlemci", 15999, 5.0, 19),
                sampleProduct(12, "Samsung", "990 Evo 1TB NVMe SSD", 3199, 4.9, 15)
        )));
        page.addSection(recommendedShelf, 30);

        // 2E. Dinamik Kategori Rafları (Gerçek uygulamada veritabanındaki her aktif kategori için otomatik oluşur)
        String[] previewShelfCats = {"Mouse", "Klavye", "Mousepad", "Kulaklık", "Monitör", "Gamepad", "Koltuk"};
        for (String catName : previewShelfCats) {
            LunenProductShelf catShelf = new LunenProductShelf(
                    catName,
                    "Tümünü Gör",
                    () -> JOptionPane.showMessageDialog(frame, catName + " kategorisinin tüm ürünleri açılacak.")
            );
            List<Product> catProducts = new ArrayList<>();
            for (int i = 1; i <= 6; i++) {
                catProducts.add(sampleProduct(100 + i, i % 2 == 0 ? "LUNEN" : "Wraith",
                        catName + " Serisi Model #" + i, 1499 + (i * 450), 4.6 + (i % 5) * 0.1, 3 + i));
            }
            catShelf.setCards(buildPreviewCards(frame, catProducts));
            page.addSection(catShelf, 28);
        }

        // 3. En Altta Tam Genişlikli Responsive Footer
        LunenFooter footer = new LunenFooter();
        footer.setOnContactClick(() -> JOptionPane.showMessageDialog(frame, "İletişim penceresi açılacak."));
        page.setFooter(footer);

        frame.add(LunenComponents.createCleanScrollPane(page), BorderLayout.CENTER);
        frame.setVisible(true);
    }

    private static List<LunenProductCard> buildPreviewCards(JFrame frame, List<Product> products) {
        List<LunenProductCard> cards = new ArrayList<>();
        for (int i = 0; i < products.size(); i++) {
            Product p = products.get(i);
            Integer lowStock = (i == 2) ? 5 : null; // Örnek kritik stok rozeti
            cards.add(new LunenProductCard(
                    p,
                    i == 0,
                    lowStock,
                    clicked -> JOptionPane.showMessageDialog(frame, clicked.getName() + " detay sayfası açılacak."),
                    (favProduct, state) -> {}
            ));
        }
        return cards;
    }

    private static Product sampleProduct(int id, String brand, String name, double price, double rating, int reviews) {
        Product p = new Product();
        p.setId(id);
        p.setBrand(brand);
        p.setName(name);
        p.setMinPrice(price);
        p.setAverageRating(Math.min(5.0, rating));
        p.setReviewCount(reviews);
        return p;
    }
}