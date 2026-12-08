INSERT OR IGNORE INTO roles (code, display_name) VALUES
('CUSTOMER', 'Müşteri'),
('EDITOR', 'Kampanya Editörü'),
('PRODUCT_MANAGER', 'Katalog Yöneticisi'),
('ORDER_OPERATOR', 'Sipariş Operatörü'),
('ADMIN', 'Sistem Yöneticisi');

-- Kategoriler (9 Kategori: Gamepad ve Koltuk dahil)
INSERT OR IGNORE INTO categories (id, name, description, image_path) VALUES
(1, 'Mouse', 'Hafif kablosuz ve kablolu oyuncu fareleri', 'images/cat_mouse.png'),
(2, 'Klavye', 'Manyetik switch ve mekanik oyuncu klavyeleri', 'images/cat_keyboard.png'),
(3, 'Kulaklık', 'Düşük gecikmeli gaming kulaklıklar', 'images/cat_headset.png'),
(4, 'Mousepad', 'Hız ve kontrol odaklı e-spor mousepadleri', 'images/cat_mousepad.png'),
(5, 'Monitör', 'Yüksek yenileme hızlı gaming monitörler', 'images/cat_monitor.png'),
(6, 'Gamepad', 'Hall Effect analoglu kablosuz oyun kolları', 'images/cat_gamepad.png'),
(7, 'Koltuk', 'Ergonomik kumaş ve deri oyuncu koltukları', 'images/cat_chair.png'),
(8, 'Masaüstü PC', 'Hazır oyuncu sistemleri ve kendi PC''ni topla', 'images/cat_pc.png'),
(9, 'PC Bileşenleri', 'İşlemci, ekran kartı, anakart, RAM, SSD ve kasa/PSU', 'images/cat_parts.png');

-- Ana Ürünler (1-6 & 19-20: Mağaza Ürünleri, 7-18: PC Bileşenleri)
INSERT OR IGNORE INTO products (id, category_id, brand, name, description, image_path, is_active, pc_part_type, created_at) VALUES
(1, 1, 'Wraith', 'Wraith W1 Wireless Mouse', '54g ultra hafif kablosuz e-spor faresi, 8000Hz polling rate desteği.', 'images/mouse_w1_black.png', 1, NULL, '2026-12-06 18:00:00'),
(2, 4, 'LUNEN', 'Lunen Aim Pro Mousepad', 'Pürüzsüz hibrit dokuma yüzey, dikişli düşük profil kenar.', 'images/mousepad_black.png', 1, NULL, '2026-12-05 14:00:00'),
(3, 2, 'LUNEN', 'Lunen K65 HE Manyetik Klavye', '%65 kompakt düzen, Rapid Trigger destekli Hall Effect manyetik switch.', 'images/keyboard_k65.png', 1, NULL, '2026-12-07 10:30:00'),
(4, 3, 'LUNEN', 'Lunen Pulse Wireless Kulaklık', '2.4GHz düşük gecikmeli kablosuz bağlantı, 50mm sürücü ve çıkarılabilir mikrofon.', 'images/headset_pulse.png', 1, NULL, '2026-12-04 12:00:00'),
(5, 5, 'LUNEN', 'Lunen Vision 27" Gaming Monitör', '27 inç QHD Fast IPS panel, 1ms GtG tepki süresi.', 'images/monitor_27.png', 1, NULL, '2026-12-03 16:00:00'),
(6, 8, 'LUNEN', 'LUNEN Nova Ready-1 Hazır Sistem', 'Ryzen 5 7500F, RTX 4060 Ti, 16GB DDR5 RAM, 1TB NVMe SSD kurulu hazır sistem.', 'images/pc_nova.png', 1, NULL, '2026-12-07 09:00:00'),
(7, 9, 'AMD', 'AMD Ryzen 5 7500F İşlemci', '6 Çekirdek 12 İzlek, 5.0 GHz Boost, AM5 Soket.', 'images/part_cpu_r5.png', 1, 'CPU', '2026-11-20 10:00:00'),
(8, 9, 'AMD', 'AMD Ryzen 7 7800X3D İşlemci', '8 Çekirdek 16 İzlek, 3D V-Cache, AM5 Soket.', 'images/part_cpu_r7.png', 1, 'CPU', '2026-11-21 10:00:00'),
(9, 9, 'NVIDIA', 'NVIDIA RTX 4060 Ti 8GB Ekran Kartı', 'DLSS 3 destekli çift fanlı performans ekran kartı.', 'images/part_gpu_4060ti.png', 1, 'GPU', '2026-11-22 10:00:00'),
(10, 9, 'NVIDIA', 'NVIDIA RTX 4070 Super 12GB Ekran Kartı', 'QHD ve 4K oyunculuk için yüksek performanslı RTX 4070 Super.', 'images/part_gpu_4070s.png', 1, 'GPU', '2026-11-23 10:00:00'),
(11, 9, 'MSI', 'MSI B650M Pro AM5 Anakart', 'Micro-ATX, DDR5 desteği, PCIe 4.0 M.2 yuvası.', 'images/part_mb_msi.png', 1, 'MOTHERBOARD', '2026-11-24 10:00:00'),
(12, 9, 'ASUS', 'ASUS TUF Gaming B650-Plus Anakart', 'ATX, güçlendirilmiş VRM soğutma, Wi-Fi 6 ve DDR5.', 'images/part_mb_asus.png', 1, 'MOTHERBOARD', '2026-11-25 10:00:00'),
(13, 9, 'Corsair', 'Corsair Vengeance 16GB DDR5 6000MHz RAM', 'Tek modül 16GB DDR5 CL36 yüksek hızlı bellek.', 'images/part_ram_corsair.png', 1, 'RAM', '2026-11-26 10:00:00'),
(14, 9, 'G.Skill', 'G.Skill Trident Z5 16GB DDR5 6400MHz RAM', 'Tek modül 16GB DDR5 CL32 düşük gecikmeli bellek.', 'images/part_ram_gskill.png', 1, 'RAM', '2026-11-27 10:00:00'),
(15, 9, 'Samsung', 'Samsung 990 Evo 1TB NVMe M.2 SSD', '5000 MB/s okuma hızına ulaşan güvenilir NVMe depolama.', 'images/part_ssd_samsung.png', 1, 'SSD', '2026-11-28 10:00:00'),
(16, 9, 'Kingston', 'Kingston KC3000 2TB NVMe M.2 SSD', '7000 MB/s PCIe 4.0 yüksek kapasiteli NVMe SSD.', 'images/part_ssd_kingston.png', 1, 'SSD', '2026-11-29 10:00:00'),
(17, 9, 'NZXT', 'NZXT H5 Flow + 750W 80+ Gold Kasa & PSU', 'Yüksek hava akışlı mesh ön panel ve 750W modüler güç kaynağı.', 'images/part_case_nzxt.png', 1, 'CASE_PSU', '2026-11-30 10:00:00'),
(18, 9, 'Lian Li', 'Lian Li Lancool 216 + 850W 80+ Gold Kasa & PSU', 'Geniş iç hacimli oyuncu kasası ve 850W Gold güç kaynağı.', 'images/part_case_lianli.png', 1, 'CASE_PSU', '2026-12-01 10:00:00'),
(19, 6, '8BitDo', '8BitDo Ultimate 2C Wireless Gamepad', 'Drift önleyici Hall Effect analoglar, 1000Hz kablosuz dongle ve ekstra omuz tuşları.', 'images/gamepad_black.png', 1, NULL, '2026-12-07 13:00:00'),
(20, 7, 'LUNEN', 'Lunen Aero Ergonomik Oyuncu Koltuğu', '4D ayarlanabilir kolçak, terletmeyen nefes alan kumaş ve bel desteği.', 'images/chair_anthracite.png', 1, NULL, '2026-12-07 15:00:00');

-- Dinamik Seçenek Grupları
INSERT OR IGNORE INTO product_options (id, product_id, option_name) VALUES
(1, 1, 'Renk'),
(2, 1, 'Switch'),
(3, 2, 'Boyut'),
(4, 2, 'Renk'),
(5, 3, 'Renk'),
(6, 5, 'Yenileme Hızı'),
(7, 19, 'Renk'),
(8, 20, 'Kaplama');

-- Seçenek Değerleri
INSERT OR IGNORE INTO product_option_values (id, option_id, value_name) VALUES
(1, 1, 'Beyaz - Gri'),
(2, 1, 'Siyah - Gri'),
(3, 1, 'Mavi - Beyaz'),
(4, 1, 'Freestyle [Yan Tuşsuz]'),
(5, 1, 'Freestyle [Yan Tuşlu]'),
(6, 2, 'TTC Optical'),
(7, 2, 'Omron Optical'),
(8, 3, 'XL (490x420 mm)'),
(9, 3, 'XXL (900x400 mm)'),
(10, 4, 'Siyah'),
(11, 4, 'Beyaz'),
(12, 5, 'Karbon Siyah'),
(13, 5, 'Ay Beyazı'),
(14, 6, '180 Hz IPS'),
(15, 6, '240 Hz IPS'),
(16, 7, 'Mat Siyah'),
(17, 7, 'Buz Beyazı'),
(18, 8, 'Kumaş - Antrasit'),
(19, 8, 'Suni Deri - Siyah');

-- Ürün Varyantları
INSERT OR IGNORE INTO product_variants (id, product_id, display_name, price, stock, image_path, is_active) VALUES
(1, 1, 'Beyaz - Gri / TTC Optical', 3699.00, 15, 'images/mouse_w1_white.png', 1),
(2, 1, 'Siyah - Gri / TTC Optical', 3699.00, 8, 'images/mouse_w1_black.png', 1),
(3, 1, 'Mavi - Beyaz / TTC Optical', 3799.00, 12, 'images/mouse_w1_blue.png', 1),
(4, 1, 'Freestyle [Yan Tuşsuz] / TTC Optical', 3899.00, 5, 'images/mouse_w1_freestyle.png', 1),
(5, 1, 'Freestyle [Yan Tuşlu] / TTC Optical', 3999.00, 0, 'images/mouse_w1_freestyle.png', 1),
(6, 1, 'Freestyle [Yan Tuşsuz] / Omron Optical', 4099.00, 0, 'images/mouse_w1_freestyle.png', 1),
(7, 2, 'XL (490x420 mm) / Siyah', 849.00, 20, 'images/mousepad_black.png', 1),
(8, 2, 'XL (490x420 mm) / Beyaz', 899.00, 6, 'images/mousepad_white.png', 1),
(9, 2, 'XXL (900x400 mm) / Siyah', 1099.00, 14, 'images/mousepad_black.png', 1),
(10, 2, 'XXL (900x400 mm) / Beyaz', 1149.00, 0, 'images/mousepad_white.png', 1),
(11, 3, 'Karbon Siyah', 4499.00, 11, 'images/keyboard_k65.png', 1),
(12, 3, 'Ay Beyazı', 4699.00, 4, 'images/keyboard_k65_white.png', 1),
(13, 4, 'Standart', 3299.00, 18, 'images/headset_pulse.png', 1),
(14, 5, '180 Hz IPS', 7999.00, 9, 'images/monitor_27.png', 1),
(15, 5, '240 Hz IPS', 10499.00, 5, 'images/monitor_27.png', 1),
(16, 6, 'Standart', 42999.00, 6, 'images/pc_nova.png', 1),
(17, 7, 'Standart', 6499.00, 15, 'images/part_cpu_r5.png', 1),
(18, 8, 'Standart', 15999.00, 7, 'images/part_cpu_r7.png', 1),
(19, 9, 'Standart', 16499.00, 12, 'images/part_gpu_4060ti.png', 1),
(20, 10, 'Standart', 26999.00, 5, 'images/part_gpu_4070s.png', 1),
(21, 11, 'Standart', 5499.00, 14, 'images/part_mb_msi.png', 1),
(22, 12, 'Standart', 7899.00, 8, 'images/part_mb_asus.png', 1),
(23, 13, 'Standart', 2299.00, 25, 'images/part_ram_corsair.png', 1),
(24, 14, 'Standart', 2699.00, 16, 'images/part_ram_gskill.png', 1),
(25, 15, 'Standart', 3199.00, 20, 'images/part_ssd_samsung.png', 1),
(26, 16, 'Standart', 5899.00, 9, 'images/part_ssd_kingston.png', 1),
(27, 17, 'Standart', 6299.00, 10, 'images/part_case_nzxt.png', 1),
(28, 18, 'Standart', 8499.00, 6, 'images/part_case_lianli.png', 1),
(29, 19, 'Mat Siyah', 2199.00, 14, 'images/gamepad_black.png', 1),
(30, 19, 'Buz Beyazı', 2299.00, 7, 'images/gamepad_white.png', 1),
(31, 20, 'Kumaş - Antrasit', 8999.00, 8, 'images/chair_anthracite.png', 1),
(32, 20, 'Suni Deri - Siyah', 9499.00, 5, 'images/chair_black.png', 1);

-- Varyant <-> Seçenek Değeri Eşleştirmeleri
INSERT OR IGNORE INTO variant_option_values (variant_id, option_value_id) VALUES
(1, 1), (1, 6),
(2, 2), (2, 6),
(3, 3), (3, 6),
(4, 4), (4, 6),
(5, 5), (5, 6),
(6, 4), (6, 7),
(7, 8), (7, 10),
(8, 8), (8, 11),
(9, 9), (9, 10),
(10, 9), (10, 11),
(11, 12),
(12, 13),
(14, 14),
(15, 15),
(29, 16),
(30, 17),
(31, 18),
(32, 19);

-- Test Müşterisi için Örnek Kayıtlı Adresler
INSERT OR IGNORE INTO user_addresses (id, user_id, title, first_name, last_name, email, phone, city, district, neighborhood, full_address, is_default) VALUES
(1, (SELECT id FROM users WHERE email = 'musteri@lunen.com'), 'Ev Adresim', 'Test', 'Müşteri', 'musteri@lunen.com', '05000000002', 'Kırklareli', 'Merkez', 'Karakaş Mah.', 'İstasyon Cad. No:12 Daire:4', 1),
(2, (SELECT id FROM users WHERE email = 'musteri@lunen.com'), 'Üniversite Kampüs', 'Test', 'Müşteri', 'musteri@lunen.com', '05000000002', 'Kırklareli', 'Merkez', 'Kayalı Kampüsü', 'Mühendislik Fakültesi Binası', 0);

-- Doğrulanmış Alıcı Yorumları ve Sipariş Takip Testi için Örnek Teslim Edilmiş Sipariş
INSERT OR IGNORE INTO orders (id, user_id, subtotal_amount, shipping_fee, total_amount, shipping_address_title, shipping_address, order_note, payment_method, payment_ref, status, created_at) VALUES
(1, (SELECT id FROM users WHERE email = 'musteri@lunen.com'), 4548.00, 0.00, 4548.00, 'Ev Adresim', 'Karakaş Mah. İstasyon Cad. No:12 Daire:4, Merkez / Kırklareli', 'Gelmeden önce arayabilirsiniz.', 'KART', 'KART-DEMO2026', 'DELIVERED', '2026-12-02 14:20:00');

INSERT OR IGNORE INTO order_items (id, order_id, variant_id, product_name, variant_name, quantity, unit_price, bundle_name) VALUES
(1, 1, 1, 'Wraith W1 Wireless Mouse', 'Beyaz - Gri / TTC Optical', 1, 3699.00, NULL),
(2, 1, 7, 'Lunen Aim Pro Mousepad', 'XL (490x420 mm) / Siyah', 1, 849.00, NULL);

INSERT OR IGNORE INTO order_status_history (id, order_id, old_status, new_status, changed_by_user_id, changed_at) VALUES
(1, 1, NULL, 'CREATED', (SELECT id FROM users WHERE email = 'musteri@lunen.com'), '2026-12-02 14:20:00'),
(2, 1, 'CREATED', 'APPROVED', (SELECT id FROM users WHERE email = 'admin@lunen.com'), '2026-12-02 14:45:00'),
(3, 1, 'APPROVED', 'SHIPPED', (SELECT id FROM users WHERE email = 'admin@lunen.com'), '2026-12-03 10:15:00'),
(4, 1, 'SHIPPED', 'DELIVERED', (SELECT id FROM users WHERE email = 'admin@lunen.com'), '2026-12-04 16:30:00');

-- Örnek Favoriler
INSERT OR IGNORE INTO favorites (user_id, product_id) VALUES
((SELECT id FROM users WHERE email = 'musteri@lunen.com'), 1),
((SELECT id FROM users WHERE email = 'musteri@lunen.com'), 3);

-- Örnek Doğrulanmış Alıcı Yorumları (Vitrinde yıldız puanlarının görünmesi için)
INSERT OR IGNORE INTO product_reviews (id, product_id, user_id, rating, comment, created_at) VALUES
(1, 1, (SELECT id FROM users WHERE email = 'musteri@lunen.com'), 5, '54 gram ağırlığı FPS oyunlarında gerçekten fark yaratıyor, kablosuz gecikme hissi sıfır.', '2026-12-05 11:00:00'),
(2, 2, (SELECT id FROM users WHERE email = 'musteri@lunen.com'), 5, 'Yüzey akıcılığı çok dengeli, dikişli kenarları bileği hiç rahatsız etmiyor.', '2026-12-05 11:10:00');

INSERT OR IGNORE INTO users (full_name, email, password_hash, phone, address, role)
SELECT 'Selin Demir', 'editor@lunen.com', password_hash, '05320000010', 'LUNEN Merkez', 'EDITOR'
FROM users WHERE email = 'admin@lunen.com' LIMIT 1;

INSERT OR IGNORE INTO users (full_name, email, password_hash, phone, address, role)
SELECT 'Kaan Yılmaz', 'katalog@lunen.com', password_hash, '05320000011', 'LUNEN Merkez', 'PRODUCT_MANAGER'
FROM users WHERE email = 'admin@lunen.com' LIMIT 1;

INSERT OR IGNORE INTO users (full_name, email, password_hash, phone, address, role)
SELECT 'Mert Kaya', 'operasyon@lunen.com', password_hash, '05320000012', 'LUNEN Depo', 'ORDER_OPERATOR'
FROM users WHERE email = 'admin@lunen.com' LIMIT 1;

INSERT OR IGNORE INTO banners (id, title, subtitle, image_path, target_type, target_id, display_order, is_active, created_by) VALUES
(1, 'KENDİ PC''Nİ TOPLA', '6 temel bileşeni özgürce seç, anlık fiyatla kendi oyun sistemini oluştur.', 'images/banner_pc.png', 'PC_BUILDER', NULL, 1, 1, (SELECT id FROM users WHERE email = 'editor@lunen.com')),
(2, 'WRAITH W1 WIRELESS SERİSİ', '54g ultra hafif gövde ve 8000Hz polling rate ile rekabette öne geç.', 'images/banner_mouse.png', 'PRODUCT', 1, 2, 1, (SELECT id FROM users WHERE email = 'editor@lunen.com')),
(3, '1.500 TL ÜZERİ ÜCRETSİZ KARGO', 'Tüm klavye, mouse, monitör ve oyuncu koltuklarında hızlı gönderim.', 'images/banner_shipping.png', 'NONE', NULL, 3, 1, (SELECT id FROM users WHERE email = 'admin@lunen.com'));