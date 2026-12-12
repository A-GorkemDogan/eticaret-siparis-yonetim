package com.lunen.patterns.observer;

import com.lunen.dao.NotificationDAO;
import com.lunen.model.Notification;
import com.lunen.model.Order;
import com.lunen.model.OrderItem;
import com.lunen.model.OrderStatus;

import java.util.List;

/**
 * Sipariş oluşturulduğunda veya durumu değiştiğinde müşteriye bildirim kaydı oluşturur.
 */
public class NotificationObserver implements OrderObserver {

    private final NotificationDAO notificationDAO;

    public NotificationObserver() {
        this(new NotificationDAO());
    }

    public NotificationObserver(NotificationDAO notificationDAO) {
        this.notificationDAO = notificationDAO;
    }

    @Override
    public void update(Order order,
                       List<OrderItem> items,
                       OrderStatus oldStatus,
                       OrderStatus newStatus,
                       int actorUserId,
                       String eventType) {
        if (order == null || newStatus == null || order.getUserId() <= 0) {
            return;
        }

        String message = buildCustomerMessage(order, oldStatus, newStatus);
        Notification notification = new Notification(order.getId(), order.getUserId(), "CUSTOMER", message);
        notificationDAO.addNotification(notification);
    }

    private String buildCustomerMessage(Order order, OrderStatus oldStatus, OrderStatus newStatus) {
        if (oldStatus == null && newStatus == OrderStatus.CREATED) {
            return "Sipariş #" + order.getId() + " oluşturuldu. Toplam tutar: "
                    + String.format("%.2f TL", order.getTotalAmount()) + ".";
        }
        if (newStatus == OrderStatus.CANCELLED) {
            return "Sipariş #" + order.getId() + " iptal edildi. Ürün stokları güncellendi.";
        }
        if (oldStatus != null) {
            return "Sipariş #" + order.getId() + " durumu '"
                    + oldStatus.getDisplayName() + "' aşamasından '"
                    + newStatus.getDisplayName() + "' aşamasına güncellendi.";
        }
        return "Sipariş #" + order.getId() + " durumu '" + newStatus.getDisplayName() + "' olarak güncellendi.";
    }
}