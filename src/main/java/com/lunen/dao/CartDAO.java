package com.lunen.dao;

import com.lunen.db.DatabaseConnection;
import com.lunen.model.CartItem;
import com.lunen.security.SessionManager;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/**
 * cart_items tablosu veri erişim katmanı (Taraf A).
 */
public class CartDAO {

    private Connection getConnection() {
        return DatabaseConnection.getInstance().getConnection();
    }

    public List<CartItem> getCartItems(int userId) {
        ensureSelfAccess(userId);
        List<CartItem> items = new ArrayList<>();
        String sql = "SELECT ci.id, ci.user_id, ci.variant_id, ci.quantity, ci.bundle_name, "
                   + "p.id AS product_id, p.name AS product_name, pv.display_name AS variant_name, "
                   + "pv.price AS unit_price, pv.stock AS available_stock, "
                   + "COALESCE(NULLIF(pv.image_path, ''), p.image_path) AS image_path "
                   + "FROM cart_items ci "
                   + "JOIN product_variants pv ON pv.id = ci.variant_id "
                   + "JOIN products p ON p.id = pv.product_id "
                   + "WHERE ci.user_id = ? "
                   + "ORDER BY CASE WHEN ci.bundle_name IS NULL THEN 0 ELSE 1 END, ci.bundle_name, ci.id";
        try (PreparedStatement ps = getConnection().prepareStatement(sql)) {
            ps.setInt(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    CartItem item = new CartItem();
                    item.setId(rs.getInt("id"));
                    item.setUserId(rs.getInt("user_id"));
                    item.setVariantId(rs.getInt("variant_id"));
                    item.setQuantity(rs.getInt("quantity"));
                    item.setBundleName(rs.getString("bundle_name"));
                    item.setProductName(rs.getString("product_name"));
                    item.setVariantName(rs.getString("variant_name"));
                    item.setUnitPrice(rs.getDouble("unit_price"));
                    item.setAvailableStock(rs.getInt("available_stock"));
                    item.setImagePath(rs.getString("image_path"));
                    item.setProductId(rs.getInt("product_id"));
                    items.add(item);
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("Sepet içeriği yüklenemedi.", e);
        }
        return items;
    }

    public int getTotalItemCount(int userId) {
        ensureSelfAccess(userId);
        String sql = "SELECT COALESCE(SUM(quantity), 0) FROM cart_items WHERE user_id = ?";
        try (PreparedStatement ps = getConnection().prepareStatement(sql)) {
            ps.setInt(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        } catch (SQLException e) {
            throw new RuntimeException("Sepet ürün sayısı alınamadı.", e);
        }
    }

    public void addToCart(int userId, int variantId, int quantity, String bundleName) {
        ensureSelfAccess(userId);
        if (quantity <= 0) {
            throw new IllegalArgumentException("Sepete eklenecek adet 0'dan büyük olmalıdır.");
        }

        int stock = getAvailableActiveStock(variantId);
        if (stock <= 0) {
            throw new IllegalStateException("Bu ürün seçeneği şu an stokta bulunmuyor.");
        }

        String normalizedBundle = (bundleName != null && !bundleName.isBlank()) ? bundleName.trim() : null;
        int currentTotalForVariant = getTotalVariantQuantityInCart(userId, variantId);
        if (currentTotalForVariant + quantity > stock) {
            throw new IllegalStateException("Yetersiz stok! En fazla " + stock + " adet ekleyebilirsiniz.");
        }

        Integer existingRowId = findExistingRowId(userId, variantId, normalizedBundle);
        if (existingRowId != null) {
            String updateSql = "UPDATE cart_items SET quantity = quantity + ? WHERE id = ? AND user_id = ?";
            try (PreparedStatement ps = getConnection().prepareStatement(updateSql)) {
                ps.setInt(1, quantity);
                ps.setInt(2, existingRowId);
                ps.setInt(3, userId);
                ps.executeUpdate();
            } catch (SQLException e) {
                throw new RuntimeException("Sepet güncellenemedi.", e);
            }
        } else {
            String insertSql = "INSERT INTO cart_items (user_id, variant_id, quantity, bundle_name) VALUES (?, ?, ?, ?)";
            try (PreparedStatement ps = getConnection().prepareStatement(insertSql)) {
                ps.setInt(1, userId);
                ps.setInt(2, variantId);
                ps.setInt(3, quantity);
                ps.setString(4, normalizedBundle);
                ps.executeUpdate();
            } catch (SQLException e) {
                throw new RuntimeException("Ürün sepete eklenemedi.", e);
            }
        }
    }

    public void updateQuantity(int userId, int cartItemId, int newQuantity) {
        ensureSelfAccess(userId);
        if (newQuantity <= 0) {
            removeCartItem(userId, cartItemId);
            return;
        }

        String infoSql = "SELECT variant_id, quantity FROM cart_items WHERE id = ? AND user_id = ?";
        int variantId;
        int oldQty;
        try (PreparedStatement ps = getConnection().prepareStatement(infoSql)) {
            ps.setInt(1, cartItemId);
            ps.setInt(2, userId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return;
                }
                variantId = rs.getInt("variant_id");
                oldQty = rs.getInt("quantity");
            }
        } catch (SQLException e) {
            throw new RuntimeException("Sepet satırı bulunamadı.", e);
        }

        int stock = getAvailableActiveStock(variantId);
        int otherRowsQty = getTotalVariantQuantityInCart(userId, variantId) - oldQty;
        if (otherRowsQty + newQuantity > stock) {
            throw new IllegalStateException("Yetersiz stok! Maksimum mevcut stok: " + stock);
        }

        String updateSql = "UPDATE cart_items SET quantity = ? WHERE id = ? AND user_id = ?";
        try (PreparedStatement ps = getConnection().prepareStatement(updateSql)) {
            ps.setInt(1, newQuantity);
            ps.setInt(2, cartItemId);
            ps.setInt(3, userId);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Sepet adedi güncellenemedi.", e);
        }
    }

    public void removeCartItem(int userId, int cartItemId) {
        ensureSelfAccess(userId);
        String sql = "DELETE FROM cart_items WHERE id = ? AND user_id = ?";
        try (PreparedStatement ps = getConnection().prepareStatement(sql)) {
            ps.setInt(1, cartItemId);
            ps.setInt(2, userId);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Ürün sepetten çıkarılamadı.", e);
        }
    }

    public void removeBundle(int userId, String bundleName) {
        ensureSelfAccess(userId);
        String sql = "DELETE FROM cart_items WHERE user_id = ? AND bundle_name = ?";
        try (PreparedStatement ps = getConnection().prepareStatement(sql)) {
            ps.setInt(1, userId);
            ps.setString(2, bundleName);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Toplama PC paketi sepetten çıkarılamadı.", e);
        }
    }

    public void clearCart(int userId) {
        ensureSelfAccess(userId);
        String sql = "DELETE FROM cart_items WHERE user_id = ?";
        try (PreparedStatement ps = getConnection().prepareStatement(sql)) {
            ps.setInt(1, userId);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Sepet temizlenemedi.", e);
        }
    }

    private int getAvailableActiveStock(int variantId) {
        String sql = "SELECT pv.stock FROM product_variants pv "
                   + "JOIN products p ON p.id = pv.product_id "
                   + "WHERE pv.id = ? AND pv.is_active = 1 AND p.is_active = 1";
        try (PreparedStatement ps = getConnection().prepareStatement(sql)) {
            ps.setInt(1, variantId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt("stock") : 0;
            }
        } catch (SQLException e) {
            throw new RuntimeException("Stok bilgisi doğrulanamadı.", e);
        }
    }

    private int getTotalVariantQuantityInCart(int userId, int variantId) {
        String sql = "SELECT COALESCE(SUM(quantity), 0) FROM cart_items WHERE user_id = ? AND variant_id = ?";
        try (PreparedStatement ps = getConnection().prepareStatement(sql)) {
            ps.setInt(1, userId);
            ps.setInt(2, variantId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        } catch (SQLException e) {
            throw new RuntimeException("Sepet toplamı hesaplanamadı.", e);
        }
    }

    private Integer findExistingRowId(int userId, int variantId, String bundleName) {
        String sql = (bundleName == null)
                ? "SELECT id FROM cart_items WHERE user_id = ? AND variant_id = ? AND bundle_name IS NULL LIMIT 1"
                : "SELECT id FROM cart_items WHERE user_id = ? AND variant_id = ? AND bundle_name = ? LIMIT 1";
        try (PreparedStatement ps = getConnection().prepareStatement(sql)) {
            ps.setInt(1, userId);
            ps.setInt(2, variantId);
            if (bundleName != null) {
                ps.setString(3, bundleName);
            }
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt("id") : null;
            }
        } catch (SQLException e) {
            throw new RuntimeException("Sepet satırı kontrol edilemedi.", e);
        }
    }

    private void ensureSelfAccess(int userId) {
        SessionManager.getInstance().requireCustomer();
        if (SessionManager.getInstance().getCurrentUser().getId() != userId) {
            throw new SecurityException("Yalnızca kendi sepetiniz üzerinde işlem yapabilirsiniz.");
        }
    }
}