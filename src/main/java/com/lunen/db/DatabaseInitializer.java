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