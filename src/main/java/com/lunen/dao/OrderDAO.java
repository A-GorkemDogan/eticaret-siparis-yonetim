package com.lunen.dao;

import com.lunen.db.DatabaseConnection;
import com.lunen.model.Order;
import com.lunen.model.OrderItem;
import com.lunen.model.OrderStatus;
import com.lunen.model.OrderStatusHistory;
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

public class OrderDAO {

    private static final String BASE_ORDER_SELECT =
            "SELECT o.id, o.user_id, u.full_name AS customer_name, u.email AS customer_email, "
                    + "       o.subtotal_amount, o.shipping_fee, o.total_amount, "
                    + "       o.shipping_address_title, o.shipping_address, o.order_note, "
                    + "       o.payment_method, o.payment_ref, o.status, o.created_at "
                    + "FROM orders o "
                    + "JOIN users u ON u.id = o.user_id ";

    public int createOrder(Order order, List<OrderItem> items) {
        SessionManager session = SessionManager.getInstance();
        session.requireLoggedIn();
        validateOrderAndItems(order, items);

        // Müşteri yalnızca kendi adına sipariş oluşturabilir
        if (!session.hasPermission(Permission.MANAGE_ORDERS)
                && session.getCurrentUser().getId() != order.getUserId()) {
            throw new SecurityException("Başka bir kullanıcı adına sipariş oluşturamazsınız.");
        }

        // Tutarlar dışarıdan hesaplanmadıysa kalemler üzerinden hesapla
        if (order.getSubtotalAmount() <= 0) {
            double subtotal = 0.0;
            for (OrderItem item : items) {
                subtotal += item.getLineTotal();
            }
            double shippingFee = Order.calculateShippingFee(subtotal);
            order.setSubtotalAmount(subtotal);
            order.setShippingFee(shippingFee);
            order.setTotalAmount(subtotal + shippingFee);
        }

        OrderStatus initialStatus = order.getStatus() != null ? order.getStatus() : OrderStatus.CREATED;
        order.setStatus(initialStatus);

        String insertOrderSql =
                "INSERT INTO orders "
                        + "(user_id, subtotal_amount, shipping_fee, total_amount, "
                        + " shipping_address_title, shipping_address, order_note, "
                        + " payment_method, payment_ref, status, created_at) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, COALESCE(?, datetime('now', 'localtime')))";

        String insertItemSql =
                "INSERT INTO order_items "
                        + "(order_id, variant_id, product_name, variant_name, quantity, unit_price, bundle_name) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?)";

        Connection conn = DatabaseConnection.getInstance().getConnection();
        boolean previousAutoCommit = true;

        try {
            previousAutoCommit = conn.getAutoCommit();
            conn.setAutoCommit(false);

            // 1. Adım: Sipariş oluşmadan önce tüm varyantların aktiflik ve stok yeterliliğini doğrula
            verifyStockAvailability(conn, items);

            // 2. Adım: Ana sipariş kaydını ekle
            int orderId;
            try (PreparedStatement ps = conn.prepareStatement(insertOrderSql, Statement.RETURN_GENERATED_KEYS)) {
                ps.setInt(1, order.getUserId());
                ps.setDouble(2, order.getSubtotalAmount());
                ps.setDouble(3, order.getShippingFee());
                ps.setDouble(4, order.getTotalAmount());
                ps.setString(5, trimOrNull(order.getShippingAddressTitle()));
                ps.setString(6, order.getShippingAddress().trim());
                ps.setString(7, trimOrNull(order.getOrderNote()));
                ps.setString(8, order.getPaymentMethod().trim().toUpperCase(Locale.ROOT));
                ps.setString(9, trimOrNull(order.getPaymentRef()));
                ps.setString(10, initialStatus.name());

                String createdAt = trimOrNull(order.getCreatedAt());
                if (createdAt == null) {
                    ps.setNull(11, Types.VARCHAR);
                } else {
                    ps.setString(11, createdAt);
                }

                ps.executeUpdate();

                try (ResultSet keys = ps.getGeneratedKeys()) {
                    if (!keys.next()) {
                        throw new SQLException("Sipariş oluşturuldu ancak kimlik (ID) bilgisi alınamadı.");
                    }
                    orderId = keys.getInt(1);
                    order.setId(orderId);
                }
            }

            // 3. Adım: Sipariş kalemlerini ekle
            try (PreparedStatement itemPs = conn.prepareStatement(insertItemSql, Statement.RETURN_GENERATED_KEYS)) {
                for (OrderItem item : items) {
                    item.setOrderId(orderId);
                    itemPs.setInt(1, orderId);
                    itemPs.setInt(2, item.getVariantId());
                    itemPs.setString(3, item.getProductName().trim());
                    itemPs.setString(4, defaultIfBlank(item.getVariantName(), "Standart"));
                    itemPs.setInt(5, item.getQuantity());
                    itemPs.setDouble(6, item.getUnitPrice());
                    itemPs.setString(7, trimOrNull(item.getBundleName()));
                    itemPs.executeUpdate();

                    try (ResultSet itemKeys = itemPs.getGeneratedKeys()) {
                        if (itemKeys.next()) {
                            item.setId(itemKeys.getInt(1));
                        }
                    }
                }
            }

            conn.commit();
            order.setItems(new ArrayList<>(items));
            return orderId;

        } catch (RuntimeException e) {
            rollbackQuietly(conn);
            throw e;
        } catch (SQLException e) {
            rollbackQuietly(conn);
            throw new RuntimeException("Sipariş oluşturulurken bir veritabanı hatası oluştu.", e);
        } finally {
            restoreAutoCommit(conn, previousAutoCommit);
        }
    }

    public Order getOrderById(int orderId) {
        SessionManager session = SessionManager.getInstance();
        session.requireLoggedIn();

        if (orderId <= 0) {
            return null;
        }

        String sql = BASE_ORDER_SELECT + "WHERE o.id = ?";
        Connection conn = DatabaseConnection.getInstance().getConnection();

        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, orderId);

            Order order = null;
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    order = mapOrderRow(rs);
                }
            }

            if (order == null) {
                return null;
            }

            // Müşteri yalnızca kendi siparişini görüntüleyebilir
            if (!session.hasPermission(Permission.MANAGE_ORDERS)
                    && order.getUserId() != session.getCurrentUser().getId()) {
                throw new SecurityException("Bu siparişi görüntüleme yetkiniz bulunmuyor.");
            }

            populateOrderItems(conn, List.of(order));
            return order;

        } catch (SQLException e) {
            throw new RuntimeException("Sipariş detayı getirilirken bir veritabanı hatası oluştu.", e);
        }
    }

    public List<OrderItem> getOrderItems(int orderId) {
        if (orderId <= 0) {
            return new ArrayList<>();
        }

        String sql = "SELECT id, order_id, variant_id, product_name, variant_name, "
                + "       quantity, unit_price, bundle_name "
                + "FROM order_items "
                + "WHERE order_id = ? "
                + "ORDER BY id ASC";

        List<OrderItem> items = new ArrayList<>();
        Connection conn = DatabaseConnection.getInstance().getConnection();

        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, orderId);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    items.add(mapOrderItemRow(rs));
                }
            }
            return items;

        } catch (SQLException e) {
            throw new RuntimeException("Sipariş kalemleri getirilirken bir veritabanı hatası oluştu.", e);
        }
    }

    public List<Order> getOrdersByUserId(int userId) {
        SessionManager session = SessionManager.getInstance();
        session.requireLoggedIn();

        if (userId <= 0) {
            return new ArrayList<>();
        }

        if (!session.hasPermission(Permission.MANAGE_ORDERS)
                && session.getCurrentUser().getId() != userId) {
            throw new SecurityException("Yalnızca kendi sipariş kayıtlarınızı görüntüleyebilirsiniz.");
        }

        String sql = BASE_ORDER_SELECT
                + "WHERE o.user_id = ? "
                + "ORDER BY o.created_at DESC, o.id DESC";

        List<Order> orders = new ArrayList<>();
        Connection conn = DatabaseConnection.getInstance().getConnection();

        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, userId);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    orders.add(mapOrderRow(rs));
                }
            }

            populateOrderItems(conn, orders);
            return orders;

        } catch (SQLException e) {
            throw new RuntimeException("Kullanıcı siparişleri listelenirken bir veritabanı hatası oluştu.", e);
        }
    }

    public List<Order> filterOrders(String customerQuery, OrderStatus status, String startDate, String endDate) {
        SessionManager.getInstance().requirePermission(Permission.MANAGE_ORDERS);

        StringBuilder sql = new StringBuilder(BASE_ORDER_SELECT);
        sql.append("WHERE 1 = 1 ");

        List<Object> params = new ArrayList<>();

        if (customerQuery != null && !customerQuery.trim().isEmpty()) {
            String pattern = "%" + customerQuery.trim().toLowerCase(Locale.ROOT) + "%";
            sql.append("AND (LOWER(u.full_name) LIKE ? OR LOWER(u.email) LIKE ? OR CAST(o.id AS TEXT) LIKE ?) ");
            params.add(pattern);
            params.add(pattern);
            params.add(pattern);
        }

        if (status != null) {
            sql.append("AND o.status = ? ");
            params.add(status.name());
        }

        if (startDate != null && !startDate.trim().isEmpty()) {
            sql.append("AND date(o.created_at) >= date(?) ");
            params.add(startDate.trim());
        }

        if (endDate != null && !endDate.trim().isEmpty()) {
            sql.append("AND date(o.created_at) <= date(?) ");
            params.add(endDate.trim());
        }

        sql.append("ORDER BY o.created_at DESC, o.id DESC");

        List<Order> orders = new ArrayList<>();
        Connection conn = DatabaseConnection.getInstance().getConnection();

        try (PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            for (int i = 0; i < params.size(); i++) {
                ps.setObject(i + 1, params.get(i));
            }

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    orders.add(mapOrderRow(rs));
                }
            }

            populateOrderItems(conn, orders);
            return orders;

        } catch (SQLException e) {
            throw new RuntimeException("Siparişler filtrelenirken bir veritabanı hatası oluştu.", e);
        }
    }

    public void updateOrderStatus(int orderId, OrderStatus newStatus) {
        SessionManager session = SessionManager.getInstance();
        session.requireLoggedIn();

        if (orderId <= 0 || newStatus == null) {
            throw new IllegalArgumentException("Geçerli bir sipariş ve yeni durum belirtilmelidir.");
        }

        // Sipariş yetkisi yoksa (müşteri ise) yalnızca kendi siparişini iptal edebilir
        if (!session.hasPermission(Permission.MANAGE_ORDERS)) {
            if (newStatus != OrderStatus.CANCELLED) {
                throw new SecurityException("Sipariş durumunu yalnızca yetkili personel değiştirebilir.");
            }
            Order existing = getOrderById(orderId);
            if (existing == null) {
                throw new IllegalArgumentException("Güncellenecek sipariş bulunamadı.");
            }
        }

        String sql = "UPDATE orders SET status = ? WHERE id = ?";
        Connection conn = DatabaseConnection.getInstance().getConnection();

        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, newStatus.name());
            ps.setInt(2, orderId);

            int affected = ps.executeUpdate();
            if (affected == 0) {
                throw new IllegalArgumentException("Güncellenecek sipariş bulunamadı.");
            }

        } catch (SQLException e) {
            throw new RuntimeException("Sipariş durumu güncellenirken bir veritabanı hatası oluştu.", e);
        }
    }

    public void updateShippingAddress(int orderId, int requestingUserId, String newTitle, String newFormattedAddress) {
        SessionManager session = SessionManager.getInstance();
        session.requireLoggedIn();

        if (orderId <= 0) {
            throw new IllegalArgumentException("Geçerli bir sipariş belirtilmelidir.");
        }
        if (requestingUserId <= 0) {
            throw new IllegalArgumentException("Geçerli bir kullanıcı kimliği belirtilmelidir.");
        }
        if (session.getCurrentUser().getId() != requestingUserId) {
            throw new SecurityException("Yalnızca kendi hesabınız adına teslimat adresi güncelleyebilirsiniz.");
        }
        if (newFormattedAddress == null || newFormattedAddress.trim().isEmpty()) {
            throw new IllegalArgumentException("Yeni teslimat adresi boş bırakılamaz.");
        }

        String cleanTitle = defaultIfBlank(newTitle, "Adres");
        String cleanAddress = newFormattedAddress.trim();

        String selectSql = "SELECT user_id, status FROM orders WHERE id = ?";
        String updateSql = "UPDATE orders SET shipping_address_title = ?, shipping_address = ? WHERE id = ?";
        String insertNotifSql = "INSERT INTO notifications (order_id, user_id, type, message, created_at) "
                + "VALUES (?, NULL, 'ADDRESS_CHANGE', ?, datetime('now', 'localtime'))";

        Connection conn = DatabaseConnection.getInstance().getConnection();
        boolean previousAutoCommit = true;

        try {
            previousAutoCommit = conn.getAutoCommit();
            conn.setAutoCommit(false);

            OrderStatus currentStatus;
            try (PreparedStatement checkPs = conn.prepareStatement(selectSql)) {
                checkPs.setInt(1, orderId);
                try (ResultSet rs = checkPs.executeQuery()) {
                    if (!rs.next()) {
                        throw new IllegalArgumentException("Güncellenecek sipariş bulunamadı.");
                    }
                    int ownerId = rs.getInt("user_id");
                    if (ownerId != requestingUserId) {
                        throw new SecurityException("Yalnızca kendi siparişinizin teslimat adresini değiştirebilirsiniz.");
                    }
                    currentStatus = OrderStatus.fromString(rs.getString("status"));
                }
            }

            if (currentStatus == OrderStatus.SHIPPED) {
                throw new IllegalStateException("Kargoya verilmiş siparişlerin teslimat adresi değiştirilemez.");
            }
            if (currentStatus == OrderStatus.DELIVERED) {
                throw new IllegalStateException("Teslim edilmiş siparişlerin teslimat adresi değiştirilemez.");
            }
            if (currentStatus == OrderStatus.CANCELLED) {
                throw new IllegalStateException("İptal edilmiş siparişlerin teslimat adresi değiştirilemez.");
            }
            if (currentStatus != OrderStatus.CREATED
                    && currentStatus != OrderStatus.APPROVED
                    && currentStatus != OrderStatus.PREPARING) {
                throw new IllegalStateException("Bu durumdaki siparişin teslimat adresi değiştirilemez.");
            }

            try (PreparedStatement updPs = conn.prepareStatement(updateSql)) {
                updPs.setString(1, cleanTitle);
                updPs.setString(2, cleanAddress);
                updPs.setInt(3, orderId);
                updPs.executeUpdate();
            }

            String alertMessage = "#" + orderId + " numaralı siparişin teslimat adresi müşteri tarafından güncellendi: ["
                    + cleanTitle + "] - " + cleanAddress;
            try (PreparedStatement notifPs = conn.prepareStatement(insertNotifSql)) {
                notifPs.setInt(1, orderId);
                notifPs.setString(2, alertMessage);
                notifPs.executeUpdate();
            }

            conn.commit();

        } catch (RuntimeException e) {
            rollbackQuietly(conn);
            throw e;
        } catch (SQLException e) {
            rollbackQuietly(conn);
            throw new RuntimeException("Teslimat adresi güncellenirken bir veritabanı hatası oluştu.", e);
        } finally {
            restoreAutoCommit(conn, previousAutoCommit);
        }
    }

    public void addStatusHistory(OrderStatusHistory history) {
        SessionManager.getInstance().requireLoggedIn();

        if (history == null || history.getOrderId() <= 0) {
            throw new IllegalArgumentException("Durum geçmişi için geçerli bir sipariş gereklidir.");
        }
        if (history.getNewStatus() == null || history.getNewStatus().trim().isEmpty()) {
            throw new IllegalArgumentException("Yeni sipariş durumu boş olamaz.");
        }
        if (history.getChangedByUserId() <= 0) {
            throw new IllegalArgumentException("İşlemi yapan kullanıcı bilgisi gereklidir.");
        }

        String sql = "INSERT INTO order_status_history "
                + "(order_id, old_status, new_status, changed_by_user_id, changed_at) "
                + "VALUES (?, ?, ?, ?, COALESCE(?, datetime('now', 'localtime')))";

        Connection conn = DatabaseConnection.getInstance().getConnection();
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, history.getOrderId());

            String oldStatus = trimOrNull(history.getOldStatus());
            if (oldStatus == null) {
                ps.setNull(2, Types.VARCHAR);
            } else {
                ps.setString(2, oldStatus);
            }

            ps.setString(3, history.getNewStatus().trim());
            ps.setInt(4, history.getChangedByUserId());

            String changedAt = trimOrNull(history.getChangedAt());
            if (changedAt == null) {
                ps.setNull(5, Types.VARCHAR);
            } else {
                ps.setString(5, changedAt);
            }

            ps.executeUpdate();

            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    history.setId(keys.getInt(1));
                }
            }

        } catch (SQLException e) {
            throw new RuntimeException("Sipariş durum geçmişi kaydedilirken bir veritabanı hatası oluştu.", e);
        }
    }

    public List<OrderStatusHistory> getStatusHistory(int orderId) {
        SessionManager session = SessionManager.getInstance();
        session.requireLoggedIn();

        if (orderId <= 0) {
            return new ArrayList<>();
        }

        if (!session.hasPermission(Permission.MANAGE_ORDERS)) {
            Order order = getOrderById(orderId);
            if (order == null) {
                return new ArrayList<>();
            }
        }

        String sql = "SELECT h.id, h.order_id, h.old_status, h.new_status, "
                + "       h.changed_by_user_id, u.full_name AS changed_by_name, h.changed_at "
                + "FROM order_status_history h "
                + "LEFT JOIN users u ON u.id = h.changed_by_user_id "
                + "WHERE h.order_id = ? "
                + "ORDER BY h.changed_at ASC, h.id ASC";

        List<OrderStatusHistory> historyList = new ArrayList<>();
        Connection conn = DatabaseConnection.getInstance().getConnection();

        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, orderId);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    OrderStatusHistory history = new OrderStatusHistory();
                    history.setId(rs.getInt("id"));
                    history.setOrderId(rs.getInt("order_id"));
                    history.setOldStatus(rs.getString("old_status"));
                    history.setNewStatus(rs.getString("new_status"));
                    history.setChangedByUserId(rs.getInt("changed_by_user_id"));
                    history.setChangedByName(rs.getString("changed_by_name"));
                    history.setChangedAt(rs.getString("changed_at"));
                    historyList.add(history);
                }
            }
            return historyList;

        } catch (SQLException e) {
            throw new RuntimeException("Sipariş durum geçmişi getirilirken bir veritabanı hatası oluştu.", e);
        }
    }

    // =========================================================================
    // YARDIMCI METOTLAR
    // =========================================================================

    private void verifyStockAvailability(Connection conn, List<OrderItem> items) throws SQLException {
        // Aynı varyant birden fazla kalemde geçiyorsa toplam adedi toplayarak kontrol et
        Map<Integer, Integer> requestedQtyByVariant = new LinkedHashMap<>();
        for (OrderItem item : items) {
            requestedQtyByVariant.merge(item.getVariantId(), item.getQuantity(), Integer::sum);
        }

        String checkSql = "SELECT pv.stock, pv.is_active AS variant_active, p.is_active AS product_active, "
                + "       p.name AS product_name, pv.display_name "
                + "FROM product_variants pv "
                + "JOIN products p ON p.id = pv.product_id "
                + "WHERE pv.id = ?";

        try (PreparedStatement ps = conn.prepareStatement(checkSql)) {
            for (Map.Entry<Integer, Integer> entry : requestedQtyByVariant.entrySet()) {
                int variantId = entry.getKey();
                int requestedQty = entry.getValue();

                ps.setInt(1, variantId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) {
                        throw new IllegalStateException("Sepetteki bir ürün varyantı sistemde bulunamadı (ID: " + variantId + ").");
                    }
                    boolean variantActive = rs.getInt("variant_active") == 1;
                    boolean productActive = rs.getInt("product_active") == 1;
                    int currentStock = rs.getInt("stock");
                    String label = rs.getString("product_name") + " (" + rs.getString("display_name") + ")";

                    if (!productActive || !variantActive) {
                        throw new IllegalStateException("Satışta olmayan ürün sipariş edilemez: " + label);
                    }
                    if (currentStock < requestedQty) {
                        throw new IllegalStateException("Yetersiz stok: " + label
                                + " için mevcut stok " + currentStock + ", istenen adet " + requestedQty + ".");
                    }
                }
            }
        }
    }

    private void populateOrderItems(Connection conn, List<Order> orders) throws SQLException {
        if (orders == null || orders.isEmpty()) {
            return;
        }

        Map<Integer, Order> orderMap = new LinkedHashMap<>();
        StringBuilder placeholders = new StringBuilder();
        for (int i = 0; i < orders.size(); i++) {
            Order o = orders.get(i);
            o.setItems(new ArrayList<>());
            orderMap.put(o.getId(), o);
            if (i > 0) {
                placeholders.append(", ");
            }
            placeholders.append("?");
        }

        String sql = "SELECT id, order_id, variant_id, product_name, variant_name, "
                + "       quantity, unit_price, bundle_name "
                + "FROM order_items "
                + "WHERE order_id IN (" + placeholders + ") "
                + "ORDER BY id ASC";

        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            int idx = 1;
            for (Integer orderId : orderMap.keySet()) {
                ps.setInt(idx++, orderId);
            }

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    OrderItem item = mapOrderItemRow(rs);
                    Order parent = orderMap.get(item.getOrderId());
                    if (parent != null) {
                        parent.getItems().add(item);
                    }
                }
            }
        }
    }

    private Order mapOrderRow(ResultSet rs) throws SQLException {
        Order order = new Order();
        order.setId(rs.getInt("id"));
        order.setUserId(rs.getInt("user_id"));
        order.setCustomerName(rs.getString("customer_name"));
        order.setCustomerEmail(rs.getString("customer_email"));
        order.setSubtotalAmount(rs.getDouble("subtotal_amount"));
        order.setShippingFee(rs.getDouble("shipping_fee"));
        order.setTotalAmount(rs.getDouble("total_amount"));
        order.setShippingAddressTitle(rs.getString("shipping_address_title"));
        order.setShippingAddress(rs.getString("shipping_address"));
        order.setOrderNote(rs.getString("order_note"));
        order.setPaymentMethod(rs.getString("payment_method"));
        order.setPaymentRef(rs.getString("payment_ref"));
        order.setStatus(OrderStatus.fromString(rs.getString("status")));
        order.setCreatedAt(rs.getString("created_at"));
        return order;
    }

    private OrderItem mapOrderItemRow(ResultSet rs) throws SQLException {
        OrderItem item = new OrderItem();
        item.setId(rs.getInt("id"));
        item.setOrderId(rs.getInt("order_id"));
        item.setVariantId(rs.getInt("variant_id"));
        item.setProductName(rs.getString("product_name"));
        item.setVariantName(rs.getString("variant_name"));
        item.setQuantity(rs.getInt("quantity"));
        item.setUnitPrice(rs.getDouble("unit_price"));
        item.setBundleName(rs.getString("bundle_name"));
        return item;
    }

    private void validateOrderAndItems(Order order, List<OrderItem> items) {
        if (order == null) {
            throw new IllegalArgumentException("Sipariş bilgisi boş olamaz.");
        }
        if (order.getUserId() <= 0) {
            throw new IllegalArgumentException("Sipariş için geçerli bir kullanıcı kimliği gereklidir.");
        }
        if (items == null || items.isEmpty()) {
            throw new IllegalArgumentException("Sipariş oluşturmak için en az bir ürün kalemi gereklidir.");
        }
        if (order.getShippingAddress() == null || order.getShippingAddress().trim().isEmpty()) {
            throw new IllegalArgumentException("Teslimat adresi boş bırakılamaz.");
        }
        String pm = order.getPaymentMethod() != null
                ? order.getPaymentMethod().trim().toUpperCase(Locale.ROOT)
                : "";
        if (!"KART".equals(pm) && !"IBAN".equals(pm)) {
            throw new IllegalArgumentException("Ödeme yöntemi yalnızca KART veya IBAN olabilir.");
        }
        if (order.getSubtotalAmount() < 0 || order.getShippingFee() < 0 || order.getTotalAmount() < 0) {
            throw new IllegalArgumentException("Sipariş tutarları negatif olamaz.");
        }
        for (OrderItem item : items) {
            if (item == null || item.getVariantId() <= 0) {
                throw new IllegalArgumentException("Sipariş kaleminde geçersiz ürün varyantı bulunuyor.");
            }
            if (item.getQuantity() <= 0) {
                throw new IllegalArgumentException("Sipariş kalemi adedi 0'dan büyük olmalıdır.");
            }
            if (item.getUnitPrice() < 0) {
                throw new IllegalArgumentException("Sipariş kalemi birim fiyatı negatif olamaz.");
            }
            if (item.getProductName() == null || item.getProductName().trim().isEmpty()) {
                throw new IllegalArgumentException("Sipariş kalemi ürün adı boş olamaz.");
            }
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
