package com.lunen.patterns.observer;

import com.lunen.dao.OrderDAO;
import com.lunen.model.Order;
import com.lunen.model.OrderItem;
import com.lunen.model.OrderStatus;
import com.lunen.model.OrderStatusHistory;

import java.util.List;

/**
 * Her sipariş durum geçişini kim ve ne zaman yaptı bilgisiyle order_status_history tablosuna kaydeder.
 */
public class AuditLogObserver implements OrderObserver {

    private final OrderDAO orderDAO;

    public AuditLogObserver() {
        this(new OrderDAO());
    }

    public AuditLogObserver(OrderDAO orderDAO) {
        this.orderDAO = orderDAO;
    }

    @Override
    public void update(Order order,
                       List<OrderItem> items,
                       OrderStatus oldStatus,
                       OrderStatus newStatus,
                       int actorUserId,
                       String eventType) {
        if (order == null || newStatus == null) {
            return;
        }

        int effectiveActorId = actorUserId > 0 ? actorUserId : order.getUserId();
        String oldStatusName = oldStatus != null ? oldStatus.name() : null;

        OrderStatusHistory history = new OrderStatusHistory(
                order.getId(),
                oldStatusName,
                newStatus.name(),
                effectiveActorId
        );
        orderDAO.addStatusHistory(history);
    }
}