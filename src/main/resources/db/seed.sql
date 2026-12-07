-- Kategoriler
INSERT OR IGNORE INTO categories (id, name, description) VALUES
(1, 'Mouse', 'Hafif kablosuz ve kablolu oyuncu fareleri'),
(2, 'Klavye', 'Manyetik switch ve mekanik oyuncu klavyeleri'),
(3, 'Kulaklık', 'Düşük gecikmeli gaming kulaklıklar'),
(4, 'Mousepad', 'Hız ve kontrol odaklı e-spor mousepadleri'),
(5, 'Monitör', 'Yüksek yenileme hızlı gaming monitörler'),
(6, 'Masaüstü PC', 'Hazır oyuncu sistemleri ve kendi PC''ni topla'),
(7, 'PC Bileşenleri', 'İşlemci, ekran kartı, anakart, RAM, SSD ve kasa/PSU');

-- Ana Ürünler (1-6: Mağaza Ürünleri, 7-18: PC Bileşenleri)
INSERT OR IGNORE INTO products (id, category_id, name, description, image_path, is_active, pc_part_type) VALUES
(1, 1, 'Wraith W1 Wireless Mouse', '54g ultra hafif kablosuz e-spor faresi, 8000Hz polling rate desteği.', 'images/mouse_w1_black.png', 1, NULL),
(2, 4, 'Lunen Aim Pro Mousepad', 'Pürüzsüz hibrit dokuma yüzey, dikişli düşük profil kenar.', 'images/mousepad_black.png', 1, NULL),
(3, 2, 'Lunen K65 HE Manyetik Klavye', '%65 kompakt düzen, Rapid Trigger destekli Hall Effect manyetik switch.', 'images/keyboard_k65.png', 1, NULL),
(4, 3, 'Lunen Pulse Wireless Kulaklık', '2.4GHz düşük gecikmeli kablosuz bağlantı, 50mm sürücü ve çıkarılabilir mikrofon.', 'images/headset_pulse.png', 1, NULL),
(5, 5, 'Lunen Vision 27" Gaming Monitör', '27 inç QHD Fast IPS panel, 1ms GtG tepki süresi.', 'images/monitor_27.png', 1, NULL),
(6, 6, 'LUNEN Nova Ready-1 Hazır Sistem', 'Ryzen 5 7500F, RTX 4060 Ti, 16GB DDR5 RAM, 1TB NVMe SSD kurulu hazır sistem.', 'images/pc_nova.png', 1, NULL),
(7, 7, 'AMD Ryzen 5 7500F İşlemci', '6 Çekirdek 12 İzlek, 5.0 GHz Boost, AM5 Soket.', 'images/part_cpu_r5.png', 1, 'CPU'),
(8, 7, 'AMD Ryzen 7 7800X3D İşlemci', '8 Çekirdek 16 İzlek, 3D V-Cache, AM5 Soket.', 'images/part_cpu_r7.png', 1, 'CPU'),
(9, 7, 'NVIDIA RTX 4060 Ti 8GB Ekran Kartı', 'DLSS 3 destekli çift fanlı performans ekran kartı.', 'images/part_gpu_4060ti.png', 1, 'GPU'),
(10, 7, 'NVIDIA RTX 4070 Super 12GB Ekran Kartı', 'QHD ve 4K oyunculuk için yüksek performanslı RTX 4070 Super.', 'images/part_gpu_4070s.png', 1, 'GPU'),
(11, 7, 'MSI B650M Pro AM5 Anakart', 'Micro-ATX, DDR5 desteği, PCIe 4.0 M.2 yuvası.', 'images/part_mb_msi.png', 1, 'MOTHERBOARD'),
(12, 7, 'ASUS TUF Gaming B650-Plus Anakart', 'ATX, güçlendirilmiş VRM soğutma, Wi-Fi 6 ve DDR5.', 'images/part_mb_asus.png', 1, 'MOTHERBOARD'),
(13, 7, 'Corsair Vengeance 16GB DDR5 6000MHz RAM', 'Tek modül 16GB DDR5 CL36 yüksek hızlı bellek.', 'images/part_ram_corsair.png', 1, 'RAM'),
(14, 7, 'G.Skill Trident Z5 16GB DDR5 6400MHz RAM', 'Tek modül 16GB DDR5 CL32 düşük gecikmeli bellek.', 'images/part_ram_gskill.png', 1, 'RAM'),
(15, 7, 'Samsung 990 Evo 1TB NVMe M.2 SSD', '5000 MB/s okuma hızına ulaşan güvenilir NVMe depolama.', 'images/part_ssd_samsung.png', 1, 'SSD'),
(16, 7, 'Kingston KC3000 2TB NVMe M.2 SSD', '7000 MB/s PCIe 4.0 yüksek kapasiteli NVMe SSD.', 'images/part_ssd_kingston.png', 1, 'SSD'),
(17, 7, 'NZXT H5 Flow + 750W 80+ Gold Kasa & PSU', 'Yüksek hava akışlı mesh ön panel ve 750W modüler güç kaynağı.', 'images/part_case_nzxt.png', 1, 'CASE_PSU'),
(18, 7, 'Lian Li Lancool 216 + 850W 80+ Gold Kasa & PSU', 'Geniş iç hacimli oyuncu kasası ve 850W Gold güç kaynağı.', 'images/part_case_lianli.png', 1, 'CASE_PSU');

-- Dinamik Seçenek Grupları
INSERT OR IGNORE INTO product_options (id, product_id, option_name) VALUES
(1, 1, 'Renk'),
(2, 1, 'Switch'),
(3, 2, 'Boyut'),
(4, 2, 'Renk'),
(5, 3, 'Renk'),
(6, 5, 'Yenileme Hızı');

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
(15, 6, '240 Hz IPS');

-- Ürün Varyantları (Stok < 10 ve Stok = 0 test senaryoları dahil)
INSERT OR IGNORE INTO product_variants (id, product_id, display_name, price, stock, image_path, is_active) VALUES
-- Mouse (Wraith W1)
(1, 1, 'Beyaz - Gri / TTC Optical', 3699.00, 15, 'images/mouse_w1_white.png', 1),
(2, 1, 'Siyah - Gri / TTC Optical', 3699.00, 8, 'images/mouse_w1_black.png', 1),
(3, 1, 'Mavi - Beyaz / TTC Optical', 3799.00, 12, 'images/mouse_w1_blue.png', 1),
(4, 1, 'Freestyle [Yan Tuşsuz] / TTC Optical', 3899.00, 5, 'images/mouse_w1_freestyle.png', 1),
(5, 1, 'Freestyle [Yan Tuşlu] / TTC Optical', 3999.00, 0, 'images/mouse_w1_freestyle.png', 1),
(6, 1, 'Freestyle [Yan Tuşsuz] / Omron Optical', 4099.00, 0, 'images/mouse_w1_freestyle.png', 1),
-- Mousepad
(7, 2, 'XL (490x420 mm) / Siyah', 849.00, 20, 'images/mousepad_black.png', 1),
(8, 2, 'XL (490x420 mm) / Beyaz', 899.00, 6, 'images/mousepad_white.png', 1),
(9, 2, 'XXL (900x400 mm) / Siyah', 1099.00, 14, 'images/mousepad_black.png', 1),
(10, 2, 'XXL (900x400 mm) / Beyaz', 1149.00, 0, 'images/mousepad_white.png', 1),
-- Klavye
(11, 3, 'Karbon Siyah', 4499.00, 11, 'images/keyboard_k65.png', 1),
(12, 3, 'Ay Beyazı', 4699.00, 4, 'images/keyboard_k65_white.png', 1),
-- Kulaklık (Standart)
(13, 4, 'Standart', 3299.00, 18, 'images/headset_pulse.png', 1),
-- Monitör
(14, 5, '180 Hz IPS', 7999.00, 9, 'images/monitor_27.png', 1),
(15, 5, '240 Hz IPS', 10499.00, 5, 'images/monitor_27.png', 1),
-- Hazır Sistem (Standart)
(16, 6, 'Standart', 42999.00, 6, 'images/pc_nova.png', 1),
-- PC Bileşenleri (Standart)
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
(28, 18, 'Standart', 8499.00, 6, 'images/part_case_lianli.png', 1);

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
(15, 15);