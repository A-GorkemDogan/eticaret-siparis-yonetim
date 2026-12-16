package com.lunen.db;

import com.lunen.security.PasswordUtil;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * Uygulama açılışında 20 tabloluk şemayı oluşturur, ilk kurulumda örnek LUNEN ürünlerini
 * ve PBKDF2 ile hashlenmiş varsayılan Admin / Müşteri hesaplarını yükler.
 */
public class DatabaseInitializer {

    private DatabaseInitializer() {
    }

    public static void initialize() {
        Connection conn = DatabaseConnection.getInstance().getConnection();
        try {
            // 1. 20 tabloluk şemayı oluştur ve eski yerel veritabanlarını kayıpsız yeni sütun/kısıtlara yükselt
            executeSqlScript(conn, "/db/schema.sql");
            migrateLegacySchemaIfNeeded(conn);

            // 2. Varsayılan rolleri, ardından Admin, Müşteri ve Personel hesaplarını ekle
            seedDefaultRoles(conn);
            seedDefaultUsers(conn);

            // 3. Katalog boşsa başlangıç ürünlerini, örnek adresi ve doğrulanmış yorumları yükle
            if (isTableEmpty(conn, "categories")) {
                executeSqlScript(conn, "/db/seed.sql");
            }

            // 4. Mevcut veritabanlarında banners veya örnek sipariş eksikse tamamla
            if (isTableEmpty(conn, "banners")) {
                seedDefaultBanners(conn);
            }
            if (isTableEmpty(conn, "orders")) {
                seedDefaultDemoOrder(conn);
            }

        } catch (Exception e) {
            throw new RuntimeException("Veritabanı başlatılırken hata oluştu: " + e.getMessage(), e);
        }
    }

    private static void executeSqlScript(Connection conn, String resourcePath) throws Exception {
        InputStream is = DatabaseInitializer.class.getResourceAsStream(resourcePath);
        if (is == null) {
            throw new IllegalStateException("Kaynak SQL dosyası bulunamadı: " + resourcePath);
        }

        StringBuilder cleanedSql = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                String trimmed = line.trim();
                if (!trimmed.isEmpty() && !trimmed.startsWith("--")) {
                    cleanedSql.append(line).append("\n");
                }
            }
        }

        String[] statements = cleanedSql.toString().split(";");
        try (Statement stmt = conn.createStatement()) {
            for (String raw : statements) {
                String sql = raw.trim();
                if (!sql.isEmpty()) {
                    stmt.execute(sql);
                }
            }
        }
    }

    private static boolean hasColumn(Connection conn, String tableName, String columnName) throws SQLException {
        String sql = "PRAGMA table_info(" + tableName + ")";
        try (Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            while (rs.next()) {
                if (columnName.equalsIgnoreCase(rs.getString("name"))) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * Önceki şema sürümünden kalan yerel lunen.db dosyalarındaki sütun ve CHECK kısıtı farklılıklarını
     * (subtotal -> subtotal_amount, payment_reference -> payment_ref, changed_by -> changed_by_user_id,
     * product_options.is_primary, yeni ürün zenginleştirme tabloları ve notifications.type ADDRESS_CHANGE)
     * veri kaybı olmadan otomatik hizalar.
     */
    private static void migrateLegacySchemaIfNeeded(Connection conn) throws SQLException {
        try (Statement stmt = conn.createStatement()) {
            if (hasColumn(conn, "orders", "subtotal") && !hasColumn(conn, "orders", "subtotal_amount")) {
                stmt.execute("ALTER TABLE orders RENAME COLUMN subtotal TO subtotal_amount");
            }
            if (hasColumn(conn, "orders", "payment_reference") && !hasColumn(conn, "orders", "payment_ref")) {
                stmt.execute("ALTER TABLE orders RENAME COLUMN payment_reference TO payment_ref");
            }
            if (hasColumn(conn, "order_status_history", "changed_by")
                    && !hasColumn(conn, "order_status_history", "changed_by_user_id")) {
                stmt.execute("ALTER TABLE order_status_history RENAME COLUMN changed_by TO changed_by_user_id");
            }
            if (!hasColumn(conn, "product_options", "is_primary")) {
                stmt.execute("ALTER TABLE product_options ADD COLUMN is_primary INTEGER NOT NULL DEFAULT 0 CHECK (is_primary IN (0, 1))");
            }
            if (!hasColumn(conn, "categories", "is_active")) {
                stmt.execute("ALTER TABLE categories ADD COLUMN is_active INTEGER NOT NULL DEFAULT 1 CHECK (is_active IN (0, 1))");
            }
            if (!hasColumn(conn, "product_reviews", "is_active")) {
                stmt.execute("ALTER TABLE product_reviews ADD COLUMN is_active INTEGER NOT NULL DEFAULT 1 CHECK (is_active IN (0, 1))");
            }
            if (!hasColumn(conn, "user_addresses", "is_active")) {
                stmt.execute("ALTER TABLE user_addresses ADD COLUMN is_active INTEGER NOT NULL DEFAULT 1 CHECK (is_active IN (0, 1))");
            }

            stmt.execute(
                    "CREATE TABLE IF NOT EXISTS product_images ("
                    
                            + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                            + "product_id INTEGER NOT NULL, "
                            + "option_value_id INTEGER, "
                            + "image_path TEXT NOT NULL, "
                            + "display_order INTEGER NOT NULL DEFAULT 0, "
                            + "FOREIGN KEY (product_id) REFERENCES products(id) ON DELETE CASCADE, "
                            + "FOREIGN KEY (option_value_id) REFERENCES product_option_values(id) ON DELETE CASCADE)"
                            
            );
            if (!hasColumn(conn, "product_images", "variant_id")) {
                stmt.execute("ALTER TABLE product_images ADD COLUMN variant_id INTEGER");
            }
            stmt.execute(
                    "CREATE TABLE IF NOT EXISTS product_description_blocks ("
                            + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                            + "product_id INTEGER NOT NULL, "
                            + "layout_type TEXT NOT NULL DEFAULT 'GRID_CARD' CHECK (layout_type IN ('FULL_BANNER', 'GRID_CARD', 'TEXT_ONLY')), "
                            + "title TEXT, "
                            + "body_text TEXT, "
                            + "image_path TEXT, "
                            + "display_order INTEGER NOT NULL DEFAULT 0, "
                            + "FOREIGN KEY (product_id) REFERENCES products(id) ON DELETE CASCADE)"
            );
            stmt.execute(
                    "CREATE TABLE IF NOT EXISTS product_specs ("
                            + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                            + "product_id INTEGER NOT NULL, "
                            + "spec_key TEXT NOT NULL, "
                            + "spec_value TEXT NOT NULL, "
                            + "display_order INTEGER NOT NULL DEFAULT 0, "
                            + "FOREIGN KEY (product_id) REFERENCES products(id) ON DELETE CASCADE)"
            );

            if (!hasColumn(conn, "notifications", "type")) {
                stmt.execute("DROP TABLE IF EXISTS notifications_legacy_tmp");
                stmt.execute("ALTER TABLE notifications RENAME TO notifications_legacy_tmp");
                createNotificationsTable(stmt);
                stmt.execute(
                        "INSERT INTO notifications (id, order_id, user_id, type, message, is_read, created_at) "
                                + "SELECT id, order_id, user_id, 'CUSTOMER', message, COALESCE(is_read, 0), created_at "
                                + "FROM notifications_legacy_tmp WHERE order_id IS NOT NULL"
                );
                stmt.execute("DROP TABLE notifications_legacy_tmp");
            } else if (!notificationsSupportsAddressChange(conn)) {
                stmt.execute("DROP TABLE IF EXISTS notifications_migrate_tmp");
                stmt.execute("ALTER TABLE notifications RENAME TO notifications_migrate_tmp");
                createNotificationsTable(stmt);
                stmt.execute(
                        "INSERT INTO notifications (id, order_id, user_id, type, message, is_read, created_at) "
                                + "SELECT id, order_id, user_id, COALESCE(type, 'CUSTOMER'), message, COALESCE(is_read, 0), created_at "
                                + "FROM notifications_migrate_tmp WHERE order_id IS NOT NULL"
                );
                stmt.execute("DROP TABLE notifications_migrate_tmp");
            }
        }
    }

    private static void createNotificationsTable(Statement stmt) throws SQLException {
        stmt.execute(
                "CREATE TABLE notifications ("
                        + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                        + "order_id INTEGER NOT NULL, "
                        + "user_id INTEGER, "
                        + "type TEXT NOT NULL DEFAULT 'CUSTOMER' CHECK (type IN ('CUSTOMER', 'STOCK_ALERT', 'ADDRESS_CHANGE')), "
                        + "message TEXT NOT NULL, "
                        + "is_read INTEGER NOT NULL DEFAULT 0 CHECK (is_read IN (0, 1)), "
                        + "created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP, "
                        + "FOREIGN KEY (order_id) REFERENCES orders(id) ON DELETE CASCADE, "
                        + "FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE)"
        );
    }

    private static boolean notificationsSupportsAddressChange(Connection conn) throws SQLException {
        String sql = "SELECT sql FROM sqlite_master WHERE type = 'table' AND name = 'notifications'";
        try (Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            if (rs.next()) {
                String ddl = rs.getString("sql");
                return ddl != null && ddl.toUpperCase(java.util.Locale.ROOT).contains("ADDRESS_CHANGE");
            }
        }
        return false;
    }

    private static void seedDefaultDemoOrder(Connection conn) throws SQLException {
        try (Statement stmt = conn.createStatement()) {
            stmt.execute(
                    "INSERT OR IGNORE INTO orders "
                            + "(id, user_id, subtotal_amount, shipping_fee, total_amount, shipping_address_title, "
                            + "shipping_address, order_note, payment_method, payment_ref, status, created_at) "
                            + "VALUES (1, (SELECT id FROM users WHERE email = 'musteri@lunen.com'), "
                            + "4548.00, 0.00, 4548.00, 'Ev Adresim', "
                            + "'Karakaş Mah. İstasyon Cad. No:12 Daire:4, Merkez / Kırklareli', "
                            + "'Gelmeden önce arayabilirsiniz.', 'KART', 'KART-DEMO2026', 'DELIVERED', '2026-12-02 14:20:00')"
            );
            stmt.execute(
                    "INSERT OR IGNORE INTO order_items "
                            + "(id, order_id, variant_id, product_name, variant_name, quantity, unit_price, bundle_name) VALUES "
                            + "(1, 1, 1, 'Wraith W1 Wireless Mouse', 'Beyaz - Gri / TTC Optical', 1, 3699.00, NULL), "
                            + "(2, 1, 7, 'Lunen Aim Pro Mousepad', 'XL (490x420 mm) / Siyah', 1, 849.00, NULL)"
            );
            stmt.execute(
                    "INSERT OR IGNORE INTO order_status_history "
                            + "(id, order_id, old_status, new_status, changed_by_user_id, changed_at) VALUES "
                            + "(1, 1, NULL, 'CREATED', (SELECT id FROM users WHERE email = 'musteri@lunen.com'), '2026-12-02 14:20:00'), "
                            + "(2, 1, 'CREATED', 'APPROVED', (SELECT id FROM users WHERE email = 'admin@lunen.com'), '2026-12-02 14:45:00'), "
                            + "(3, 1, 'APPROVED', 'SHIPPED', (SELECT id FROM users WHERE email = 'admin@lunen.com'), '2026-12-03 10:15:00'), "
                            + "(4, 1, 'SHIPPED', 'DELIVERED', (SELECT id FROM users WHERE email = 'admin@lunen.com'), '2026-12-04 16:30:00')"
            );
            if (isTableEmpty(conn, "notifications")) {
                stmt.execute(
                        "INSERT INTO notifications (order_id, user_id, type, message, created_at) VALUES "
                                + "(1, (SELECT id FROM users WHERE email = 'musteri@lunen.com'), 'CUSTOMER', "
                                + "'#1 numaralı siparişiniz teslim edildi. İyi günlerde kullanın!', '2026-12-04 16:30:00')"
                );
            }
        }
    }

    private static boolean isTableEmpty(Connection conn, String tableName) throws SQLException {
        String sql = "SELECT COUNT(*) FROM " + tableName;
        try (Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            return rs.next() && rs.getInt(1) == 0;
        }
    }
    private static void seedDefaultRoles(Connection conn) throws SQLException {
        String sql = "INSERT OR IGNORE INTO roles (code, display_name) VALUES (?, ?)";
        String[][] roles = {
                {"CUSTOMER", "Müşteri"},
                {"EDITOR", "Kampanya Editörü"},
                {"PRODUCT_MANAGER", "Katalog Yöneticisi"},
                {"ORDER_OPERATOR", "Sipariş Operatörü"},
                {"ADMIN", "Sistem Yöneticisi"}
        };
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            for (String[] role : roles) {
                ps.setString(1, role[0]);
                ps.setString(2, role[1]);
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }
    private static void seedDefaultUsers(Connection conn) throws SQLException {
        insertUserIfNotExists(
                conn,
                "LUNEN Yönetici",
                "admin@lunen.com",
                "Admin123!",
                "05000000001",
                "LUNEN Merkez Ofis, İstanbul",
                "ADMIN"
        );
        insertUserIfNotExists(
                conn,
                "Test Müşteri",
                "musteri@lunen.com",
                "Musteri123!",
                "05000000002",
                "Karakaş Mah. Kırklareli Merkez",
                "CUSTOMER"
        );
        insertUserIfNotExists(
                conn,
                "Selin Demir",
                "editor@lunen.com",
                "Admin123!",
                "05320000010",
                "LUNEN Merkez",
                "EDITOR"
        );
        insertUserIfNotExists(
                conn,
                "Kaan Yılmaz",
                "katalog@lunen.com",
                "Admin123!",
                "05320000011",
                "LUNEN Merkez",
                "PRODUCT_MANAGER"
        );
        insertUserIfNotExists(
                conn,
                "Mert Kaya",
                "operasyon@lunen.com",
                "Admin123!",
                "05320000012",
                "LUNEN Depo",
                "ORDER_OPERATOR"
        );
    }

    private static void seedDefaultBanners(Connection conn) throws SQLException {
        String sql = "INSERT OR IGNORE INTO banners "
                   + "(id, title, subtitle, image_path, target_type, target_id, display_order, is_active, created_by) "
                   + "VALUES (?, ?, ?, ?, ?, ?, ?, 1, (SELECT id FROM users WHERE email = ? LIMIT 1))";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, 1);
            ps.setString(2, "KENDİ PC'Nİ TOPLA");
            ps.setString(3, "6 temel bileşeni özgürce seç, anlık fiyatla kendi oyun sistemini oluştur.");
            ps.setString(4, "images/banner_pc.png");
            ps.setString(5, "PC_BUILDER");
            ps.setNull(6, java.sql.Types.INTEGER);
            ps.setInt(7, 1);
            ps.setString(8, "editor@lunen.com");
            ps.addBatch();

            ps.setInt(1, 2);
            ps.setString(2, "WRAITH W1 WIRELESS SERİSİ");
            ps.setString(3, "54g ultra hafif gövde ve 8000Hz polling rate ile rekabette öne geç.");
            ps.setString(4, "images/banner_mouse.png");
            ps.setString(5, "PRODUCT");
            ps.setInt(6, 1);
            ps.setInt(7, 2);
            ps.setString(8, "editor@lunen.com");
            ps.addBatch();

            ps.setInt(1, 3);
            ps.setString(2, "1.500 TL ÜZERİ ÜCRETSİZ KARGO");
            ps.setString(3, "Tüm klavye, mouse, monitör ve oyuncu koltuklarında hızlı gönderim.");
            ps.setString(4, "images/banner_shipping.png");
            ps.setString(5, "NONE");
            ps.setNull(6, java.sql.Types.INTEGER);
            ps.setInt(7, 3);
            ps.setString(8, "admin@lunen.com");
            ps.addBatch();

            ps.executeBatch();
        }
    }

    private static void insertUserIfNotExists(Connection conn, String fullName, String email,
                                              String plainPassword, String phone,
                                              String address, String role) throws SQLException {
        String checkSql = "SELECT COUNT(*) FROM users WHERE email = ?";
        try (PreparedStatement checkPs = conn.prepareStatement(checkSql)) {
            checkPs.setString(1, email);
            try (ResultSet rs = checkPs.executeQuery()) {
                if (rs.next() && rs.getInt(1) > 0) {
                    return;
                }
            }
        }

        String insertSql = "INSERT INTO users (full_name, email, password_hash, phone, address, role) " +
                           "VALUES (?, ?, ?, ?, ?, ?)";
        try (PreparedStatement insertPs = conn.prepareStatement(insertSql)) {
            insertPs.setString(1, fullName);
            insertPs.setString(2, email);
            insertPs.setString(3, PasswordUtil.hashPassword(plainPassword));
            insertPs.setString(4, phone);
            insertPs.setString(5, address);
            insertPs.setString(6, role);
            insertPs.executeUpdate();
        }
    }
}