package com.lunen.dao;

import com.lunen.db.DatabaseConnection;
import com.lunen.model.Product;
import com.lunen.model.ProductOption;
import com.lunen.model.ProductOptionValue;
import com.lunen.model.ProductVariant;
import com.lunen.security.Permission;
import com.lunen.security.SessionManager;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class ProductDAO {

    private static final String BASE_PRODUCT_SELECT =
            "SELECT p.id, p.category_id, c.name AS category_name, p.brand, p.name, "
                    + "       p.description, p.image_path, p.is_active, p.pc_part_type, p.created_at, p.created_by, "
                    + "       COALESCE(v_stats.min_price, 0.0) AS min_price, "
                    + "       COALESCE(r_stats.avg_rating, 0.0) AS avg_rating, "
                    + "       COALESCE(r_stats.review_count, 0) AS review_count "
                    + "FROM products p "
                    + "LEFT JOIN categories c ON c.id = p.category_id "
                    + "LEFT JOIN ( "
                    + "    SELECT product_id, MIN(price) AS min_price "
                    + "    FROM product_variants "
                    + "    WHERE is_active = 1 "
                    + "    GROUP BY product_id "
                    + ") v_stats ON v_stats.product_id = p.id "
                    + "LEFT JOIN ( "
                    + "    SELECT product_id, AVG(rating) AS avg_rating, COUNT(id) AS review_count "
                    + "    FROM product_reviews "
                    + "    GROUP BY product_id "
                    + ") r_stats ON r_stats.product_id = p.id ";

    // =========================================================================
    // 1. ÜRÜN (PRODUCT) İŞLEMLERİ
    // =========================================================================

    public List<Product> getAllProducts(boolean onlyActive) {
        String sql = BASE_PRODUCT_SELECT
                + (onlyActive ? "WHERE p.is_active = 1 " : "")
                + "ORDER BY p.id DESC";

        List<Product> products = new ArrayList<>();
        Connection conn = DatabaseConnection.getInstance().getConnection();

        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                products.add(mapProductRow(rs));
            }
            return products;

        } catch (SQLException e) {
            throw new RuntimeException("Ürünler listelenirken bir veritabanı hatası oluştu.", e);
        }
    }

    public List<Product> getNewestActiveProducts(int limit) {
        if (limit <= 0) {
            return new ArrayList<>();
        }

        String sql = BASE_PRODUCT_SELECT
                + "WHERE p.is_active = 1 "
                + "ORDER BY p.created_at DESC, p.id DESC "
                + "LIMIT ?";

        List<Product> products = new ArrayList<>();
        Connection conn = DatabaseConnection.getInstance().getConnection();

        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, limit);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    products.add(mapProductRow(rs));
                }
            }
            return products;

        } catch (SQLException e) {
            throw new RuntimeException("En yeni ürünler getirilirken bir veritabanı hatası oluştu.", e);
        }
    }

    public List<Product> searchActiveProducts(String keyword, Integer categoryId, Double minPrice, Double maxPrice) {
        StringBuilder sql = new StringBuilder(BASE_PRODUCT_SELECT);
        sql.append("WHERE p.is_active = 1 ");

        List<Object> params = new ArrayList<>();

        if (keyword != null && !keyword.trim().isEmpty()) {
            String pattern = "%" + keyword.trim().toLowerCase(Locale.ROOT) + "%";
            sql.append("AND (LOWER(p.name) LIKE ? OR LOWER(COALESCE(p.brand, '')) LIKE ? "
                    + "OR LOWER(COALESCE(p.description, '')) LIKE ? OR LOWER(COALESCE(c.name, '')) LIKE ?) ");
            params.add(pattern);
            params.add(pattern);
            params.add(pattern);
            params.add(pattern);
        }

        if (categoryId != null && categoryId > 0) {
            sql.append("AND p.category_id = ? ");
            params.add(categoryId);
        }

        if (minPrice != null) {
            sql.append("AND COALESCE(v_stats.min_price, 0.0) >= ? ");
            params.add(minPrice);
        }

        if (maxPrice != null) {
            sql.append("AND COALESCE(v_stats.min_price, 0.0) <= ? ");
            params.add(maxPrice);
        }

        sql.append("ORDER BY p.created_at DESC, p.id DESC");

        List<Product> products = new ArrayList<>();
        Connection conn = DatabaseConnection.getInstance().getConnection();

        try (PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            for (int i = 0; i < params.size(); i++) {
                ps.setObject(i + 1, params.get(i));
            }

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    products.add(mapProductRow(rs));
                }
            }
            return products;

        } catch (SQLException e) {
            throw new RuntimeException("Ürün araması yapılırken bir veritabanı hatası oluştu.", e);
        }
    }

    public Product getProductById(int productId) {
        if (productId <= 0) {
            return null;
        }

        String sql = BASE_PRODUCT_SELECT + "WHERE p.id = ?";
        Connection conn = DatabaseConnection.getInstance().getConnection();

        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, productId);

            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return mapProductRow(rs);
                }
            }
            return null;

        } catch (SQLException e) {
            throw new RuntimeException("Ürün detayı getirilirken bir veritabanı hatası oluştu.", e);
        }
    }

    public int addProduct(Product product) {
        requireCatalogPermission();
        validateProduct(product);

        Integer createdBy = product.getCreatedBy();
        if (createdBy == null && SessionManager.getInstance().isLoggedIn()) {
            createdBy = SessionManager.getInstance().getCurrentUser().getId();
            product.setCreatedBy(createdBy);
        }

        String sql = "INSERT INTO products "
                + "(category_id, brand, name, description, image_path, is_active, pc_part_type, created_at, created_by) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, COALESCE(?, datetime('now', 'localtime')), ?)";

        Connection conn = DatabaseConnection.getInstance().getConnection();
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, product.getCategoryId());
            ps.setString(2, defaultIfBlank(product.getBrand(), "LUNEN"));
            ps.setString(3, product.getName().trim());
            ps.setString(4, trimOrNull(product.getDescription()));
            ps.setString(5, trimOrNull(product.getImagePath()));
            ps.setInt(6, product.isActive() ? 1 : 0);
            ps.setString(7, trimOrNull(product.getPcPartType()));

            String createdAt = trimOrNull(product.getCreatedAt());
            if (createdAt == null) {
                ps.setNull(8, Types.VARCHAR);
            } else {
                ps.setString(8, createdAt);
            }

            if (createdBy == null) {
                ps.setNull(9, Types.INTEGER);
            } else {
                ps.setInt(9, createdBy);
            }

            ps.executeUpdate();

            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    int generatedId = keys.getInt(1);
                    product.setId(generatedId);
                    return generatedId;
                }
            }
            throw new RuntimeException("Ürün eklendi ancak kimlik (ID) bilgisi alınamadı.");

        } catch (SQLException e) {
            throw new RuntimeException("Ürün eklenirken bir veritabanı hatası oluştu.", e);
        }
    }

    public void updateProduct(Product product) {
        requireCatalogPermission();
        validateProduct(product);
        if (product.getId() <= 0) {
            throw new IllegalArgumentException("Güncellenecek geçerli bir ürün seçilmelidir.");
        }

        String sql = "UPDATE products "
                + "SET category_id = ?, brand = ?, name = ?, description = ?, "
                + "    image_path = ?, is_active = ?, pc_part_type = ? "
                + "WHERE id = ?";

        Connection conn = DatabaseConnection.getInstance().getConnection();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, product.getCategoryId());
            ps.setString(2, defaultIfBlank(product.getBrand(), "LUNEN"));
            ps.setString(3, product.getName().trim());
            ps.setString(4, trimOrNull(product.getDescription()));
            ps.setString(5, trimOrNull(product.getImagePath()));
            ps.setInt(6, product.isActive() ? 1 : 0);
            ps.setString(7, trimOrNull(product.getPcPartType()));
            ps.setInt(8, product.getId());

            int affectedRows = ps.executeUpdate();
            if (affectedRows == 0) {
                throw new IllegalArgumentException("Güncellenecek ürün bulunamadı.");
            }

        } catch (SQLException e) {
            throw new RuntimeException("Ürün güncellenirken bir veritabanı hatası oluştu.", e);
        }
    }

    public boolean deleteOrDeactivateProduct(int productId) {
        requireCatalogPermission();
        if (productId <= 0) {
            return false;
        }

        Connection conn = DatabaseConnection.getInstance().getConnection();

        String orderCheckSql = "SELECT COUNT(*) "
                + "FROM order_items oi "
                + "JOIN product_variants pv ON pv.id = oi.variant_id "
                + "WHERE pv.product_id = ?";

        boolean hasOrders = false;
        try (PreparedStatement ps = conn.prepareStatement(orderCheckSql)) {
            ps.setInt(1, productId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next() && rs.getInt(1) > 0) {
                    hasOrders = true;
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("Ürüne ait sipariş kayıtları kontrol edilirken hata oluştu.", e);
        }

        boolean previousAutoCommit = true;
        try {
            previousAutoCommit = conn.getAutoCommit();
            conn.setAutoCommit(false);

            if (hasOrders) {
                try (PreparedStatement psProd = conn.prepareStatement(
                        "UPDATE products SET is_active = 0 WHERE id = ?");
                     PreparedStatement psVar = conn.prepareStatement(
                             "UPDATE product_variants SET is_active = 0 WHERE product_id = ?")) {
                    psProd.setInt(1, productId);
                    psProd.executeUpdate();

                    psVar.setInt(1, productId);
                    psVar.executeUpdate();
                }
                conn.commit();
                return false;
            } else {
                try (PreparedStatement psCart = conn.prepareStatement(
                        "DELETE FROM cart_items WHERE variant_id IN (SELECT id FROM product_variants WHERE product_id = ?)");
                     PreparedStatement psVar = conn.prepareStatement(
                             "DELETE FROM product_variants WHERE product_id = ?");
                     PreparedStatement psProd = conn.prepareStatement(
                             "DELETE FROM products WHERE id = ?")) {

                    psCart.setInt(1, productId);
                    psCart.executeUpdate();

                    psVar.setInt(1, productId);
                    psVar.executeUpdate();

                    psProd.setInt(1, productId);
                    int affected = psProd.executeUpdate();

                    conn.commit();
                    return affected > 0;
                }
            }

        } catch (SQLException e) {
            rollbackQuietly(conn);
            throw new RuntimeException("Ürün silinirken/pasife alınırken bir veritabanı hatası oluştu.", e);
        } finally {
            restoreAutoCommit(conn, previousAutoCommit);
        }
    }

    public void setProductActive(int productId, boolean active) {
        requireCatalogPermission();
        if (productId <= 0) {
            throw new IllegalArgumentException("Geçerli bir ürün seçilmelidir.");
        }

        String sql = "UPDATE products SET is_active = ? WHERE id = ?";
        Connection conn = DatabaseConnection.getInstance().getConnection();

        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, active ? 1 : 0);
            ps.setInt(2, productId);

            int affected = ps.executeUpdate();
            if (affected == 0) {
                throw new IllegalArgumentException("Durumu güncellenecek ürün bulunamadı.");
            }

        } catch (SQLException e) {
            throw new RuntimeException("Ürün aktiflik durumu güncellenirken bir veritabanı hatası oluştu.", e);
        }
    }

    // =========================================================================
    // 2. DİNAMİK SEÇENEKLER (OPTIONS & VALUES)
    // =========================================================================

    public List<ProductOption> getOptionsWithValues(int productId) {
        if (productId <= 0) {
            return new ArrayList<>();
        }

        String sql = "SELECT po.id AS option_id, po.product_id, po.option_name, "
                + "       pov.id AS value_id, pov.value_name "
                + "FROM product_options po "
                + "LEFT JOIN product_option_values pov ON pov.option_id = po.id "
                + "WHERE po.product_id = ? "
                + "ORDER BY po.id ASC, pov.id ASC";

        Map<Integer, ProductOption> optionMap = new LinkedHashMap<>();
        Connection conn = DatabaseConnection.getInstance().getConnection();

        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, productId);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    int optionId = rs.getInt("option_id");
                    ProductOption option = optionMap.get(optionId);
                    if (option == null) {
                        option = new ProductOption(optionId, rs.getInt("product_id"), rs.getString("option_name"));
                        optionMap.put(optionId, option);
                    }

                    int valueId = rs.getInt("value_id");
                    if (!rs.wasNull()) {
                        option.getValues().add(new ProductOptionValue(valueId, optionId, rs.getString("value_name")));
                    }
                }
            }
            return new ArrayList<>(optionMap.values());

        } catch (SQLException e) {
            throw new RuntimeException("Ürün seçenekleri getirilirken bir veritabanı hatası oluştu.", e);
        }
    }

    public int addProductOption(int productId, String optionName) {
        requireCatalogPermission();
        if (productId <= 0) {
            throw new IllegalArgumentException("Seçenek eklemek için geçerli bir ürün seçilmelidir.");
        }
        if (optionName == null || optionName.trim().isEmpty()) {
            throw new IllegalArgumentException("Seçenek grubu adı boş bırakılamaz.");
        }

        String sql = "INSERT INTO product_options (product_id, option_name) VALUES (?, ?)";
        Connection conn = DatabaseConnection.getInstance().getConnection();

        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, productId);
            ps.setString(2, optionName.trim());
            ps.executeUpdate();

            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    return keys.getInt(1);
                }
            }
            throw new RuntimeException("Seçenek eklendi ancak kimlik (ID) bilgisi alınamadı.");

        } catch (SQLException e) {
            if (isUniqueViolation(e)) {
                throw new IllegalArgumentException("Bu üründe aynı isimde bir seçenek grubu zaten mevcut.");
            }
            throw new RuntimeException("Ürün seçeneği eklenirken bir veritabanı hatası oluştu.", e);
        }
    }

    public int addOptionValue(int optionId, String valueName) {
        requireCatalogPermission();
        if (optionId <= 0) {
            throw new IllegalArgumentException("Değer eklemek için geçerli bir seçenek grubu seçilmelidir.");
        }
        if (valueName == null || valueName.trim().isEmpty()) {
            throw new IllegalArgumentException("Seçenek değeri boş bırakılamaz.");
        }

        String sql = "INSERT INTO product_option_values (option_id, value_name) VALUES (?, ?)";
        Connection conn = DatabaseConnection.getInstance().getConnection();

        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, optionId);
            ps.setString(2, valueName.trim());
            ps.executeUpdate();

            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    return keys.getInt(1);
                }
            }
            throw new RuntimeException("Seçenek değeri eklendi ancak kimlik (ID) bilgisi alınamadı.");

        } catch (SQLException e) {
            if (isUniqueViolation(e)) {
                throw new IllegalArgumentException("Bu seçenek grubunda aynı değer zaten mevcut.");
            }
            throw new RuntimeException("Seçenek değeri eklenirken bir veritabanı hatası oluştu.", e);
        }
    }

    public void deleteProductOption(int optionId) {
        requireCatalogPermission();
        if (optionId <= 0) {
            throw new IllegalArgumentException("Silinecek geçerli bir seçenek seçilmelidir.");
        }

        String sql = "DELETE FROM product_options WHERE id = ?";
        Connection conn = DatabaseConnection.getInstance().getConnection();

        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, optionId);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Ürün seçeneği silinirken bir veritabanı hatası oluştu.", e);
        }
    }

    // =========================================================================
    // 3. VARYANTLAR VE STOK YÖNETİMİ
    // =========================================================================

    public List<ProductVariant> getVariantsByProductId(int productId, boolean onlyActive) {
        if (productId <= 0) {
            return new ArrayList<>();
        }

        String sql = "SELECT pv.id, pv.product_id, p.name AS product_name, pv.display_name, "
                + "       pv.price, pv.stock, pv.image_path, pv.is_active "
                + "FROM product_variants pv "
                + "JOIN products p ON p.id = pv.product_id "
                + "WHERE pv.product_id = ? "
                + (onlyActive ? "AND pv.is_active = 1 " : "")
                + "ORDER BY pv.id ASC";

        List<ProductVariant> variants = new ArrayList<>();
        Connection conn = DatabaseConnection.getInstance().getConnection();

        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, productId);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    variants.add(mapVariantRow(rs));
                }
            }

            populateVariantOptions(conn, variants);
            return variants;

        } catch (SQLException e) {
            throw new RuntimeException("Ürün varyantları getirilirken bir veritabanı hatası oluştu.", e);
        }
    }

    public List<ProductVariant> getActiveVariantsByPartType(String pcPartType) {
        if (pcPartType == null || pcPartType.trim().isEmpty()) {
            return new ArrayList<>();
        }

        String sql = "SELECT pv.id, pv.product_id, p.name AS product_name, pv.display_name, "
                + "       pv.price, pv.stock, pv.image_path, pv.is_active "
                + "FROM product_variants pv "
                + "JOIN products p ON p.id = pv.product_id "
                + "WHERE p.is_active = 1 AND pv.is_active = 1 "
                + "  AND UPPER(p.pc_part_type) = UPPER(?) "
                + "ORDER BY pv.price ASC, pv.id ASC";

        List<ProductVariant> variants = new ArrayList<>();
        Connection conn = DatabaseConnection.getInstance().getConnection();

        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, pcPartType.trim());

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    variants.add(mapVariantRow(rs));
                }
            }

            populateVariantOptions(conn, variants);
            return variants;

        } catch (SQLException e) {
            throw new RuntimeException("PC bileşen varyantları getirilirken bir veritabanı hatası oluştu.", e);
        }
    }

    public ProductVariant getVariantById(int variantId) {
        if (variantId <= 0) {
            return null;
        }

        String sql = "SELECT pv.id, pv.product_id, p.name AS product_name, pv.display_name, "
                + "       pv.price, pv.stock, pv.image_path, pv.is_active "
                + "FROM product_variants pv "
                + "JOIN products p ON p.id = pv.product_id "
                + "WHERE pv.id = ?";

        Connection conn = DatabaseConnection.getInstance().getConnection();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, variantId);

            ProductVariant variant = null;
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    variant = mapVariantRow(rs);
                }
            }

            if (variant != null) {
                populateVariantOptions(conn, List.of(variant));
            }
            return variant;

        } catch (SQLException e) {
            throw new RuntimeException("Varyant bilgisi getirilirken bir veritabanı hatası oluştu.", e);
        }
    }

    public int addVariant(ProductVariant variant, List<Integer> optionValueIds) {
        requireCatalogPermission();
        validateVariant(variant);

        String insertVariantSql = "INSERT INTO product_variants "
                + "(product_id, display_name, price, stock, image_path, is_active) "
                + "VALUES (?, ?, ?, ?, ?, ?)";
        String insertLinkSql = "INSERT INTO variant_option_values (variant_id, option_value_id) VALUES (?, ?)";

        Connection conn = DatabaseConnection.getInstance().getConnection();
        boolean previousAutoCommit = true;

        try {
            previousAutoCommit = conn.getAutoCommit();
            conn.setAutoCommit(false);

            int variantId;
            try (PreparedStatement ps = conn.prepareStatement(insertVariantSql, Statement.RETURN_GENERATED_KEYS)) {
                ps.setInt(1, variant.getProductId());
                ps.setString(2, defaultIfBlank(variant.getDisplayName(), "Standart"));
                ps.setDouble(3, variant.getPrice());
                ps.setInt(4, variant.getStock());
                ps.setString(5, trimOrNull(variant.getImagePath()));
                ps.setInt(6, variant.isActive() ? 1 : 0);

                ps.executeUpdate();

                try (ResultSet keys = ps.getGeneratedKeys()) {
                    if (!keys.next()) {
                        throw new SQLException("Varyant eklendi ancak ID alınamadı.");
                    }
                    variantId = keys.getInt(1);
                    variant.setId(variantId);
                }
            }

            if (optionValueIds != null && !optionValueIds.isEmpty()) {
                try (PreparedStatement linkPs = conn.prepareStatement(insertLinkSql)) {
                    for (Integer valueId : optionValueIds) {
                        if (valueId != null && valueId > 0) {
                            linkPs.setInt(1, variantId);
                            linkPs.setInt(2, valueId);
                            linkPs.executeUpdate();
                        }
                    }
                }
            }

            conn.commit();
            return variantId;

        } catch (SQLException e) {
            rollbackQuietly(conn);
            throw new RuntimeException("Ürün varyantı eklenirken bir veritabanı hatası oluştu.", e);
        } finally {
            restoreAutoCommit(conn, previousAutoCommit);
        }
    }

    public void updateVariant(ProductVariant variant) {
        requireCatalogPermission();
        validateVariant(variant);
        if (variant.getId() <= 0) {
            throw new IllegalArgumentException("Güncellenecek geçerli bir varyant seçilmelidir.");
        }

        String sql = "UPDATE product_variants "
                + "SET display_name = ?, price = ?, stock = ?, image_path = ?, is_active = ? "
                + "WHERE id = ?";

        Connection conn = DatabaseConnection.getInstance().getConnection();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, defaultIfBlank(variant.getDisplayName(), "Standart"));
            ps.setDouble(2, variant.getPrice());
            ps.setInt(3, variant.getStock());
            ps.setString(4, trimOrNull(variant.getImagePath()));
            ps.setInt(5, variant.isActive() ? 1 : 0);
            ps.setInt(6, variant.getId());

            int affected = ps.executeUpdate();
            if (affected == 0) {
                throw new IllegalArgumentException("Güncellenecek varyant bulunamadı.");
            }

        } catch (SQLException e) {
            throw new RuntimeException("Varyant güncellenirken bir veritabanı hatası oluştu.", e);
        }
    }

    public void changeVariantStock(int variantId, int delta) {
        if (variantId <= 0) {
            throw new IllegalArgumentException("Stok güncellenecek geçerli bir varyant belirtilmelidir.");
        }
        if (delta == 0) {
            return;
        }

        String sql = "UPDATE product_variants "
                + "SET stock = stock + ? "
                + "WHERE id = ? AND (stock + ?) >= 0";

        Connection conn = DatabaseConnection.getInstance().getConnection();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, delta);
            ps.setInt(2, variantId);
            ps.setInt(3, delta);

            int affected = ps.executeUpdate();
            if (affected == 0) {
                if (getVariantById(variantId) == null) {
                    throw new IllegalArgumentException("Stok güncellenecek varyant bulunamadı.");
                }
                throw new IllegalStateException("Yetersiz stok! Talep edilen miktar mevcut stoktan fazla.");
            }

        } catch (SQLException e) {
            throw new RuntimeException("Stok güncellenirken bir veritabanı hatası oluştu.", e);
        }
    }

    // =========================================================================
    // 4. YARDIMCI METOTLAR
    // =========================================================================

    private void requireCatalogPermission() {
        SessionManager.getInstance().requirePermission(Permission.MANAGE_PRODUCTS);
    }

    private void populateVariantOptions(Connection conn, List<ProductVariant> variants) throws SQLException {
        if (variants == null || variants.isEmpty()) {
            return;
        }

        Map<Integer, ProductVariant> variantMap = new LinkedHashMap<>();
        StringBuilder placeholders = new StringBuilder();
        for (int i = 0; i < variants.size(); i++) {
            ProductVariant v = variants.get(i);
            v.setOptions(new LinkedHashMap<>());
            variantMap.put(v.getId(), v);
            if (i > 0) {
                placeholders.append(", ");
            }
            placeholders.append("?");
        }

        String sql = "SELECT vov.variant_id, po.option_name, pov.value_name "
                + "FROM variant_option_values vov "
                + "JOIN product_option_values pov ON pov.id = vov.option_value_id "
                + "JOIN product_options po ON po.id = pov.option_id "
                + "WHERE vov.variant_id IN (" + placeholders + ") "
                + "ORDER BY po.id ASC, pov.id ASC";

        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            int idx = 1;
            for (Integer variantId : variantMap.keySet()) {
                ps.setInt(idx++, variantId);
            }

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    ProductVariant variant = variantMap.get(rs.getInt("variant_id"));
                    if (variant != null) {
                        variant.getOptions().put(rs.getString("option_name"), rs.getString("value_name"));
                    }
                }
            }
        }
    }

    private Product mapProductRow(ResultSet rs) throws SQLException {
        Product product = new Product();
        product.setId(rs.getInt("id"));
        product.setCategoryId(rs.getInt("category_id"));
        product.setCategoryName(rs.getString("category_name"));
        product.setBrand(rs.getString("brand"));
        product.setName(rs.getString("name"));
        product.setDescription(rs.getString("description"));
        product.setImagePath(rs.getString("image_path"));
        product.setActive(rs.getInt("is_active") == 1);
        product.setPcPartType(rs.getString("pc_part_type"));
        product.setCreatedAt(rs.getString("created_at"));

        int rawCreatedBy = rs.getInt("created_by");
        product.setCreatedBy(rs.wasNull() ? null : rawCreatedBy);

        product.setMinPrice(rs.getDouble("min_price"));
        product.setAverageRating(rs.getDouble("avg_rating"));
        product.setReviewCount(rs.getInt("review_count"));
        return product;
    }

    private ProductVariant mapVariantRow(ResultSet rs) throws SQLException {
        ProductVariant variant = new ProductVariant();
        variant.setId(rs.getInt("id"));
        variant.setProductId(rs.getInt("product_id"));
        variant.setProductName(rs.getString("product_name"));
        variant.setDisplayName(rs.getString("display_name"));
        variant.setPrice(rs.getDouble("price"));
        variant.setStock(rs.getInt("stock"));
        variant.setImagePath(rs.getString("image_path"));
        variant.setActive(rs.getInt("is_active") == 1);
        return variant;
    }

    private void validateProduct(Product product) {
        if (product == null) {
            throw new IllegalArgumentException("Ürün bilgisi boş olamaz.");
        }
        if (product.getCategoryId() <= 0) {
            throw new IllegalArgumentException("Geçerli bir kategori seçilmelidir.");
        }
        if (product.getName() == null || product.getName().trim().isEmpty()) {
            throw new IllegalArgumentException("Ürün adı boş bırakılamaz.");
        }
    }

    private void validateVariant(ProductVariant variant) {
        if (variant == null) {
            throw new IllegalArgumentException("Varyant bilgisi boş olamaz.");
        }
        if (variant.getProductId() <= 0) {
            throw new IllegalArgumentException("Varyant geçerli bir ürüne bağlı olmalıdır.");
        }
        if (variant.getPrice() < 0) {
            throw new IllegalArgumentException("Varyant fiyatı 0'dan küçük olamaz.");
        }
        if (variant.getStock() < 0) {
            throw new IllegalArgumentException("Stok miktarı 0'dan küçük olamaz.");
        }
    }

    private String trimOrNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private String defaultIfBlank(String value, String fallback) {
        String trimmed = trimOrNull(value);
        return trimmed != null ? trimmed : fallback;
    }

    private boolean isUniqueViolation(SQLException e) {
        return e.getMessage() != null
                && e.getMessage().toUpperCase(Locale.ROOT).contains("UNIQUE");
    }

    private void rollbackQuietly(Connection conn) {
        try {
            if (conn != null && !conn.getAutoCommit()) {
                conn.rollback();
            }
        } catch (SQLException ignored) {
        }
    }

    private void restoreAutoCommit(Connection conn, boolean previousAutoCommit) {
        try {
            if (conn != null) {
                conn.setAutoCommit(previousAutoCommit);
            }
        } catch (SQLException ignored) {
        }
    }
}