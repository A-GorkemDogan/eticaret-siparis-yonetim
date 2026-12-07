package com.lunen.dao;

import com.lunen.db.DatabaseConnection;
import com.lunen.model.Product;
import com.lunen.security.SessionManager;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * favorites tablosu veri erişim katmanı (Taraf A).
 */
public class FavoriteDAO {

    private Connection getConnection() {
        return DatabaseConnection.getInstance().getConnection();
    }

    public Set<Integer> getFavoriteProductIds(int userId) {
        ensureSelfAccess(userId);
        Set<Integer> ids = new HashSet<>();
        String sql = "SELECT product_id FROM favorites WHERE user_id = ?";
        try (PreparedStatement ps = getConnection().prepareStatement(sql)) {
            ps.setInt(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    ids.add(rs.getInt("product_id"));
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("Favori ürün listesi okunamadı.", e);
        }
        return ids;
    }

    public boolean isFavorite(int userId, int productId) {
        ensureSelfAccess(userId);
        String sql = "SELECT 1 FROM favorites WHERE user_id = ? AND product_id = ? LIMIT 1";
        try (PreparedStatement ps = getConnection().prepareStatement(sql)) {
            ps.setInt(1, userId);
            ps.setInt(2, productId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        } catch (SQLException e) {
            throw new RuntimeException("Favori durumu kontrol edilemedi.", e);
        }
    }

    public void addFavorite(int userId, int productId) {
        ensureSelfAccess(userId);
        String sql = "INSERT OR IGNORE INTO favorites (user_id, product_id) VALUES (?, ?)";
        try (PreparedStatement ps = getConnection().prepareStatement(sql)) {
            ps.setInt(1, userId);
            ps.setInt(2, productId);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Ürün favorilere eklenemedi.", e);
        }
    }

    public void removeFavorite(int userId, int productId) {
        ensureSelfAccess(userId);
        String sql = "DELETE FROM favorites WHERE user_id = ? AND product_id = ?";
        try (PreparedStatement ps = getConnection().prepareStatement(sql)) {
            ps.setInt(1, userId);
            ps.setInt(2, productId);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Ürün favorilerden çıkarılamadı.", e);
        }
    }

    /**
     * Favori durumunu tersine çevirir ve yeni durumu (true = favori) döndürür.
     */
    public boolean toggleFavorite(int userId, int productId) {
        if (isFavorite(userId, productId)) {
            removeFavorite(userId, productId);
            return false;
        }
        addFavorite(userId, productId);
        return true;
    }

    /**
     * Hesabım -> Favorilerim ekranı için aktif favori ürünleri başlangıç fiyatı ve puanıyla getirir.
     */
    public List<Product> getFavoriteProducts(int userId) {
        ensureSelfAccess(userId);
        List<Product> products = new ArrayList<>();
        String sql = "SELECT p.id, p.category_id, c.name AS category_name, p.brand, p.name, p.description, "
                   + "p.image_path, p.is_active, p.pc_part_type, p.created_at, "
                   + "COALESCE((SELECT MIN(pv.price) FROM product_variants pv WHERE pv.product_id = p.id AND pv.is_active = 1), 0) AS min_price, "
                   + "COALESCE((SELECT AVG(r.rating) FROM product_reviews r WHERE r.product_id = p.id), 0) AS avg_rating, "
                   + "(SELECT COUNT(*) FROM product_reviews r WHERE r.product_id = p.id) AS review_count "
                   + "FROM favorites f "
                   + "JOIN products p ON p.id = f.product_id "
                   + "JOIN categories c ON c.id = p.category_id "
                   + "WHERE f.user_id = ? AND p.is_active = 1 "
                   + "ORDER BY f.created_at DESC";
        try (PreparedStatement ps = getConnection().prepareStatement(sql)) {
            ps.setInt(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Product p = new Product();
                    p.setId(rs.getInt("id"));
                    p.setCategoryId(rs.getInt("category_id"));
                    p.setCategoryName(rs.getString("category_name"));
                    p.setBrand(rs.getString("brand"));
                    p.setName(rs.getString("name"));
                    p.setDescription(rs.getString("description"));
                    p.setImagePath(rs.getString("image_path"));
                    p.setActive(rs.getInt("is_active") == 1);
                    p.setPcPartType(rs.getString("pc_part_type"));
                    p.setCreatedAt(rs.getString("created_at"));
                    p.setMinPrice(rs.getDouble("min_price"));
                    p.setAverageRating(rs.getDouble("avg_rating"));
                    p.setReviewCount(rs.getInt("review_count"));
                    products.add(p);
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("Favori ürünler getirilemedi.", e);
        }
        return products;
    }

    private void ensureSelfAccess(int userId) {
        SessionManager.getInstance().requireLoggedIn();
        if (SessionManager.getInstance().getCurrentUser().getId() != userId) {
            throw new SecurityException("Yalnızca kendi favori listenize erişebilirsiniz.");
        }
    }
}