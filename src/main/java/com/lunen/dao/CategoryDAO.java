package com.lunen.dao;

import com.lunen.db.DatabaseConnection;
import com.lunen.model.Category;
import com.lunen.security.Permission;
import com.lunen.security.SessionManager;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class CategoryDAO {

    public List<Category> getAllCategories() {
        String sql = "SELECT id, name, description, image_path FROM categories ORDER BY name ASC";
        List<Category> categories = new ArrayList<>();

        Connection conn = DatabaseConnection.getInstance().getConnection();
        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                categories.add(mapRow(rs));
            }
            return categories;

        } catch (SQLException e) {
            throw new RuntimeException("Kategoriler listelenirken bir veritabanı hatası oluştu.", e);
        }
    }

    public int addCategory(Category category) {
        SessionManager.getInstance().requirePermission(Permission.MANAGE_CATEGORIES);
        validateCategory(category);

        String sql = "INSERT INTO categories (name, description, image_path) VALUES (?, ?, ?)";
        Connection conn = DatabaseConnection.getInstance().getConnection();

        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, category.getName().trim());
            ps.setString(2, trimOrNull(category.getDescription()));
            ps.setString(3, trimOrNull(category.getImagePath()));

            ps.executeUpdate();

            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    int generatedId = keys.getInt(1);
                    category.setId(generatedId);
                    return generatedId;
                }
            }
            throw new RuntimeException("Kategori eklendi ancak kimlik (ID) bilgisi alınamadı.");

        } catch (SQLException e) {
            if (isUniqueViolation(e)) {
                throw new IllegalArgumentException("Bu isimde bir kategori zaten mevcut.");
            }
            throw new RuntimeException("Kategori eklenirken bir veritabanı hatası oluştu.", e);
        }
    }

    public void updateCategory(Category category) {
        SessionManager.getInstance().requirePermission(Permission.MANAGE_CATEGORIES);
        validateCategory(category);
        if (category.getId() <= 0) {
            throw new IllegalArgumentException("Güncellenecek geçerli bir kategori seçilmelidir.");
        }

        String sql = "UPDATE categories SET name = ?, description = ?, image_path = ? WHERE id = ?";
        Connection conn = DatabaseConnection.getInstance().getConnection();

        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, category.getName().trim());
            ps.setString(2, trimOrNull(category.getDescription()));
            ps.setString(3, trimOrNull(category.getImagePath()));
            ps.setInt(4, category.getId());

            int affectedRows = ps.executeUpdate();
            if (affectedRows == 0) {
                throw new IllegalArgumentException("Güncellenecek kategori bulunamadı.");
            }

        } catch (SQLException e) {
            if (isUniqueViolation(e)) {
                throw new IllegalArgumentException("Bu isimde başka bir kategori zaten mevcut.");
            }
            throw new RuntimeException("Kategori güncellenirken bir veritabanı hatası oluştu.", e);
        }
    }

    public boolean deleteCategory(int categoryId) {
        SessionManager.getInstance().requirePermission(Permission.MANAGE_CATEGORIES);
        if (categoryId <= 0) {
            return false;
        }

        Connection conn = DatabaseConnection.getInstance().getConnection();

        String countSql = "SELECT COUNT(*) FROM products WHERE category_id = ?";
        try (PreparedStatement countPs = conn.prepareStatement(countSql)) {
            countPs.setInt(1, categoryId);
            try (ResultSet rs = countPs.executeQuery()) {
                if (rs.next() && rs.getInt(1) > 0) {
                    return false;
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("Kategoriye bağlı ürünler kontrol edilirken hata oluştu.", e);
        }

        String deleteSql = "DELETE FROM categories WHERE id = ?";
        try (PreparedStatement deletePs = conn.prepareStatement(deleteSql)) {
            deletePs.setInt(1, categoryId);
            int affectedRows = deletePs.executeUpdate();
            return affectedRows > 0;

        } catch (SQLException e) {
            throw new RuntimeException("Kategori silinirken bir veritabanı hatası oluştu.", e);
        }
    }

    private Category mapRow(ResultSet rs) throws SQLException {
        return new Category(
                rs.getInt("id"),
                rs.getString("name"),
                rs.getString("description"),
                rs.getString("image_path")
        );
    }

    private void validateCategory(Category category) {
        if (category == null || category.getName() == null || category.getName().trim().isEmpty()) {
            throw new IllegalArgumentException("Kategori adı boş bırakılamaz.");
        }
    }

    private String trimOrNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private boolean isUniqueViolation(SQLException e) {
        return e.getMessage() != null
                && e.getMessage().toUpperCase(Locale.ROOT).contains("UNIQUE");
    }
}