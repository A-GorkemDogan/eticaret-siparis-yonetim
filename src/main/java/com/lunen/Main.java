package com.lunen;

import com.formdev.flatlaf.FlatLightLaf;
import com.lunen.db.DatabaseConnection;
import com.lunen.db.DatabaseInitializer;

import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;

public class Main {

    public static void main(String[] args) {
        try {
            FlatLightLaf.setup();
            DatabaseInitializer.initialize();

            String summary = readStartupSummary();
            System.out.println("LUNEN başlatma doğrulaması başarılı:\n" + summary);

            SwingUtilities.invokeLater(() ->
                JOptionPane.showMessageDialog(
                    null,
                    "LUNEN ortak çekirdek ve 12 tabloluk veritabanı hazır!\n\n" + summary,
                    "LUNEN — Çekirdek Testi",
                    JOptionPane.INFORMATION_MESSAGE
                )
            );
        } catch (Exception e) {
            System.err.println("Başlatma hatası: " + e.getMessage());
            e.printStackTrace();
            SwingUtilities.invokeLater(() ->
                JOptionPane.showMessageDialog(
                    null,
                    "Uygulama başlatılırken bir hata oluştu:\n" + e.getMessage(),
                    "LUNEN — Hata",
                    JOptionPane.ERROR_MESSAGE
                )
            );
        }
    }

    private static String readStartupSummary() throws Exception {
        Connection conn = DatabaseConnection.getInstance().getConnection();
        int users = countRows(conn, "users");
        int categories = countRows(conn, "categories");
        int products = countRows(conn, "products");
        int variants = countRows(conn, "product_variants");
        int addresses = countRows(conn, "user_addresses");
        int reviews = countRows(conn, "product_reviews");
        return String.format(
            "Kullanıcılar: %d (Admin + Müşteri)\nKategoriler: %d\nÜrünler: %d\nVaryantlar: %d\nAdresler: %d\nYorumlar: %d",
            users, categories, products, variants, addresses, reviews
        );
    }

    private static int countRows(Connection conn, String table) throws Exception {
        try (Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery("SELECT COUNT(*) FROM " + table)) {
            return rs.next() ? rs.getInt(1) : 0;
        }
    }
}