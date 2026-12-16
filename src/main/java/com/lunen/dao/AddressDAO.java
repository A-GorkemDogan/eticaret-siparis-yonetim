package com.lunen.dao;

import com.lunen.db.DatabaseConnection;
import com.lunen.model.UserAddress;
import com.lunen.security.SessionManager;
import com.lunen.security.ValidationUtil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

/**
 * user_addresses tablosu veri erişim katmanı (Taraf A).
 */
public class AddressDAO {

    private Connection getConnection() {
        return DatabaseConnection.getInstance().getConnection();
    }

    public List<UserAddress> getAddressesByUserId(int userId) {
        ensureSelfAccess(userId);
        List<UserAddress> list = new ArrayList<>();
        String sql = "SELECT id, user_id, title, first_name, last_name, email, phone, "
                   + "city, district, neighborhood, full_address, is_default "
                   + "FROM user_addresses WHERE user_id = ? AND is_active = 1 "
                   + "ORDER BY is_default DESC, id DESC";
        try (PreparedStatement ps = getConnection().prepareStatement(sql)) {
            ps.setInt(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapRow(rs));
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("Kayıtlı adresler okunurken hata oluştu.", e);
        }
        return list;
    }

    public UserAddress getDefaultAddress(int userId) {
        List<UserAddress> all = getAddressesByUserId(userId);
        return all.isEmpty() ? null : all.get(0);
    }

    public int addAddress(UserAddress address) {
        validateAddress(address);
        ensureSelfAccess(address.getUserId());

        // Kullanıcının hiç kayıtlı adresi yoksa ilk adresi otomatik varsayılan yap
        boolean shouldBeDefault = address.isDefaultAddress() || getAddressesByUserId(address.getUserId()).isEmpty();
        address.setDefaultAddress(shouldBeDefault);

        Connection conn = getConnection();
        try {
            conn.setAutoCommit(false);
            if (shouldBeDefault) {
                clearDefaultFlags(conn, address.getUserId());
            }

            String sql = "INSERT INTO user_addresses "
                       + "(user_id, title, first_name, last_name, email, phone, city, district, neighborhood, full_address, is_default, is_active) "
                       + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 1)";
            int generatedId = 0;
            try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                bindFields(ps, address);
                ps.executeUpdate();
                try (ResultSet keys = ps.getGeneratedKeys()) {
                    if (keys.next()) {
                        generatedId = keys.getInt(1);
                    }
                }
            }

            conn.commit();
            address.setId(generatedId);
            return generatedId;
        } catch (SQLException e) {
            rollbackQuietly(conn);
            throw new RuntimeException("Adres kaydedilirken veritabanı hatası oluştu.", e);
        } finally {
            restoreAutoCommit(conn);
        }
    }

    public void updateAddress(UserAddress address) {
        if (address == null || address.getId() <= 0) {
            throw new IllegalArgumentException("Güncellenecek adres geçersiz.");
        }
        validateAddress(address);
        ensureSelfAccess(address.getUserId());

        Connection conn = getConnection();
        try {
            conn.setAutoCommit(false);
            if (address.isDefaultAddress()) {
                clearDefaultFlags(conn, address.getUserId());
            }

            String sql = "UPDATE user_addresses SET title = ?, first_name = ?, last_name = ?, email = ?, phone = ?, "
                       + "city = ?, district = ?, neighborhood = ?, full_address = ?, is_default = ? "
                       + "WHERE id = ? AND user_id = ? AND is_active = 1";
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, address.getTitle().trim());
                ps.setString(2, address.getFirstName().trim());
                ps.setString(3, address.getLastName().trim());
                ps.setString(4, address.getEmail().trim());
                ps.setString(5, address.getPhone().trim());
                ps.setString(6, address.getCity().trim());
                ps.setString(7, address.getDistrict().trim());
                ps.setString(8, address.getNeighborhood().trim());
                ps.setString(9, address.getFullAddress().trim());
                ps.setInt(10, address.isDefaultAddress() ? 1 : 0);
                ps.setInt(11, address.getId());
                ps.setInt(12, address.getUserId());
                ps.executeUpdate();
            }

            conn.commit();
        } catch (SQLException e) {
            rollbackQuietly(conn);
            throw new RuntimeException("Adres güncellenirken hata oluştu.", e);
        } finally {
            restoreAutoCommit(conn);
        }
    }

    public void setDefaultAddress(int userId, int addressId) {
        ensureSelfAccess(userId);
        Connection conn = getConnection();
        try {
            conn.setAutoCommit(false);
            clearDefaultFlags(conn, userId);
            String sql = "UPDATE user_addresses SET is_default = 1 WHERE id = ? AND user_id = ? AND is_active = 1";
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, addressId);
                ps.setInt(2, userId);
                ps.executeUpdate();
            }
            conn.commit();
        } catch (SQLException e) {
            rollbackQuietly(conn);
            throw new RuntimeException("Varsayılan adres değiştirilemedi.", e);
        } finally {
            restoreAutoCommit(conn);
        }
    }

    public void deleteAddress(int userId, int addressId) {
        ensureSelfAccess(userId);
        String sql = "UPDATE user_addresses SET is_active = 0, is_default = 0 WHERE id = ? AND user_id = ?";
        try (PreparedStatement ps = getConnection().prepareStatement(sql)) {
            ps.setInt(1, addressId);
            ps.setInt(2, userId);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Adres silinirken hata oluştu.", e);
        }

        // Silinen adres varsayılan idiyse kalan aktif adreslerden ilkini varsayılan yap
        List<UserAddress> remaining = getAddressesByUserId(userId);
        if (!remaining.isEmpty() && remaining.stream().noneMatch(UserAddress::isDefaultAddress)) {
            setDefaultAddress(userId, remaining.get(0).getId());
        }
    }

    private void clearDefaultFlags(Connection conn, int userId) throws SQLException {
        String sql = "UPDATE user_addresses SET is_default = 0 WHERE user_id = ? AND is_active = 1";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, userId);
            ps.executeUpdate();
        }
    }

    private void bindFields(PreparedStatement ps, UserAddress a) throws SQLException {
        ps.setInt(1, a.getUserId());
        ps.setString(2, a.getTitle().trim());
        ps.setString(3, a.getFirstName().trim());
        ps.setString(4, a.getLastName().trim());
        ps.setString(5, a.getEmail().trim());
        ps.setString(6, a.getPhone().trim());
        ps.setString(7, a.getCity().trim());
        ps.setString(8, a.getDistrict().trim());
        ps.setString(9, a.getNeighborhood().trim());
        ps.setString(10, a.getFullAddress().trim());
        ps.setInt(11, a.isDefaultAddress() ? 1 : 0);
    }

    private void validateAddress(UserAddress a) {
        if (a == null) throw new IllegalArgumentException("Adres bilgisi boş olamaz.");
        if (!ValidationUtil.isNotBlank(a.getTitle())) throw new IllegalArgumentException("Adres başlığı boş bırakılamaz (ör. Ev, Yurt).");
        if (!ValidationUtil.isNotBlank(a.getFirstName())) throw new IllegalArgumentException("Ad alanı boş bırakılamaz.");
        if (!ValidationUtil.isNotBlank(a.getLastName())) throw new IllegalArgumentException("Soyad alanı boş bırakılamaz.");
        if (!ValidationUtil.isValidEmail(a.getEmail())) throw new IllegalArgumentException("Geçerli bir e-posta adresi giriniz.");
        if (!ValidationUtil.isValidPhone(a.getPhone())) throw new IllegalArgumentException("Geçerli bir telefon numarası giriniz.");
        if (!ValidationUtil.isNotBlank(a.getCity())) throw new IllegalArgumentException("İl alanı boş bırakılamaz.");
        if (!ValidationUtil.isNotBlank(a.getDistrict())) throw new IllegalArgumentException("İlçe alanı boş bırakılamaz.");
        if (!ValidationUtil.isNotBlank(a.getNeighborhood())) throw new IllegalArgumentException("Mahalle alanı boş bırakılamaz.");
        if (!ValidationUtil.isNotBlank(a.getFullAddress())) throw new IllegalArgumentException("Açık adres alanı boş bırakılamaz.");
    }

    private void ensureSelfAccess(int userId) {
        SessionManager.getInstance().requireLoggedIn();
        if (SessionManager.getInstance().getCurrentUser().getId() != userId) {
            throw new SecurityException("Yalnızca kendi adres bilgilerinize erişebilirsiniz.");
        }
    }

    private UserAddress mapRow(ResultSet rs) throws SQLException {
        UserAddress a = new UserAddress();
        a.setId(rs.getInt("id"));
        a.setUserId(rs.getInt("user_id"));
        a.setTitle(rs.getString("title"));
        a.setFirstName(rs.getString("first_name"));
        a.setLastName(rs.getString("last_name"));
        a.setEmail(rs.getString("email"));
        a.setPhone(rs.getString("phone"));
        a.setCity(rs.getString("city"));
        a.setDistrict(rs.getString("district"));
        a.setNeighborhood(rs.getString("neighborhood"));
        a.setFullAddress(rs.getString("full_address"));
        a.setDefaultAddress(rs.getInt("is_default") == 1);
        return a;
    }

    private void rollbackQuietly(Connection conn) {
        try { conn.rollback(); } catch (SQLException ignored) {}
    }

    private void restoreAutoCommit(Connection conn) {
        try { conn.setAutoCommit(true); } catch (SQLException ignored) {}
    }
}