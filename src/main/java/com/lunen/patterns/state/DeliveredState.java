package com.lunen.patterns.state;

import com.lunen.model.Order;
import com.lunen.model.OrderStatus;

import java.util.List;

public class DeliveredState implements OrderState {

    @Override
    public OrderStatus getStatus() {
        return OrderStatus.DELIVERED;
    }

    @Override
    public void next(Order order) {
        throw new IllegalStateException("Teslim edilmiş bir sipariş bir sonraki duruma geçirilemez.");
    }

    @Override
    public void cancel(Order order, boolean isAdmin) {
        throw new IllegalStateException("Teslim edilmiş bir sipariş iptal edilemez.");
    }

    @Override
    public List<OrderStatus> getAllowedNextStatuses(boolean isAdmin) {
        return List.of();
    }
}