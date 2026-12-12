package com.lunen.patterns.state;

import com.lunen.model.Order;
import com.lunen.model.OrderStatus;

import java.util.List;

public class ShippedState implements OrderState {

    @Override
    public OrderStatus getStatus() {
        return OrderStatus.SHIPPED;
    }

    @Override
    public void next(Order order) {
        if (order == null) {
            throw new IllegalArgumentException("Sipariş bilgisi boş olamaz.");
        }
        order.setStatus(OrderStatus.DELIVERED);
    }

    @Override
    public void cancel(Order order, boolean isAdmin) {
        throw new IllegalStateException("Kargoya verilmiş bir sipariş iptal edilemez.");
    }

    @Override
    public List<OrderStatus> getAllowedNextStatuses(boolean isAdmin) {
        if (isAdmin) {
            return List.of(OrderStatus.DELIVERED);
        }
        return List.of();
    }
}