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
 * Uygulama açılışında 12 tabloluk şemayı oluşturur, ilk kurulumda örnek LUNEN ürünlerini
 * ve PBKDF2 ile hashlenmiş varsayılan Admin / Müşteri hesaplarını yükler.
 */
public class DatabaseInitializer {

    private DatabaseInitializer() {
    }

    public static void initialize() {
        Connection conn = DatabaseConnection.getInstance().getConnection();
        try {
            // 1. 17 tabloluk şemayı oluştur (varsa dokunmaz)
            executeSqlScript(conn, "/db/schema.sql");

            // 2. Varsayılan rolleri, ardından Admin ve Müşteri hesaplarını ekle
            seedDefaultRoles(conn);
            seedDefaultUsers(conn);

            // 3. Katalog boşsa başlangıç ürünlerini, örnek adresi ve doğrulanmış yorumları yükle
            if (isTableEmpty(conn, "categories")) {
                executeSqlScript(conn, "/db/seed.sql");
            }

            // 4. Mevcut veritabanlarında banners tablosu henüz boşsa başlangıç banner'larını yükle
            if (isTableEmpty(conn, "banners")) {
                seedDefaultBanners(conn);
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