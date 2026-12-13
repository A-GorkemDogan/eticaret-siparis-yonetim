package com.lunen.dao;

import com.lunen.db.DatabaseConnection;
import com.lunen.model.Product;
import com.lunen.model.ProductDescriptionBlock;
import com.lunen.model.ProductImage;
import com.lunen.model.ProductOption;
import com.lunen.model.ProductOptionValue;
import com.lunen.model.ProductSpec;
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
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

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

        String sql = "SELECT po.id AS option_id, po.product_id, po.option_name, po.is_primary, "
                + "       pov.id AS value_id, pov.value_name "
                + "FROM product_options po "
                + "LEFT JOIN product_option_values pov ON pov.option_id = po.id "
                + "WHERE po.product_id = ? "
                + "ORDER BY po.is_primary DESC, po.id ASC, pov.id ASC";

        Map<Integer, ProductOption> optionMap = new LinkedHashMap<>();
        Connection conn = DatabaseConnection.getInstance().getConnection();

        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, productId);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    int optionId = rs.getInt("option_id");
                    ProductOption option = optionMap.get(optionId);
                    if (option == null) {
                        option = new ProductOption(
                                optionId,
                                rs.getInt("product_id"),
                                rs.getString("option_name"),
                                rs.getInt("is_primary") == 1
                        );
                        optionMap.put(optionId, option);
                    }

                    int valueId = rs.getInt("value_id");
                    if (!rs.wasNull()) {
                        option.getValues().add(new ProductOptionValue(valueId, optionId, rs.getString("value_name")));
                    }
                }
            }

            List<ProductOption> result = new ArrayList<>(optionMap.values());
            if (!result.isEmpty() && result.stream().noneMatch(ProductOption::isPrimary)) {
                result.get(0).setPrimary(true);
            }
            return result;

        } catch (SQLException e) {
            throw new RuntimeException("Ürün seçenekleri getirilirken bir veritabanı hatası oluştu.", e);
        }
    }

    public int addProductOption(int productId, String optionName) {
        return addProductOption(productId, optionName, false);
    }

    public int addProductOption(int productId, String optionName, boolean isPrimary) {
        requireCatalogPermission();
        if (productId <= 0) {
            throw new IllegalArgumentException("Seçenek eklemek için geçerli bir ürün seçilmelidir.");
        }
        if (optionName == null || optionName.trim().isEmpty()) {
            throw new IllegalArgumentException("Seçenek grubu adı boş bırakılamaz.");
        }

        String insertSql = "INSERT INTO product_options (product_id, option_name, is_primary) VALUES (?, ?, ?)";
        Connection conn = DatabaseConnection.getInstance().getConnection();

        try (PreparedStatement ps = conn.prepareStatement(insertSql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, productId);
            ps.setString(2, optionName.trim());
            ps.setInt(3, isPrimary ? 1 : 0);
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
    // 4. ÜRÜN ZENGİNLEŞTİRME (ÇOKLU GÖRSEL, AÇIKLAMA BLOKLARI, TEKNİK ÖZELLİKLER)
    // =========================================================================

    public static class CompleteProductData {
        private Product product;
        private List<ProductOption> options = new ArrayList<>();
        private List<ProductVariant> variants = new ArrayList<>();
        private List<ProductImage> images = new ArrayList<>();
        private List<ProductDescriptionBlock> descriptionBlocks = new ArrayList<>();
        private List<ProductSpec> specs = new ArrayList<>();

        public CompleteProductData() {
        }

        public CompleteProductData(Product product,
                                   List<ProductOption> options,
                                   List<ProductVariant> variants,
                                   List<ProductImage> images,
                                   List<ProductDescriptionBlock> descriptionBlocks,
                                   List<ProductSpec> specs) {
            this.product = product;
            this.options = options != null ? options : new ArrayList<>();
            this.variants = variants != null ? variants : new ArrayList<>();
            this.images = images != null ? images : new ArrayList<>();
            this.descriptionBlocks = descriptionBlocks != null ? descriptionBlocks : new ArrayList<>();
            this.specs = specs != null ? specs : new ArrayList<>();
        }

        public Product getProduct() { return product; }
        public void setProduct(Product product) { this.product = product; }

        public List<ProductOption> getOptions() { return options; }
        public void setOptions(List<ProductOption> options) {
            this.options = options != null ? options : new ArrayList<>();
        }

        public List<ProductVariant> getVariants() { return variants; }
        public void setVariants(List<ProductVariant> variants) {
            this.variants = variants != null ? variants : new ArrayList<>();
        }

        public List<ProductImage> getImages() { return images; }
        public void setImages(List<ProductImage> images) {
            this.images = images != null ? images : new ArrayList<>();
        }

        public List<ProductDescriptionBlock> getDescriptionBlocks() { return descriptionBlocks; }
        public void setDescriptionBlocks(List<ProductDescriptionBlock> descriptionBlocks) {
            this.descriptionBlocks = descriptionBlocks != null ? descriptionBlocks : new ArrayList<>();
        }

        public List<ProductSpec> getSpecs() { return specs; }
        public void setSpecs(List<ProductSpec> specs) {
            this.specs = specs != null ? specs : new ArrayList<>();
        }
    }

    public List<ProductImage> getProductImages(int productId) {
        if (productId <= 0) {
            return new ArrayList<>();
        }

        String sql = "SELECT pi.id, pi.product_id, pi.option_value_id, pi.variant_id, pi.image_path, pi.display_order, "
                + "       pov.value_name, po.option_name, pv.display_name AS variant_display_name "
                + "FROM product_images pi "
                + "LEFT JOIN product_option_values pov ON pov.id = pi.option_value_id "
                + "LEFT JOIN product_options po ON po.id = pov.option_id "
                + "LEFT JOIN product_variants pv ON pv.id = pi.variant_id "
                + "WHERE pi.product_id = ? "
                + "ORDER BY pi.display_order ASC, pi.id ASC";

        List<ProductImage> list = new ArrayList<>();
        Connection conn = DatabaseConnection.getInstance().getConnection();

        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, productId);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    ProductImage img = new ProductImage();
                    img.setId(rs.getInt("id"));
                    img.setProductId(rs.getInt("product_id"));
                    int optValId = rs.getInt("option_value_id");
                    img.setOptionValueId(rs.wasNull() ? null : optValId);
                    int varId = rs.getInt("variant_id");
                    img.setVariantId(rs.wasNull() ? null : varId);
                    img.setOptionValueName(rs.getString("value_name"));
                    img.setOptionName(rs.getString("option_name"));
                    img.setVariantDisplayName(rs.getString("variant_display_name"));
                    img.setImagePath(rs.getString("image_path"));
                    img.setDisplayOrder(rs.getInt("display_order"));
                    list.add(img);
                }
            }
            return list;

        } catch (SQLException e) {
            throw new RuntimeException("Ürün görselleri getirilirken bir veritabanı hatası oluştu.", e);
        }
    }

    public void replaceProductImages(int productId, List<ProductImage> images) {
        requireCatalogPermission();
        if (productId <= 0) {
            throw new IllegalArgumentException("Görselleri güncellenecek geçerli bir ürün belirtilmelidir.");
        }

        Connection conn = DatabaseConnection.getInstance().getConnection();
        boolean previousAutoCommit = true;

        try {
            previousAutoCommit = conn.getAutoCommit();
            conn.setAutoCommit(false);

            OptionValueLookup lookup = loadOptionValueLookup(conn, productId);
            List<ProductVariant> existingVariants = getVariantsByProductId(productId, false);
            replaceProductImagesInternal(conn, productId, images, lookup, existingVariants);

            conn.commit();
        } catch (RuntimeException e) {
            rollbackQuietly(conn);
            throw e;
        } catch (SQLException e) {
            rollbackQuietly(conn);
            throw new RuntimeException("Ürün görselleri kaydedilirken bir veritabanı hatası oluştu.", e);
        } finally {
            restoreAutoCommit(conn, previousAutoCommit);
        }
    }

    public List<ProductDescriptionBlock> getDescriptionBlocks(int productId) {
        if (productId <= 0) {
            return new ArrayList<>();
        }

        String sql = "SELECT id, product_id, layout_type, title, body_text, image_path, display_order "
                + "FROM product_description_blocks "
                + "WHERE product_id = ? "
                + "ORDER BY display_order ASC, id ASC";

        List<ProductDescriptionBlock> blocks = new ArrayList<>();
        Connection conn = DatabaseConnection.getInstance().getConnection();

        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, productId);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    ProductDescriptionBlock block = new ProductDescriptionBlock();
                    block.setId(rs.getInt("id"));
                    block.setProductId(rs.getInt("product_id"));
                    block.setLayoutType(rs.getString("layout_type"));
                    block.setTitle(rs.getString("title"));
                    block.setBodyText(rs.getString("body_text"));
                    block.setImagePath(rs.getString("image_path"));
                    block.setDisplayOrder(rs.getInt("display_order"));
                    blocks.add(block);
                }
            }
            return blocks;

        } catch (SQLException e) {
            throw new RuntimeException("Ürün açıklama blokları getirilirken bir veritabanı hatası oluştu.", e);
        }
    }

    public void replaceDescriptionBlocks(int productId, List<ProductDescriptionBlock> blocks) {
        requireCatalogPermission();
        if (productId <= 0) {
            throw new IllegalArgumentException("Açıklama blokları güncellenecek geçerli bir ürün belirtilmelidir.");
        }

        Connection conn = DatabaseConnection.getInstance().getConnection();
        boolean previousAutoCommit = true;

        try {
            previousAutoCommit = conn.getAutoCommit();
            conn.setAutoCommit(false);

            replaceDescriptionBlocksInternal(conn, productId, blocks);

            conn.commit();
        } catch (RuntimeException e) {
            rollbackQuietly(conn);
            throw e;
        } catch (SQLException e) {
            rollbackQuietly(conn);
            throw new RuntimeException("Ürün açıklama blokları kaydedilirken bir veritabanı hatası oluştu.", e);
        } finally {
            restoreAutoCommit(conn, previousAutoCommit);
        }
    }

    public List<ProductSpec> getProductSpecs(int productId) {
        if (productId <= 0) {
            return new ArrayList<>();
        }

        String sql = "SELECT id, product_id, spec_key, spec_value, display_order "
                + "FROM product_specs "
                + "WHERE product_id = ? "
                + "ORDER BY display_order ASC, id ASC";

        List<ProductSpec> specs = new ArrayList<>();
        Connection conn = DatabaseConnection.getInstance().getConnection();

        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, productId);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    ProductSpec spec = new ProductSpec();
                    spec.setId(rs.getInt("id"));
                    spec.setProductId(rs.getInt("product_id"));
                    spec.setSpecKey(rs.getString("spec_key"));
                    spec.setSpecValue(rs.getString("spec_value"));
                    spec.setDisplayOrder(rs.getInt("display_order"));
                    specs.add(spec);
                }
            }
            return specs;

        } catch (SQLException e) {
            throw new RuntimeException("Ürün teknik özellikleri getirilirken bir veritabanı hatası oluştu.", e);
        }
    }

    public void replaceProductSpecs(int productId, List<ProductSpec> specs) {
        requireCatalogPermission();
        if (productId <= 0) {
            throw new IllegalArgumentException("Teknik özellikleri güncellenecek geçerli bir ürün belirtilmelidir.");
        }

        Connection conn = DatabaseConnection.getInstance().getConnection();
        boolean previousAutoCommit = true;

        try {
            previousAutoCommit = conn.getAutoCommit();
            conn.setAutoCommit(false);

            replaceProductSpecsInternal(conn, productId, specs);

            conn.commit();
        } catch (RuntimeException e) {
            rollbackQuietly(conn);
            throw e;
        } catch (SQLException e) {
            rollbackQuietly(conn);
            throw new RuntimeException("Ürün teknik özellikleri kaydedilirken bir veritabanı hatası oluştu.", e);
        } finally {
            restoreAutoCommit(conn, previousAutoCommit);
        }
    }

    public int saveCompleteProduct(CompleteProductData data) {
        if (data == null) {
            throw new IllegalArgumentException("Kaydedilecek ürün verisi boş olamaz.");
        }
        return saveCompleteProduct(
                data.getProduct(),
                data.getOptions(),
                data.getVariants(),
                data.getImages(),
                data.getDescriptionBlocks(),
                data.getSpecs()
        );
    }

    /**
     * Yeni ürün eklerken veya mevcut ürünü düzenlerken tek bir atomik transaction içinde
     * ana ürünü, çoklu ana/alt seçenek gruplarını, seçenek değerlerini, varyantları (sipariş FK korumalı),
     * kombinasyon bazlı çoklu görselleri, zengin açıklama bloklarını ve teknik özellikleri kaydeder/günceller.
     */
    public int saveCompleteProduct(Product product,
                                   List<ProductOption> options,
                                   List<ProductVariant> variants,
                                   List<ProductImage> images,
                                   List<ProductDescriptionBlock> descriptionBlocks,
                                   List<ProductSpec> specs) {
        requireCatalogPermission();
        validateProduct(product);
        if (variants == null || variants.isEmpty()) {
            throw new IllegalArgumentException("Ürün kaydedilirken en az bir varyant belirtilmelidir.");
        }
        for (ProductVariant v : variants) {
            if (v == null) {
                throw new IllegalArgumentException("Varyant bilgisi boş olamaz.");
            }
            if (v.getPrice() < 0) {
                throw new IllegalArgumentException("Varyant fiyatı 0'dan küçük olamaz.");
            }
            if (v.getStock() < 0) {
                throw new IllegalArgumentException("Stok miktarı 0'dan küçük olamaz.");
            }
        }

        Connection conn = DatabaseConnection.getInstance().getConnection();
        boolean previousAutoCommit = true;

        try {
            previousAutoCommit = conn.getAutoCommit();
            conn.setAutoCommit(false);

            // 1. Ana Ürünü Ekle veya Güncelle
            int productId = saveOrUpdateMainProductInternal(conn, product);

            // 2. Çoklu Ana ve Alt Seçenek Gruplarını + Değerlerini Kayıpsız Senkronize Et
            OptionValueLookup lookup = syncProductOptionsInternal(conn, productId, options);

            // 3. Varyantları Sipariş Geçmişi (order_items FK) Korumalı Senkronize Et
            syncProductVariantsInternal(conn, productId, variants, lookup);

            // 4. Çoklu Görselleri (option_value_id & variant_id eşleştirmesiyle) Senkronize Et
            replaceProductImagesInternal(conn, productId, images, lookup, variants);
            if (trimOrNull(product.getImagePath()) == null && images != null) {
                for (ProductImage img : images) {
                    String path = img != null ? trimOrNull(img.getImagePath()) : null;
                    if (path != null) {
                        try (PreparedStatement coverPs = conn.prepareStatement(
                                "UPDATE products SET image_path = ? WHERE id = ?")) {
                            coverPs.setString(1, path);
                            coverPs.setInt(2, productId);
                            coverPs.executeUpdate();
                        }
                        product.setImagePath(path);
                        break;
                    }
                }
            }

            // 5. Açıklama Bloklarını Senkronize Et
            replaceDescriptionBlocksInternal(conn, productId, descriptionBlocks);

            // 6. Teknik Özellikleri Senkronize Et
            replaceProductSpecsInternal(conn, productId, specs);

            conn.commit();
            return productId;

        } catch (RuntimeException e) {
            rollbackQuietly(conn);
            throw e;
        } catch (SQLException e) {
            rollbackQuietly(conn);
            if (isUniqueViolation(e)) {
                throw new IllegalArgumentException("Aynı isimde mükerrer seçenek veya seçenek değeri tanımlanamaz.");
            }
            throw new RuntimeException("Ürün ve zenginleştirilmiş detayları kaydedilirken bir veritabanı hatası oluştu.", e);
        } finally {
            restoreAutoCommit(conn, previousAutoCommit);
        }
    }

    private int saveOrUpdateMainProductInternal(Connection conn, Product product) throws SQLException {
        if (product.getId() <= 0) {
            Integer createdBy = product.getCreatedBy();
            if (createdBy == null && SessionManager.getInstance().isLoggedIn()) {
                createdBy = SessionManager.getInstance().getCurrentUser().getId();
                product.setCreatedBy(createdBy);
            }

            String sql = "INSERT INTO products "
                    + "(category_id, brand, name, description, image_path, is_active, pc_part_type, created_at, created_by) "
                    + "VALUES (?, ?, ?, ?, ?, ?, ?, COALESCE(?, datetime('now', 'localtime')), ?)";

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
                throw new SQLException("Ürün eklendi ancak ID alınamadı.");
            }
        } else {
            String sql = "UPDATE products "
                    + "SET category_id = ?, brand = ?, name = ?, description = ?, "
                    + "    image_path = ?, is_active = ?, pc_part_type = ? "
                    + "WHERE id = ?";

            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, product.getCategoryId());
                ps.setString(2, defaultIfBlank(product.getBrand(), "LUNEN"));
                ps.setString(3, product.getName().trim());
                ps.setString(4, trimOrNull(product.getDescription()));
                ps.setString(5, trimOrNull(product.getImagePath()));
                ps.setInt(6, product.isActive() ? 1 : 0);
                ps.setString(7, trimOrNull(product.getPcPartType()));
                ps.setInt(8, product.getId());

                int affected = ps.executeUpdate();
                if (affected == 0) {
                    throw new IllegalArgumentException("Güncellenecek ürün bulunamadı.");
                }
                return product.getId();
            }
        }
    }

    private static final class OptionValueLookup {
        final Set<Integer> validValueIds = new HashSet<>();
        final Map<String, Map<String, Integer>> byOptionAndValue = new LinkedHashMap<>();
        final Map<String, Integer> primaryOptionValues = new LinkedHashMap<>();
        final Map<String, Integer> anyOptionValues = new LinkedHashMap<>();

        void register(String optionName, boolean isPrimary, String valueName, int valueId) {
            validValueIds.add(valueId);
            String optKey = optionName.trim().toLowerCase(Locale.ROOT);
            String valKey = valueName.trim().toLowerCase(Locale.ROOT);
            byOptionAndValue.computeIfAbsent(optKey, k -> new LinkedHashMap<>()).put(valKey, valueId);
            if (isPrimary) {
                primaryOptionValues.putIfAbsent(valKey, valueId);
            }
            anyOptionValues.putIfAbsent(valKey, valueId);
        }

        Integer resolveForVariantOption(String optionName, String valueName) {
            if (optionName == null || valueName == null) {
                return null;
            }
            Map<String, Integer> valMap = byOptionAndValue.get(optionName.trim().toLowerCase(Locale.ROOT));
            if (valMap == null) {
                return null;
            }
            return valMap.get(valueName.trim().toLowerCase(Locale.ROOT));
        }

        Integer resolveForImage(ProductImage img) {
            if (img.getOptionValueId() != null && validValueIds.contains(img.getOptionValueId())) {
                return img.getOptionValueId();
            }
            if (img.getOptionValueName() != null && !img.getOptionValueName().trim().isEmpty()) {
                String valKey = img.getOptionValueName().trim().toLowerCase(Locale.ROOT);
                if (img.getOptionName() != null && !img.getOptionName().trim().isEmpty()) {
                    Integer exact = resolveForVariantOption(img.getOptionName(), img.getOptionValueName());
                    if (exact != null) {
                        return exact;
                    }
                }
                Integer primaryMatch = primaryOptionValues.get(valKey);
                if (primaryMatch != null) {
                    return primaryMatch;
                }
                return anyOptionValues.get(valKey);
            }
            return null;
        }
    }

    private OptionValueLookup loadOptionValueLookup(Connection conn, int productId) throws SQLException {
        OptionValueLookup lookup = new OptionValueLookup();
        String sql = "SELECT po.option_name, po.is_primary, pov.id AS value_id, pov.value_name "
                + "FROM product_options po "
                + "JOIN product_option_values pov ON pov.option_id = po.id "
                + "WHERE po.product_id = ? "
                + "ORDER BY po.is_primary DESC, po.id ASC, pov.id ASC";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, productId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    lookup.register(
                            rs.getString("option_name"),
                            rs.getInt("is_primary") == 1,
                            rs.getString("value_name"),
                            rs.getInt("value_id")
                    );
                }
            }
        }
        return lookup;
    }

    private OptionValueLookup syncProductOptionsInternal(Connection conn, int productId,
                                                         List<ProductOption> incomingOptions) throws SQLException {
        List<ProductOption> cleanOptions = new ArrayList<>();
        if (incomingOptions != null) {
            for (ProductOption opt : incomingOptions) {
                if (opt != null) {
                    if (opt.getOptionName() == null || opt.getOptionName().trim().isEmpty()) {
                        throw new IllegalArgumentException("Seçenek grubu adı boş bırakılamaz.");
                    }
                    cleanOptions.add(opt);
                }
            }
        }

        // Birden fazla ana (görsel) seçenek grubuna izin verilir; hiçbiri seçili değilse ilki varsayılan olur
        if (!cleanOptions.isEmpty() && cleanOptions.stream().noneMatch(ProductOption::isPrimary)) {
            cleanOptions.get(0).setPrimary(true);
        }

        Map<Integer, String> existingOptById = new LinkedHashMap<>();
        Map<String, Integer> existingOptIdByLowerName = new LinkedHashMap<>();
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT id, option_name FROM product_options WHERE product_id = ? ORDER BY id ASC")) {
            ps.setInt(1, productId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    int id = rs.getInt("id");
                    String name = rs.getString("option_name");
                    existingOptById.put(id, name);
                    existingOptIdByLowerName.put(name.trim().toLowerCase(Locale.ROOT), id);
                }
            }
        }

        Set<Integer> claimedOptionIds = new HashSet<>();
        int[] matchedOptionIds = new int[cleanOptions.size()];

        for (int i = 0; i < cleanOptions.size(); i++) {
            ProductOption opt = cleanOptions.get(i);
            int matchedId = 0;
            if (opt.getId() > 0 && existingOptById.containsKey(opt.getId()) && !claimedOptionIds.contains(opt.getId())) {
                matchedId = opt.getId();
            } else {
                Integer byName = existingOptIdByLowerName.get(opt.getOptionName().trim().toLowerCase(Locale.ROOT));
                if (byName != null && !claimedOptionIds.contains(byName)) {
                    matchedId = byName;
                }
            }
            if (matchedId > 0) {
                claimedOptionIds.add(matchedId);
                matchedOptionIds[i] = matchedId;
            }
        }

        try (PreparedStatement delOptPs = conn.prepareStatement("DELETE FROM product_options WHERE id = ?")) {
            for (Integer oldId : existingOptById.keySet()) {
                if (!claimedOptionIds.contains(oldId)) {
                    delOptPs.setInt(1, oldId);
                    delOptPs.executeUpdate();
                }
            }
        }

        try (PreparedStatement tmpPs = conn.prepareStatement("UPDATE product_options SET option_name = ? WHERE id = ?")) {
            for (Integer keptId : claimedOptionIds) {
                tmpPs.setString(1, "__tmp_opt_" + keptId);
                tmpPs.setInt(2, keptId);
                tmpPs.executeUpdate();
            }
        }

        OptionValueLookup lookup = new OptionValueLookup();

        for (int i = 0; i < cleanOptions.size(); i++) {
            ProductOption opt = cleanOptions.get(i);
            String optName = opt.getOptionName().trim();
            int optionId = matchedOptionIds[i];

            if (optionId > 0) {
                try (PreparedStatement updPs = conn.prepareStatement(
                        "UPDATE product_options SET option_name = ?, is_primary = ? WHERE id = ?")) {
                    updPs.setString(1, optName);
                    updPs.setInt(2, opt.isPrimary() ? 1 : 0);
                    updPs.setInt(3, optionId);
                    updPs.executeUpdate();
                }
            } else {
                try (PreparedStatement insPs = conn.prepareStatement(
                        "INSERT INTO product_options (product_id, option_name, is_primary) VALUES (?, ?, ?)",
                        Statement.RETURN_GENERATED_KEYS)) {
                    insPs.setInt(1, productId);
                    insPs.setString(2, optName);
                    insPs.setInt(3, opt.isPrimary() ? 1 : 0);
                    insPs.executeUpdate();
                    try (ResultSet keys = insPs.getGeneratedKeys()) {
                        if (!keys.next()) {
                            throw new SQLException("Seçenek grubu eklendi ancak ID alınamadı.");
                        }
                        optionId = keys.getInt(1);
                    }
                }
            }

            opt.setId(optionId);
            opt.setProductId(productId);

            syncOptionValuesInternal(conn, opt, lookup);
        }

        return lookup;
    }

    private void syncOptionValuesInternal(Connection conn, ProductOption opt, OptionValueLookup lookup) throws SQLException {
        int optionId = opt.getId();
        List<ProductOptionValue> cleanValues = new ArrayList<>();
        if (opt.getValues() != null) {
            for (ProductOptionValue val : opt.getValues()) {
                if (val != null) {
                    if (val.getValueName() == null || val.getValueName().trim().isEmpty()) {
                        throw new IllegalArgumentException("'" + opt.getOptionName() + "' seçeneği için boş değer girilemez.");
                    }
                    cleanValues.add(val);
                }
            }
        }

        Map<Integer, String> existingValById = new LinkedHashMap<>();
        Map<String, Integer> existingValIdByLowerName = new LinkedHashMap<>();
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT id, value_name FROM product_option_values WHERE option_id = ? ORDER BY id ASC")) {
            ps.setInt(1, optionId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    int id = rs.getInt("id");
                    String valName = rs.getString("value_name");
                    existingValById.put(id, valName);
                    existingValIdByLowerName.put(valName.trim().toLowerCase(Locale.ROOT), id);
                }
            }
        }

        Set<Integer> claimedValueIds = new HashSet<>();
        int[] matchedValIds = new int[cleanValues.size()];

        for (int i = 0; i < cleanValues.size(); i++) {
            ProductOptionValue val = cleanValues.get(i);
            int matchedId = 0;
            if (val.getId() > 0 && existingValById.containsKey(val.getId()) && !claimedValueIds.contains(val.getId())) {
                matchedId = val.getId();
            } else {
                Integer byName = existingValIdByLowerName.get(val.getValueName().trim().toLowerCase(Locale.ROOT));
                if (byName != null && !claimedValueIds.contains(byName)) {
                    matchedId = byName;
                }
            }
            if (matchedId > 0) {
                claimedValueIds.add(matchedId);
                matchedValIds[i] = matchedId;
            }
        }

        try (PreparedStatement delValPs = conn.prepareStatement("DELETE FROM product_option_values WHERE id = ?")) {
            for (Integer oldId : existingValById.keySet()) {
                if (!claimedValueIds.contains(oldId)) {
                    delValPs.setInt(1, oldId);
                    delValPs.executeUpdate();
                }
            }
        }

        try (PreparedStatement tmpValPs = conn.prepareStatement("UPDATE product_option_values SET value_name = ? WHERE id = ?")) {
            for (Integer keptId : claimedValueIds) {
                tmpValPs.setString(1, "__tmp_val_" + keptId);
                tmpValPs.setInt(2, keptId);
                tmpValPs.executeUpdate();
            }
        }

        for (int i = 0; i < cleanValues.size(); i++) {
            ProductOptionValue val = cleanValues.get(i);
            String valName = val.getValueName().trim();
            int valueId = matchedValIds[i];

            if (valueId > 0) {
                try (PreparedStatement updPs = conn.prepareStatement(
                        "UPDATE product_option_values SET value_name = ? WHERE id = ?")) {
                    updPs.setString(1, valName);
                    updPs.setInt(2, valueId);
                    updPs.executeUpdate();
                }
            } else {
                try (PreparedStatement insPs = conn.prepareStatement(
                        "INSERT INTO product_option_values (option_id, value_name) VALUES (?, ?)",
                        Statement.RETURN_GENERATED_KEYS)) {
                    insPs.setInt(1, optionId);
                    insPs.setString(2, valName);
                    insPs.executeUpdate();
                    try (ResultSet keys = insPs.getGeneratedKeys()) {
                        if (!keys.next()) {
                            throw new SQLException("Seçenek değeri eklendi ancak ID alınamadı.");
                        }
                        valueId = keys.getInt(1);
                    }
                }
            }

            val.setId(valueId);
            val.setOptionId(optionId);
            lookup.register(opt.getOptionName().trim(), opt.isPrimary(), valName, valueId);
        }
    }

    private void syncProductVariantsInternal(Connection conn, int productId,
                                             List<ProductVariant> incomingVariants,
                                             OptionValueLookup lookup) throws SQLException {
        Map<Integer, String> existingVariants = new LinkedHashMap<>();
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT id, display_name FROM product_variants WHERE product_id = ? ORDER BY id ASC")) {
            ps.setInt(1, productId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    existingVariants.put(rs.getInt("id"), rs.getString("display_name"));
                }
            }
        }

        Set<Integer> claimedVariantIds = new HashSet<>();
        int[] matchedVariantIds = new int[incomingVariants.size()];

        for (int i = 0; i < incomingVariants.size(); i++) {
            ProductVariant v = incomingVariants.get(i);
            if (v.getId() > 0 && existingVariants.containsKey(v.getId()) && !claimedVariantIds.contains(v.getId())) {
                matchedVariantIds[i] = v.getId();
                claimedVariantIds.add(v.getId());
            }
        }

        for (int i = 0; i < incomingVariants.size(); i++) {
            if (matchedVariantIds[i] > 0) {
                continue;
            }
            ProductVariant v = incomingVariants.get(i);
            String targetName = defaultIfBlank(v.getDisplayName(), "Standart").toLowerCase(Locale.ROOT);
            for (Map.Entry<Integer, String> entry : existingVariants.entrySet()) {
                int existingId = entry.getKey();
                if (claimedVariantIds.contains(existingId)) {
                    continue;
                }
                String existingName = defaultIfBlank(entry.getValue(), "Standart").toLowerCase(Locale.ROOT);
                if (targetName.equals(existingName)) {
                    matchedVariantIds[i] = existingId;
                    claimedVariantIds.add(existingId);
                    break;
                }
            }
        }

        String updateVarSql = "UPDATE product_variants "
                + "SET display_name = ?, price = ?, stock = ?, image_path = ?, is_active = ? "
                + "WHERE id = ? AND product_id = ?";
        String insertVarSql = "INSERT INTO product_variants "
                + "(product_id, display_name, price, stock, image_path, is_active) "
                + "VALUES (?, ?, ?, ?, ?, ?)";
        String clearLinksSql = "DELETE FROM variant_option_values WHERE variant_id = ?";
        String insertLinkSql = "INSERT OR IGNORE INTO variant_option_values (variant_id, option_value_id) VALUES (?, ?)";

        try (PreparedStatement updPs = conn.prepareStatement(updateVarSql);
             PreparedStatement insPs = conn.prepareStatement(insertVarSql, Statement.RETURN_GENERATED_KEYS);
             PreparedStatement clrLinkPs = conn.prepareStatement(clearLinksSql);
             PreparedStatement insLinkPs = conn.prepareStatement(insertLinkSql)) {

            for (int i = 0; i < incomingVariants.size(); i++) {
                ProductVariant v = incomingVariants.get(i);
                v.setProductId(productId);
                String dispName = defaultIfBlank(v.getDisplayName(), "Standart");
                int variantId = matchedVariantIds[i];

                if (variantId > 0) {
                    updPs.setString(1, dispName);
                    updPs.setDouble(2, v.getPrice());
                    updPs.setInt(3, v.getStock());
                    updPs.setString(4, trimOrNull(v.getImagePath()));
                    updPs.setInt(5, v.isActive() ? 1 : 0);
                    updPs.setInt(6, variantId);
                    updPs.setInt(7, productId);
                    updPs.executeUpdate();
                } else {
                    insPs.setInt(1, productId);
                    insPs.setString(2, dispName);
                    insPs.setDouble(3, v.getPrice());
                    insPs.setInt(4, v.getStock());
                    insPs.setString(5, trimOrNull(v.getImagePath()));
                    insPs.setInt(6, v.isActive() ? 1 : 0);
                    insPs.executeUpdate();
                    try (ResultSet keys = insPs.getGeneratedKeys()) {
                        if (!keys.next()) {
                            throw new SQLException("Varyant eklendi ancak ID alınamadı.");
                        }
                        variantId = keys.getInt(1);
                    }
                }
                v.setId(variantId);

                clrLinkPs.setInt(1, variantId);
                clrLinkPs.executeUpdate();

                if (v.getOptions() != null && !v.getOptions().isEmpty()) {
                    for (Map.Entry<String, String> optEntry : v.getOptions().entrySet()) {
                        Integer optValId = lookup.resolveForVariantOption(optEntry.getKey(), optEntry.getValue());
                        if (optValId != null && optValId > 0) {
                            insLinkPs.setInt(1, variantId);
                            insLinkPs.setInt(2, optValId);
                            insLinkPs.executeUpdate();
                        }
                    }
                }
            }
        }

        // Kaldırılan mevcut varyantlar: Siparişi varsa pasife al, siparişi yoksa tamamen sil
        try (PreparedStatement checkOrderPs = conn.prepareStatement(
                "SELECT COUNT(*) FROM order_items WHERE variant_id = ?");
             PreparedStatement clearCartPs = conn.prepareStatement(
                     "DELETE FROM cart_items WHERE variant_id = ?");
             PreparedStatement clearLinksPs = conn.prepareStatement(
                     "DELETE FROM variant_option_values WHERE variant_id = ?");
             PreparedStatement deactivateVarPs = conn.prepareStatement(
                     "UPDATE product_variants SET is_active = 0 WHERE id = ?");
             PreparedStatement deleteVarPs = conn.prepareStatement(
                     "DELETE FROM product_variants WHERE id = ?")) {

            for (Integer oldVarId : existingVariants.keySet()) {
                if (claimedVariantIds.contains(oldVarId)) {
                    continue;
                }

                boolean usedInOrders = false;
                checkOrderPs.setInt(1, oldVarId);
                try (ResultSet rs = checkOrderPs.executeQuery()) {
                    if (rs.next() && rs.getInt(1) > 0) {
                        usedInOrders = true;
                    }
                }

                clearCartPs.setInt(1, oldVarId);
                clearCartPs.executeUpdate();

                clearLinksPs.setInt(1, oldVarId);
                clearLinksPs.executeUpdate();

                if (usedInOrders) {
                    deactivateVarPs.setInt(1, oldVarId);
                    deactivateVarPs.executeUpdate();
                } else {
                    deleteVarPs.setInt(1, oldVarId);
                    deleteVarPs.executeUpdate();
                }
            }
        }
    }

    private void replaceProductImagesInternal(Connection conn, int productId,
                                              List<ProductImage> images,
                                              OptionValueLookup lookup,
                                              List<ProductVariant> savedVariants) throws SQLException {
        try (PreparedStatement delPs = conn.prepareStatement("DELETE FROM product_images WHERE product_id = ?")) {
            delPs.setInt(1, productId);
            delPs.executeUpdate();
        }

        if (images == null || images.isEmpty()) {
            return;
        }

        Set<Integer> validVariantIds = new HashSet<>();
        if (savedVariants != null) {
            for (ProductVariant v : savedVariants) {
                if (v != null && v.getId() > 0) {
                    validVariantIds.add(v.getId());
                }
            }
        }

        String insertSql = "INSERT INTO product_images "
                + "(product_id, option_value_id, variant_id, image_path, display_order) "
                + "VALUES (?, ?, ?, ?, ?)";

        try (PreparedStatement insPs = conn.prepareStatement(insertSql, Statement.RETURN_GENERATED_KEYS)) {
            int orderCounter = 0;
            for (ProductImage img : images) {
                if (img == null) {
                    continue;
                }
                String path = trimOrNull(img.getImagePath());
                if (path == null) {
                    continue;
                }

                Integer optValId = lookup != null ? lookup.resolveForImage(img) : img.getOptionValueId();
                Integer variantId = resolveVariantIdForImage(img, savedVariants, validVariantIds);
                int displayOrder = (img.getDisplayOrder() == 0 && orderCounter > 0)
                        ? orderCounter
                        : img.getDisplayOrder();

                insPs.setInt(1, productId);
                if (optValId == null || optValId <= 0) {
                    insPs.setNull(2, Types.INTEGER);
                } else {
                    insPs.setInt(2, optValId);
                }
                if (variantId == null || variantId <= 0) {
                    insPs.setNull(3, Types.INTEGER);
                } else {
                    insPs.setInt(3, variantId);
                }
                insPs.setString(4, path);
                insPs.setInt(5, displayOrder);
                insPs.executeUpdate();

                try (ResultSet keys = insPs.getGeneratedKeys()) {
                    if (keys.next()) {
                        img.setId(keys.getInt(1));
                    }
                }
                img.setProductId(productId);
                img.setOptionValueId(optValId);
                img.setVariantId(variantId);
                img.setDisplayOrder(displayOrder);
                orderCounter++;
            }
        }
    }

    private Integer resolveVariantIdForImage(ProductImage img,
                                             List<ProductVariant> savedVariants,
                                             Set<Integer> validVariantIds) {
        if (img.getVariantId() != null && validVariantIds.contains(img.getVariantId())) {
            return img.getVariantId();
        }
        if (savedVariants == null || savedVariants.isEmpty()) {
            return null;
        }
        Map<String, String> targetVisuals = img.getVisualOptionValues();
        if (targetVisuals != null && !targetVisuals.isEmpty()) {
            for (ProductVariant v : savedVariants) {
                if (v == null || v.getId() <= 0 || v.getOptions() == null) continue;
                boolean matchesAll = true;
                for (Map.Entry<String, String> req : targetVisuals.entrySet()) {
                    String actual = findCaseInsensitiveOption(v.getOptions(), req.getKey());
                    if (actual == null || !actual.equalsIgnoreCase(req.getValue())) {
                        matchesAll = false;
                        break;
                    }
                }
                if (matchesAll) {
                    return v.getId();
                }
            }
        }
        String disp = trimOrNull(img.getVariantDisplayName());
        if (disp != null) {
            for (ProductVariant v : savedVariants) {
                if (v != null && v.getId() > 0 && disp.equalsIgnoreCase(trimOrNull(v.getDisplayName()))) {
                    return v.getId();
                }
            }
        }
        return null;
    }

    private String findCaseInsensitiveOption(Map<String, String> map, String key) {
        if (map == null || key == null) return null;
        for (Map.Entry<String, String> e : map.entrySet()) {
            if (e.getKey() != null && e.getKey().trim().equalsIgnoreCase(key.trim())) {
                return e.getValue();
            }
        }
        return null;
    }

    private void replaceDescriptionBlocksInternal(Connection conn, int productId,
                                                  List<ProductDescriptionBlock> blocks) throws SQLException {
        try (PreparedStatement delPs = conn.prepareStatement(
                "DELETE FROM product_description_blocks WHERE product_id = ?")) {
            delPs.setInt(1, productId);
            delPs.executeUpdate();
        }

        if (blocks == null || blocks.isEmpty()) {
            return;
        }

        String insertSql = "INSERT INTO product_description_blocks "
                + "(product_id, layout_type, title, body_text, image_path, display_order) "
                + "VALUES (?, ?, ?, ?, ?, ?)";

        try (PreparedStatement insPs = conn.prepareStatement(insertSql, Statement.RETURN_GENERATED_KEYS)) {
            int orderCounter = 0;
            for (ProductDescriptionBlock block : blocks) {
                if (block == null) {
                    continue;
                }
                String layout = defaultIfBlank(block.getLayoutType(), ProductDescriptionBlock.LAYOUT_GRID_CARD)
                        .toUpperCase(Locale.ROOT);
                if (!ProductDescriptionBlock.LAYOUT_FULL_BANNER.equals(layout)
                        && !ProductDescriptionBlock.LAYOUT_GRID_CARD.equals(layout)
                        && !ProductDescriptionBlock.LAYOUT_TEXT_ONLY.equals(layout)) {
                    throw new IllegalArgumentException("Geçersiz açıklama bloğu düzeni: " + layout);
                }

                String title = trimOrNull(block.getTitle());
                String body = trimOrNull(block.getBodyText());
                String imgPath = trimOrNull(block.getImagePath());
                if (title == null && body == null && imgPath == null) {
                    continue;
                }

                int displayOrder = (block.getDisplayOrder() == 0 && orderCounter > 0)
                        ? orderCounter
                        : block.getDisplayOrder();

                insPs.setInt(1, productId);
                insPs.setString(2, layout);
                if (title == null) insPs.setNull(3, Types.VARCHAR); else insPs.setString(3, title);
                if (body == null) insPs.setNull(4, Types.VARCHAR); else insPs.setString(4, body);
                if (imgPath == null) insPs.setNull(5, Types.VARCHAR); else insPs.setString(5, imgPath);
                insPs.setInt(6, displayOrder);
                insPs.executeUpdate();

                try (ResultSet keys = insPs.getGeneratedKeys()) {
                    if (keys.next()) {
                        block.setId(keys.getInt(1));
                    }
                }
                block.setProductId(productId);
                block.setLayoutType(layout);
                block.setDisplayOrder(displayOrder);
                orderCounter++;
            }
        }
    }

    private void replaceProductSpecsInternal(Connection conn, int productId,
                                             List<ProductSpec> specs) throws SQLException {
        try (PreparedStatement delPs = conn.prepareStatement("DELETE FROM product_specs WHERE product_id = ?")) {
            delPs.setInt(1, productId);
            delPs.executeUpdate();
        }

        if (specs == null || specs.isEmpty()) {
            return;
        }

        String insertSql = "INSERT INTO product_specs "
                + "(product_id, spec_key, spec_value, display_order) "
                + "VALUES (?, ?, ?, ?)";

        try (PreparedStatement insPs = conn.prepareStatement(insertSql, Statement.RETURN_GENERATED_KEYS)) {
            int orderCounter = 0;
            for (ProductSpec spec : specs) {
                if (spec == null) {
                    continue;
                }
                String key = trimOrNull(spec.getSpecKey());
                String val = trimOrNull(spec.getSpecValue());
                if (key == null && val == null) {
                    continue;
                }
                if (key == null || val == null) {
                    throw new IllegalArgumentException("Teknik özellik adı ve değeri boş bırakılamaz.");
                }

                int displayOrder = (spec.getDisplayOrder() == 0 && orderCounter > 0)
                        ? orderCounter
                        : spec.getDisplayOrder();

                insPs.setInt(1, productId);
                insPs.setString(2, key);
                insPs.setString(3, val);
                insPs.setInt(4, displayOrder);
                insPs.executeUpdate();

                try (ResultSet keys = insPs.getGeneratedKeys()) {
                    if (keys.next()) {
                        spec.setId(keys.getInt(1));
                    }
                }
                spec.setProductId(productId);
                spec.setDisplayOrder(displayOrder);
                orderCounter++;
            }
        }
    }

    // =========================================================================
    // 5. YARDIMCI METOTLAR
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
                + "ORDER BY po.is_primary DESC, po.id ASC, pov.id ASC";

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