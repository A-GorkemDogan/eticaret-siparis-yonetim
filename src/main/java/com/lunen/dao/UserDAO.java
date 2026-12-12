package com.lunen.dao;

import com.lunen.db.DatabaseConnection;
import com.lunen.model.Customer;
import com.lunen.model.User;
import com.lunen.patterns.factory.UserFactory;
import com.lunen.security.PasswordUtil;
import com.lunen.security.SessionManager;
import com.lunen.security.ValidationUtil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

import com.lunen.security.Permission;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * users tablosu veri erişim katmanı (Taraf A).
 */
public class UserDAO {

    private Connection getConnection() {
        return DatabaseConnection.getInstance().getConnection();
    }

    public User findByEmail(String email) {
        if (email == null || email.isBlank()) {
            return null;
        }
        String sql = "SELECT id, full_name, email, password_hash, phone, address, role, created_at "
                   + "FROM users WHERE LOWER(email) = LOWER(?)";
        try (PreparedStatement ps = getConnection().prepareStatement(sql)) {
            ps.setString(1, email.trim());
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapRow(rs) : null;
            }
        } catch (SQLException e) {
            throw new RuntimeException("Kullanıcı aranırken veritabanı hatası oluştu.", e);
        }
    }

    public User findById(int userId) {
        String sql = "SELECT id, full_name, email, password_hash, phone, address, role, created_at "
                   + "FROM users WHERE id = ?";
        try (PreparedStatement ps = getConnection().prepareStatement(sql)) {
            ps.setInt(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapRow(rs) : null;
            }
        } catch (SQLException e) {
            throw new RuntimeException("Kullanıcı bilgisi okunamadı.", e);
        }
    }

    public boolean emailExists(String email) {
        return findByEmail(email) != null;
    }

    /**
     * E-posta ve düz metin şifreyi doğrular; eşleşirse Customer veya Admin döndürür, hatalıysa null döner.
     */
    public User authenticate(String email, String plainPassword) {
        if (!ValidationUtil.isNotBlank(email) || plainPassword == null || plainPassword.isEmpty()) {
            return null;
        }
        User user = findByEmail(email);
        if (user == null) {
            return null;
        }
        return PasswordUtil.verifyPassword(plainPassword, user.getPasswordHash()) ? user : null;
    }

    /**
     * Yeni müşteri hesabı oluşturur. Her zaman CUSTOMER rolüyle kayıt açar.
     */
    public Customer registerCustomer(String fullName, String email, String plainPassword,
                                     String phone, String address) {
        if (!ValidationUtil.isNotBlank(fullName)) {
            throw new IllegalArgumentException("Ad soyad alanı boş bırakılamaz.");
        }
        if (!ValidationUtil.isValidEmail(email)) {
            throw new IllegalArgumentException("Geçerli bir e-posta adresi giriniz.");
        }
        if (!ValidationUtil.isValidPassword(plainPassword)) {
            throw new IllegalArgumentException("Şifre en az 6 karakter olmalıdır.");
        }
        if (ValidationUtil.isNotBlank(phone) && !ValidationUtil.isValidPhone(phone)) {
            throw new IllegalArgumentException("Telefon numarası geçersiz (ör. 05XX XXX XX XX).");
        }
        String normalizedEmail = email.trim().toLowerCase();
        if (emailExists(normalizedEmail)) {
            throw new IllegalArgumentException("Bu e-posta adresi ile kayıtlı bir hesap zaten var.");
        }

        String passwordHash = PasswordUtil.hashPassword(plainPassword);
        String cleanName = fullName.trim();
        String cleanPhone = phone != null ? phone.trim() : "";
        String cleanAddress = address != null ? address.trim() : "";

        String sql = "INSERT INTO users (full_name, email, password_hash, phone, address, role) "
                   + "VALUES (?, ?, ?, ?, ?, 'CUSTOMER')";
        try (PreparedStatement ps = getConnection().prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, cleanName);
            ps.setString(2, normalizedEmail);
            ps.setString(3, passwordHash);
            ps.setString(4, cleanPhone);
            ps.setString(5, cleanAddress);
            ps.executeUpdate();

            int generatedId = 0;
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    generatedId = keys.getInt(1);
                }
            }
            Customer created = UserFactory.createNewCustomer(cleanName, normalizedEmail, passwordHash, cleanPhone, cleanAddress);
            created.setId(generatedId);
            return created;
        } catch (SQLException e) {
            throw new RuntimeException("Kayıt sırasında veritabanı hatası oluştu.", e);
        }
    }

    public void updateProfile(int userId, String fullName, String phone, String address) {
        SessionManager.getInstance().requireLoggedIn();
        if (SessionManager.getInstance().getCurrentUser().getId() != userId) {
            throw new SecurityException("Yalnızca kendi profil bilgilerinizi güncelleyebilirsiniz.");
        }
        if (!ValidationUtil.isNotBlank(fullName)) {
            throw new IllegalArgumentException("Ad soyad boş bırakılamaz.");
        }
        if (ValidationUtil.isNotBlank(phone) && !ValidationUtil.isValidPhone(phone)) {
            throw new IllegalArgumentException("Geçerli bir telefon numarası giriniz.");
        }

        String sql = "UPDATE users SET full_name = ?, phone = ?, address = ? WHERE id = ?";
        try (PreparedStatement ps = getConnection().prepareStatement(sql)) {
            ps.setString(1, fullName.trim());
            ps.setString(2, phone != null ? phone.trim() : "");
            ps.setString(3, address != null ? address.trim() : "");
            ps.setInt(4, userId);
            ps.executeUpdate();

            User current = SessionManager.getInstance().getCurrentUser();
            current.setFullName(fullName.trim());
            current.setPhone(phone != null ? phone.trim() : "");
            current.setAddress(address != null ? address.trim() : "");
        } catch (SQLException e) {
            throw new RuntimeException("Profil güncellenemedi.", e);
        }
    }

    /**
     * Şifre değiştirmeden önce mevcut şifrenin doğruluğunu zorunlu kılar.
     */
    public void changePassword(int userId, String currentPlainPassword, String newPlainPassword) {
        SessionManager.getInstance().requireLoggedIn();
        if (SessionManager.getInstance().getCurrentUser().getId() != userId) {
            throw new SecurityException("Yalnızca kendi şifrenizi değiştirebilirsiniz.");
        }
        if (!ValidationUtil.isValidPassword(newPlainPassword)) {
            throw new IllegalArgumentException("Yeni şifre en az 6 karakter olmalıdır.");
        }

        User freshUser = findById(userId);
        if (freshUser == null || !PasswordUtil.verifyPassword(currentPlainPassword, freshUser.getPasswordHash())) {
            throw new IllegalArgumentException("Mevcut şifreniz hatalı.");
        }

        String newHash = PasswordUtil.hashPassword(newPlainPassword);
        String sql = "UPDATE users SET password_hash = ? WHERE id = ?";
        try (PreparedStatement ps = getConnection().prepareStatement(sql)) {
            ps.setString(1, newHash);
            ps.setInt(2, userId);
            ps.executeUpdate();
            SessionManager.getInstance().getCurrentUser().setPasswordHash(newHash);
        } catch (SQLException e) {
            throw new RuntimeException("Şifre güncellenemedi.", e);
        }
    }

    private static final Set<String> VALID_ROLES = Set.of(
            "CUSTOMER", "EDITOR", "PRODUCT_MANAGER", "ORDER_OPERATOR", "ADMIN"
    );

    public List<User> getAllUsers(String searchQuery, String roleFilter) {
        SessionManager.getInstance().requirePermission(Permission.MANAGE_USERS);
        StringBuilder sql = new StringBuilder(
                "SELECT id, full_name, email, password_hash, phone, address, role, created_at "
                        + "FROM users WHERE 1 = 1 "
        );
        List<Object> params = new ArrayList<>();

        if (searchQuery != null && !searchQuery.trim().isEmpty()) {
            String pattern = "%" + searchQuery.trim().toLowerCase(Locale.ROOT) + "%";
            sql.append("AND (LOWER(full_name) LIKE ? OR LOWER(email) LIKE ? OR LOWER(COALESCE(phone, '')) LIKE ?) ");
            params.add(pattern);
            params.add(pattern);
            params.add(pattern);
        }
        if (roleFilter != null && !roleFilter.trim().isEmpty() && !"ALL".equalsIgnoreCase(roleFilter.trim())) {
            sql.append("AND UPPER(role) = ? ");
            params.add(roleFilter.trim().toUpperCase(Locale.ROOT));
        }
        sql.append("ORDER BY id ASC");

        List<User> list = new ArrayList<>();
        try (PreparedStatement ps = getConnection().prepareStatement(sql.toString())) {
            for (int i = 0; i < params.size(); i++) {
                ps.setObject(i + 1, params.get(i));
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapRow(rs));
                }
            }
            return list;
        } catch (SQLException e) {
            throw new RuntimeException("Kullanıcı listesi alınamadı.", e);
        }
    }

    public void updateUserRole(int userId, String newRole) {
        SessionManager sm = SessionManager.getInstance();
        sm.requirePermission(Permission.MANAGE_USERS);

        if (userId <= 0 || newRole == null || newRole.isBlank()) {
            throw new IllegalArgumentException("Geçerli bir kullanıcı ve rol seçilmelidir.");
        }
        String normalizedRole = newRole.trim().toUpperCase(Locale.ROOT);
        if (!VALID_ROLES.contains(normalizedRole)) {
            throw new IllegalArgumentException("Geçersiz rol kodu: " + normalizedRole);
        }
        if (sm.getCurrentUser().getId() == userId && !"ADMIN".equals(normalizedRole)) {
            throw new IllegalArgumentException("Kendi sistem yöneticisi (ADMIN) yetkinizi düşüremezsiniz.");
        }

        String sql = "UPDATE users SET role = ? WHERE id = ?";
        try (PreparedStatement ps = getConnection().prepareStatement(sql)) {
            ps.setString(1, normalizedRole);
            ps.setInt(2, userId);
            int affected = ps.executeUpdate();
            if (affected == 0) {
                throw new IllegalArgumentException("Rolü güncellenecek kullanıcı bulunamadı.");
            }
        } catch (SQLException e) {
            throw new RuntimeException("Kullanıcı rolü güncellenemedi.", e);
        }
    }

    public User createUserByAdmin(String fullName, String email, String plainPassword, String phone, String role) {
        SessionManager.getInstance().requirePermission(Permission.MANAGE_USERS);

        if (!ValidationUtil.isNotBlank(fullName)) {
            throw new IllegalArgumentException("Ad soyad alanı boş bırakılamaz.");
        }
        if (!ValidationUtil.isValidEmail(email)) {
            throw new IllegalArgumentException("Geçerli bir e-posta adresi giriniz.");
        }
        if (!ValidationUtil.isValidPassword(plainPassword)) {
            throw new IllegalArgumentException("Şifre en az 6 karakter olmalıdır.");
        }
        if (ValidationUtil.isNotBlank(phone) && !ValidationUtil.isValidPhone(phone)) {
            throw new IllegalArgumentException("Telefon numarası geçersiz (ör. 05XX XXX XX XX).");
        }
        String normalizedRole = role != null ? role.trim().toUpperCase(Locale.ROOT) : "";
        if (!VALID_ROLES.contains(normalizedRole)) {
            throw new IllegalArgumentException("Geçerli bir rol seçiniz.");
        }
        String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);
        if (emailExists(normalizedEmail)) {
            throw new IllegalArgumentException("Bu e-posta adresi ile kayıtlı bir hesap zaten var.");
        }

        String passwordHash = PasswordUtil.hashPassword(plainPassword);
        String cleanName = fullName.trim();
        String cleanPhone = phone != null ? phone.trim() : "";

        String sql = "INSERT INTO users (full_name, email, password_hash, phone, address, role) "
                + "VALUES (?, ?, ?, ?, '', ?)";
        try (PreparedStatement ps = getConnection().prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, cleanName);
            ps.setString(2, normalizedEmail);
            ps.setString(3, passwordHash);
            ps.setString(4, cleanPhone);
            ps.setString(5, normalizedRole);
            ps.executeUpdate();

            int generatedId = 0;
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    generatedId = keys.getInt(1);
                }
            }
            return UserFactory.createUser(normalizedRole, generatedId, cleanName, normalizedEmail,
                    passwordHash, cleanPhone, "", null);
        } catch (SQLException e) {
            throw new RuntimeException("Kullanıcı oluşturulamadı.", e);
        }
    }

    private User mapRow(ResultSet rs) throws SQLException {
        return UserFactory.createUser(
                rs.getString("role"),
                rs.getInt("id"),
                rs.getString("full_name"),
                rs.getString("email"),
                rs.getString("password_hash"),
                rs.getString("phone"),
                rs.getString("address"),
                rs.getString("created_at")
        );
    }
}