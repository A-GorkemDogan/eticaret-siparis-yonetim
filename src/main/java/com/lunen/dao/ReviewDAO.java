package com.lunen.dao;

import com.lunen.db.DatabaseConnection;
import com.lunen.model.ProductReview;
import com.lunen.security.SessionManager;
import com.lunen.security.ValidationUtil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

import com.lunen.security.Permission;
import java.util.Locale;

/**
 * product_reviews tablosu veri erişim katmanı (Taraf A).
 * Yalnızca ürünü satın almış (iptal edilmemiş sipariş) müşterilerin değerlendirme yazmasına izin verir.
 */
public class ReviewDAO {

    private Connection getConnection() {
        return DatabaseConnection.getInstance().getConnection();
    }

    public List<ProductReview> getReviewsByProductId(int productId) {
        List<ProductReview> list = new ArrayList<>();
        String sql = "SELECT r.id, r.product_id, r.user_id, u.full_name AS reviewer_name, "
                   + "r.rating, r.comment, r.created_at "
                   + "FROM product_reviews r "
                   + "JOIN users u ON u.id = r.user_id "
                   + "WHERE r.product_id = ? AND r.is_active = 1 "
                   + "ORDER BY r.created_at DESC, r.id DESC";
        try (PreparedStatement ps = getConnection().prepareStatement(sql)) {
            ps.setInt(1, productId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    ProductReview rev = new ProductReview();
                    rev.setId(rs.getInt("id"));
                    rev.setProductId(rs.getInt("product_id"));
                    rev.setUserId(rs.getInt("user_id"));
                    rev.setReviewerName(rs.getString("reviewer_name"));
                    rev.setRating(rs.getInt("rating"));
                    rev.setComment(rs.getString("comment"));
                    rev.setCreatedAt(rs.getString("created_at"));
                    list.add(rev);
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("Ürün yorumları yüklenemedi.", e);
        }
        return list;
    }

    public boolean hasPurchasedProduct(int userId, int productId) {
        String sql = "SELECT 1 "
                   + "FROM orders o "
                   + "JOIN order_items oi ON oi.order_id = o.id "
                   + "JOIN product_variants pv ON pv.id = oi.variant_id "
                   + "WHERE o.user_id = ? AND pv.product_id = ? AND o.status <> 'CANCELLED' "
                   + "LIMIT 1";
        try (PreparedStatement ps = getConnection().prepareStatement(sql)) {
            ps.setInt(1, userId);
            ps.setInt(2, productId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        } catch (SQLException e) {
            throw new RuntimeException("Satın alma geçmişi kontrol edilemedi.", e);
        }
    }

    public boolean hasUserReviewed(int userId, int productId) {
        String sql = "SELECT 1 FROM product_reviews WHERE user_id = ? AND product_id = ? AND is_active = 1 LIMIT 1";
        try (PreparedStatement ps = getConnection().prepareStatement(sql)) {
            ps.setInt(1, userId);
            ps.setInt(2, productId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        } catch (SQLException e) {
            throw new RuntimeException("Yorum durumu kontrol edilemedi.", e);
        }
    }

    public boolean canUserReview(int userId, int productId) {
        return hasPurchasedProduct(userId, productId) && !hasUserReviewed(userId, productId);
    }

    public void addReview(int userId, int productId, int rating, String comment) {
        SessionManager.getInstance().requireCustomer();
        if (SessionManager.getInstance().getCurrentUser().getId() != userId) {
            throw new SecurityException("Yalnızca kendi hesabınız adına yorum yazabilirsiniz.");
        }
        if (rating < 1 || rating > 5) {
            throw new IllegalArgumentException("Puan 1 ile 5 arasında olmalıdır.");
        }
        if (!ValidationUtil.isNotBlank(comment) || comment.trim().length() < 5) {
            throw new IllegalArgumentException("Yorumunuz en az 5 karakter olmalıdır.");
        }
        if (!hasPurchasedProduct(userId, productId)) {
            throw new IllegalStateException("Bu ürüne yalnızca ürünü satın almış müşteriler yorum yapabilir.");
        }
        if (hasUserReviewed(userId, productId)) {
            throw new IllegalStateException("Bu ürün için zaten değerlendirme yaptınız.");
        }

        String updateInactiveSql = "UPDATE product_reviews "
                + "SET rating = ?, comment = ?, is_active = 1, created_at = CURRENT_TIMESTAMP "
                + "WHERE user_id = ? AND product_id = ? AND is_active = 0";
        String insertSql = "INSERT INTO product_reviews (product_id, user_id, rating, comment, is_active) "
                + "VALUES (?, ?, ?, ?, 1)";
        try (PreparedStatement updPs = getConnection().prepareStatement(updateInactiveSql)) {
            updPs.setInt(1, rating);
            updPs.setString(2, comment.trim());
            updPs.setInt(3, userId);
            updPs.setInt(4, productId);
            int updated = updPs.executeUpdate();
            if (updated == 0) {
                try (PreparedStatement insPs = getConnection().prepareStatement(insertSql)) {
                    insPs.setInt(1, productId);
                    insPs.setInt(2, userId);
                    insPs.setInt(3, rating);
                    insPs.setString(4, comment.trim());
                    insPs.executeUpdate();
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("Değerlendirme kaydedilemedi.", e);
        }
    }

    public double getAverageRating(int productId) {
        String sql = "SELECT COALESCE(AVG(rating), 0) FROM product_reviews WHERE product_id = ? AND is_active = 1";
        try (PreparedStatement ps = getConnection().prepareStatement(sql)) {
            ps.setInt(1, productId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getDouble(1) : 0.0;
            }
        } catch (SQLException e) {
            throw new RuntimeException("Ortalama puan hesaplanamadı.", e);
        }
    }

    public int getReviewCount(int productId) {
        String sql = "SELECT COUNT(*) FROM product_reviews WHERE product_id = ? AND is_active = 1";
        try (PreparedStatement ps = getConnection().prepareStatement(sql)) {
            ps.setInt(1, productId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        } catch (SQLException e) {
            throw new RuntimeException("Yorum sayısı alınamadı.", e);
        }
    }
    public record ModerationReview(int id, int productId, String productName,
                                   String reviewerName, int rating, String comment, String createdAt) {
    }

    public List<ModerationReview> getAllReviewsForModeration(String searchQuery) {
        SessionManager sm = SessionManager.getInstance();
        sm.requireLoggedIn();
        if (!sm.hasPermission(Permission.MANAGE_PRODUCTS) && !sm.hasPermission(Permission.MANAGE_USERS)) {
            throw new SecurityException("Yorum moderasyonu için yetkiniz bulunmuyor.");
        }

        StringBuilder sql = new StringBuilder(
                "SELECT r.id, r.product_id, p.name AS product_name, u.full_name AS reviewer_name, "
                        + "r.rating, r.comment, r.created_at "
                        + "FROM product_reviews r "
                        + "JOIN products p ON p.id = r.product_id "
                        + "JOIN users u ON u.id = r.user_id "
                        + "WHERE r.is_active = 1 "
        );
        List<Object> params = new ArrayList<>();
        if (searchQuery != null && !searchQuery.trim().isEmpty()) {
            String pattern = "%" + searchQuery.trim().toLowerCase(Locale.ROOT) + "%";
            sql.append("AND (LOWER(p.name) LIKE ? OR LOWER(u.full_name) LIKE ? OR LOWER(r.comment) LIKE ?) ");
            params.add(pattern);
            params.add(pattern);
            params.add(pattern);
        }
        sql.append("ORDER BY r.created_at DESC, r.id DESC");

        List<ModerationReview> list = new ArrayList<>();
        try (PreparedStatement ps = getConnection().prepareStatement(sql.toString())) {
            for (int i = 0; i < params.size(); i++) {
                ps.setObject(i + 1, params.get(i));
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(new ModerationReview(
                            rs.getInt("id"),
                            rs.getInt("product_id"),
                            rs.getString("product_name"),
                            rs.getString("reviewer_name"),
                            rs.getInt("rating"),
                            rs.getString("comment"),
                            rs.getString("created_at")
                    ));
                }
            }
            return list;
        } catch (SQLException e) {
            throw new RuntimeException("Yorum moderasyon listesi yüklenemedi.", e);
        }
    }

    public void deleteReview(int reviewId) {
        SessionManager sm = SessionManager.getInstance();
        sm.requireLoggedIn();
        if (!sm.hasPermission(Permission.MANAGE_PRODUCTS) && !sm.hasPermission(Permission.MANAGE_USERS)) {
            throw new SecurityException("Yorum moderasyonu yetkiniz bulunmuyor.");
        }
        String sql = "UPDATE product_reviews SET is_active = 0 WHERE id = ?";
        try (PreparedStatement ps = getConnection().prepareStatement(sql)) {
            ps.setInt(1, reviewId);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Yorum pasife alınamadı.", e);
        }
    }
}