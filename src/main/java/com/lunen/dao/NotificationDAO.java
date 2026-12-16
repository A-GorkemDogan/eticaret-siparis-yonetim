package com.lunen.dao;

import com.lunen.db.DatabaseConnection;
import com.lunen.model.Notification;
import com.lunen.security.Permission;
import com.lunen.security.SessionManager;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;

public class NotificationDAO {

    public void addNotification(Notification notification) {
        validateNotification(notification);

        String sql = "INSERT INTO notifications (order_id, user_id, type, message, created_at) "
                + "VALUES (?, ?, ?, ?, COALESCE(?, datetime('now', 'localtime')))";

        Connection conn = DatabaseConnection.getInstance().getConnection();
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, notification.getOrderId());

            if (notification.getUserId() == null) {
                ps.setNull(2, Types.INTEGER);
            } else {
                ps.setInt(2, notification.getUserId());
            }

            ps.setString(3, notification.getType().trim());
            ps.setString(4, notification.getMessage().trim());

            if (notification.getCreatedAt() == null || notification.getCreatedAt().trim().isEmpty()) {
                ps.setNull(5, Types.VARCHAR);
            } else {
                ps.setString(5, notification.getCreatedAt().trim());
            }

            ps.executeUpdate();

            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    notification.setId(keys.getInt(1));
                }
            }

        } catch (SQLException e) {
            throw new RuntimeException("Bildirim kaydedilirken bir veritabanı hatası oluştu.", e);
        }
    }

    public List<Notification> getNotificationsByUserId(int userId) {
        SessionManager session = SessionManager.getInstance();
        session.requireLoggedIn();

        if (!session.hasPermission(Permission.MANAGE_ORDERS)
                && session.getCurrentUser().getId() != userId) {
            throw new SecurityException("Yalnızca kendi bildirim kayıtlarınızı görüntüleyebilirsiniz.");
        }

        if (userId <= 0) {
            return new ArrayList<>();
        }

        String sql = "SELECT id, order_id, user_id, type, message, created_at "
                + "FROM notifications "
                + "WHERE user_id = ? AND type = 'CUSTOMER' "
                + "ORDER BY created_at DESC, id DESC";

        List<Notification> notifications = new ArrayList<>();
        Connection conn = DatabaseConnection.getInstance().getConnection();

        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, userId);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    notifications.add(mapRow(rs));
                }
            }
            return notifications;

        } catch (SQLException e) {
            throw new RuntimeException("Kullanıcı bildirimleri getirilirken bir veritabanı hatası oluştu.", e);
        }
    }

    public List<Notification> getStockAlerts() {
        SessionManager session = SessionManager.getInstance();
        session.requireLoggedIn();
        if (!session.hasPermission(Permission.MANAGE_ORDERS)
                && !session.hasPermission(Permission.MANAGE_PRODUCTS)) {
            throw new SecurityException("Stok uyarılarını görüntülemek için yetkiniz bulunmuyor.");
        }

        String sql = "SELECT id, order_id, user_id, type, message, created_at "
                + "FROM notifications "
                + "WHERE type = 'STOCK_ALERT' "
                + "ORDER BY created_at DESC, id DESC";

        List<Notification> alerts = new ArrayList<>();
        Connection conn = DatabaseConnection.getInstance().getConnection();

        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                alerts.add(mapRow(rs));
            }
            return alerts;

        } catch (SQLException e) {
            throw new RuntimeException("Stok uyarıları getirilirken bir veritabanı hatası oluştu.", e);
        }
    }

    public List<Notification> getAdminOperationalAlerts() {
        SessionManager session = SessionManager.getInstance();
        session.requireLoggedIn();
        if (!session.hasPermission(Permission.MANAGE_ORDERS)
                && !session.hasPermission(Permission.MANAGE_PRODUCTS)) {
            throw new SecurityException("Operasyon uyarılarını görüntülemek için yetkiniz bulunmuyor.");
        }

        String sql = "SELECT id, order_id, user_id, type, message, created_at "
                + "FROM notifications "
                + "WHERE type IN ('STOCK_ALERT', 'ADDRESS_CHANGE') "
                + "ORDER BY created_at DESC, id DESC";

        List<Notification> alerts = new ArrayList<>();
        Connection conn = DatabaseConnection.getInstance().getConnection();

        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                alerts.add(mapRow(rs));
            }
            return alerts;

        } catch (SQLException e) {
            throw new RuntimeException("Operasyon uyarıları getirilirken bir veritabanı hatası oluştu.", e);
        }
    }

    private Notification mapRow(ResultSet rs) throws SQLException {
        Notification notification = new Notification();
        notification.setId(rs.getInt("id"));
        notification.setOrderId(rs.getInt("order_id"));

        int rawUserId = rs.getInt("user_id");
        notification.setUserId(rs.wasNull() ? null : rawUserId);

        notification.setType(rs.getString("type"));
        notification.setMessage(rs.getString("message"));
        notification.setCreatedAt(rs.getString("created_at"));
        return notification;
    }

    private void validateNotification(Notification notification) {
        if (notification == null) {
            throw new IllegalArgumentException("Bildirim bilgisi boş olamaz.");
        }
        if (notification.getOrderId() <= 0) {
            throw new IllegalArgumentException("Bildirim geçerli bir siparişe bağlı olmalıdır.");
        }
        String type = notification.getType() != null ? notification.getType().trim() : "";
        if (!"CUSTOMER".equals(type) && !"STOCK_ALERT".equals(type) && !"ADDRESS_CHANGE".equals(type)) {
            throw new IllegalArgumentException("Bildirim türü yalnızca CUSTOMER, STOCK_ALERT veya ADDRESS_CHANGE olabilir.");
        }
        if ("CUSTOMER".equals(type) && (notification.getUserId() == null || notification.getUserId() <= 0)) {
            throw new IllegalArgumentException("Müşteri bildirimi için geçerli bir kullanıcı kimliği gereklidir.");
        }
        if (notification.getMessage() == null || notification.getMessage().trim().isEmpty()) {
            throw new IllegalArgumentException("Bildirim mesajı boş bırakılamaz.");
        }
    }
}