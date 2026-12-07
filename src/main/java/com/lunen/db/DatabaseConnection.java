package com.lunen.db;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * Singleton Tasarım Deseni:
 * Uygulama boyunca tek bir SQLite veritabanı bağlantı yöneticisi kullanılmasını sağlar.
 */
public class DatabaseConnection {

    private static final String DB_URL = "jdbc:sqlite:lunen.db";
    private static DatabaseConnection instance;
    private Connection connection;

    private DatabaseConnection() {
        openConnection();
    }

    public static synchronized DatabaseConnection getInstance() {
        if (instance == null) {
            instance = new DatabaseConnection();
        }
        return instance;
    }

    /**
     * Ortak SQLite bağlantısını döndürür.
     * NOT: Bu bağlantıyı try-with-resources içine koyup kapatmayın; yalnızca PreparedStatement ve ResultSet kapatılmalıdır.
     */
    public synchronized Connection getConnection() {
        try {
            if (connection == null || connection.isClosed()) {
                openConnection();
            }
        } catch (SQLException e) {
            throw new RuntimeException("Veritabanı bağlantısı kontrol edilirken hata oluştu.", e);
        }
        return connection;
    }

    private void openConnection() {
        try {
            connection = DriverManager.getConnection(DB_URL);
            try (Statement stmt = connection.createStatement()) {
                // SQLite'ta yabancı anahtar (FOREIGN KEY) kısıtlarını her bağlantıda aktif et
                stmt.execute("PRAGMA foreign_keys = ON;");
            }
        } catch (SQLException e) {
            throw new RuntimeException("SQLite veritabanına bağlanılamadı: " + e.getMessage(), e);
        }
    }

    public synchronized void closeConnection() {
        try {
            if (connection != null && !connection.isClosed()) {
                connection.close();
            }
        } catch (SQLException e) {
            System.err.println("Veritabanı bağlantısı kapatılırken hata: " + e.getMessage());
        }
    }
}