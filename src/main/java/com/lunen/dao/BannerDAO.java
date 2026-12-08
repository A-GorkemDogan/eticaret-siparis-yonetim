package com.lunen.dao;

import com.lunen.db.DatabaseConnection;
import com.lunen.model.Banner;
import com.lunen.security.Permission;
import com.lunen.security.SessionManager;
import com.lunen.security.ValidationUtil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * banners tablosu veri erişim katmanı (Taraf A).
 * Aktif banner okuma tüm vitrin ziyaretçilerine (GUEST dahil) açıktır;
 * tüm listeleme/ekleme/güncelleme/silme işlemleri MANAGE_BANNERS yetkisi ve created_by denetim izi ile korunur.
 */
public class BannerDAO {

    private static final Set<String> ALLOWED_TARGET_TYPES = Set.of(
            Banner.TARGET_NONE,
            Banner.TARGET_PC_BUILDER,
            Banner.TARGET_CATEGORY,
            Banner.TARGET_PRODUCT
    );

    private Connection getConnection() {
        return DatabaseConnection.getInstance().getConnection();
    }

    /** Ana sayfa hero slider'ı için yalnızca aktif banner'ları sıra düzeniyle getirir. */
    public List<Banner> getActiveBanners() {
        List<Banner> list = new ArrayList<>();
        String sql = "SELECT b.id, b.title, b.subtitle, b.image_path, b.target_type, b.target_id, "
                   + "b.display_order, b.is_active, b.created_by, b.created_at, u.full_name AS created_by_name "
                   + "FROM banners b "
                   + "LEFT JOIN users u ON u.id = b.created_by "
                   + "WHERE b.is_active = 1 "
                   + "ORDER BY b.display_order ASC, b.id ASC";
        try (PreparedStatement ps = getConnection().prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(mapRow(rs));
            }
        } catch (SQLException e) {
            throw new RuntimeException("Aktif bannerlar yüklenemedi.", e);
        }
        return list;
    }

    /** Yönetim paneli için aktif ve pasif tüm banner'ları getirir (MANAGE_BANNERS gerektirir). */
    public List<Banner> getAllBanners() {
        SessionManager.getInstance().requirePermission(Permission.MANAGE_BANNERS);
        List<Banner> list = new ArrayList<>();
        String sql = "SELECT b.id, b.title, b.subtitle, b.image_path, b.target_type, b.target_id, "
                   + "b.display_order, b.is_active, b.created_by, b.created_at, u.full_name AS created_by_name "
                   + "FROM banners b "
                   + "LEFT JOIN users u ON u.id = b.created_by "
                   + "ORDER BY b.display_order ASC, b.id ASC";
        try (PreparedStatement ps = getConnection().prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(mapRow(rs));
            }
        } catch (SQLException e) {
            throw new RuntimeException("Banner listesi yüklenemedi.", e);
        }
        return list;
    }

    /** Yeni duyuru/kampanya banner'ı oluşturur; created_by alanını aktif oturumdan yazar. */
    public Banner createBanner(Banner banner) {
        SessionManager sm = SessionManager.getInstance();
        sm.requirePermission(Permission.MANAGE_BANNERS);
        validateBanner(banner);

        int creatorId = sm.getCurrentUser().getId();
        String targetType = normalizeTargetType(banner.getTargetType());
        Integer targetId = requiresTargetId(targetType) ? banner.getTargetId() : null;

        String sql = "INSERT INTO banners (title, subtitle, image_path, target_type, target_id, "
                   + "display_order, is_active, created_by) "
                   + "VALUES (?, ?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = getConnection().prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, banner.getTitle().trim());
            ps.setString(2, trimOrNull(banner.getSubtitle()));
            ps.setString(3, trimOrNull(banner.getImagePath()));
            ps.setString(4, targetType);
            if (targetId != null) {
                ps.setInt(5, targetId);
            } else {
                ps.setNull(5, Types.INTEGER);
            }
            ps.setInt(6, banner.getDisplayOrder());
            ps.setInt(7, banner.isActive() ? 1 : 0);
            ps.setInt(8, creatorId);
            ps.executeUpdate();

            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    banner.setId(keys.getInt(1));
                }
            }
            banner.setTargetType(targetType);
            banner.setTargetId(targetId);
            banner.setCreatedBy(creatorId);
            banner.setCreatedByName(sm.getCurrentUser().getFullName());
            return banner;
        } catch (SQLException e) {
            throw new RuntimeException("Banner oluşturulamadı.", e);
        }
    }

    /** Mevcut banner kaydını günceller (created_by denetim izi korunur). */
    public void updateBanner(Banner banner) {
        SessionManager.getInstance().requirePermission(Permission.MANAGE_BANNERS);
        if (banner == null || banner.getId() <= 0) {
            throw new IllegalArgumentException("Güncellenecek banner seçilmedi.");
        }
        validateBanner(banner);

        String targetType = normalizeTargetType(banner.getTargetType());
        Integer targetId = requiresTargetId(targetType) ? banner.getTargetId() : null;

        String sql = "UPDATE banners SET title = ?, subtitle = ?, image_path = ?, target_type = ?, "
                   + "target_id = ?, display_order = ?, is_active = ? WHERE id = ?";
        try (PreparedStatement ps = getConnection().prepareStatement(sql)) {
            ps.setString(1, banner.getTitle().trim());
            ps.setString(2, trimOrNull(banner.getSubtitle()));
            ps.setString(3, trimOrNull(banner.getImagePath()));
            ps.setString(4, targetType);
            if (targetId != null) {
                ps.setInt(5, targetId);
            } else {
                ps.setNull(5, Types.INTEGER);
            }
            ps.setInt(6, banner.getDisplayOrder());
            ps.setInt(7, banner.isActive() ? 1 : 0);
            ps.setInt(8, banner.getId());
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Banner güncellenemedi.", e);
        }
    }

    /** Banner'ı hızlıca aktif veya pasif duruma geçirir. */
    public void setBannerActive(int bannerId, boolean active) {
        SessionManager.getInstance().requirePermission(Permission.MANAGE_BANNERS);
        String sql = "UPDATE banners SET is_active = ? WHERE id = ?";
        try (PreparedStatement ps = getConnection().prepareStatement(sql)) {
            ps.setInt(1, active ? 1 : 0);
            ps.setInt(2, bannerId);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Banner yayın durumu güncellenemedi.", e);
        }
    }

    /** Banner kaydını kalıcı olarak siler. */
    public void deleteBanner(int bannerId) {
        SessionManager.getInstance().requirePermission(Permission.MANAGE_BANNERS);
        String sql = "DELETE FROM banners WHERE id = ?";
        try (PreparedStatement ps = getConnection().prepareStatement(sql)) {
            ps.setInt(1, bannerId);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Banner silinemedi.", e);
        }
    }

    private void validateBanner(Banner banner) {
        if (banner == null) {
            throw new IllegalArgumentException("Banner bilgisi boş olamaz.");
        }
        if (!ValidationUtil.isNotBlank(banner.getTitle())) {
            throw new IllegalArgumentException("Banner başlığı boş bırakılamaz.");
        }
        String targetType = normalizeTargetType(banner.getTargetType());
        if (!ALLOWED_TARGET_TYPES.contains(targetType)) {
            throw new IllegalArgumentException("Geçersiz yönlendirme türü: " + targetType);
        }
        if (requiresTargetId(targetType) && (banner.getTargetId() == null || banner.getTargetId() <= 0)) {
            throw new IllegalArgumentException("Ürün veya kategori yönlendirmesi için geçerli bir Hedef ID giriniz.");
        }
        if (banner.getDisplayOrder() < 0) {
            throw new IllegalArgumentException("Gösterim sırası 0 veya daha büyük olmalıdır.");
        }
    }

    private static String normalizeTargetType(String raw) {
        return (raw == null || raw.isBlank()) ? Banner.TARGET_NONE : raw.trim().toUpperCase();
    }

    private static boolean requiresTargetId(String targetType) {
        return Banner.TARGET_PRODUCT.equals(targetType) || Banner.TARGET_CATEGORY.equals(targetType);
    }

    private static String trimOrNull(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private Banner mapRow(ResultSet rs) throws SQLException {
        Banner b = new Banner();
        b.setId(rs.getInt("id"));
        b.setTitle(rs.getString("title"));
        b.setSubtitle(rs.getString("subtitle"));
        b.setImagePath(rs.getString("image_path"));
        b.setTargetType(rs.getString("target_type"));

        int rawTargetId = rs.getInt("target_id");
        b.setTargetId(rs.wasNull() ? null : rawTargetId);

        b.setDisplayOrder(rs.getInt("display_order"));
        b.setActive(rs.getInt("is_active") == 1);

        int rawCreatedBy = rs.getInt("created_by");
        b.setCreatedBy(rs.wasNull() ? null : rawCreatedBy);
        b.setCreatedByName(rs.getString("created_by_name"));
        b.setCreatedAt(rs.getString("created_at"));
        return b;
    }
}
