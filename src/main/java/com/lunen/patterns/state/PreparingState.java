package com.lunen.patterns.state;

import com.lunen.model.Order;
import com.lunen.model.OrderStatus;

import java.util.List;

public class PreparingState implements OrderState {

    @Override
    public OrderStatus getStatus() {
        return OrderStatus.PREPARING;
    }

    @Override
    public void next(Order order) {
        if (order == null) {
            throw new IllegalArgumentException("Sipariş bilgisi boş olamaz.");
        }
        order.setStatus(OrderStatus.SHIPPED);
    }

    @Override
    public void cancel(Order order, boolean isAdmin) {
        if (order == null) {
            throw new IllegalArgumentException("Sipariş bilgisi boş olamaz.");
        }
        if (!isAdmin) {
            throw new IllegalStateException("Hazırlanmakta olan bir sipariş müşteri tarafından iptal edilemez.");
        }
        order.setStatus(OrderStatus.CANCELLED);
    }

    @Override
    public List<OrderStatus> getAllowedNextStatuses(boolean isAdmin) {
        if (isAdmin) {
            return List.of(OrderStatus.SHIPPED, OrderStatus.CANCELLED);
        }
        return List.of();
    }
}