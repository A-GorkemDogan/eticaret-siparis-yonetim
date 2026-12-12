package com.lunen.patterns.state;

import com.lunen.model.Order;
import com.lunen.model.OrderStatus;

import java.util.List;

public class ApprovedState implements OrderState {

    @Override
    public OrderStatus getStatus() {
        return OrderStatus.APPROVED;
    }

    @Override
    public void next(Order order) {
        if (order == null) {
            throw new IllegalArgumentException("Sipariş bilgisi boş olamaz.");
        }
        order.setStatus(OrderStatus.PREPARING);
    }

    @Override
    public void cancel(Order order, boolean isAdmin) {
        if (order == null) {
            throw new IllegalArgumentException("Sipariş bilgisi boş olamaz.");
        }
        // Onaylandı aşamasındaki siparişi hem müşteri hem yetkili iptal edebilir
        order.setStatus(OrderStatus.CANCELLED);
    }

    @Override
    public List<OrderStatus> getAllowedNextStatuses(boolean isAdmin) {
        if (isAdmin) {
            return List.of(OrderStatus.PREPARING, OrderStatus.CANCELLED);
        }
        return List.of(OrderStatus.CANCELLED);
    }
}