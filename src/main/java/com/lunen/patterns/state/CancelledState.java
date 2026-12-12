package com.lunen.patterns.state;

import com.lunen.model.Order;
import com.lunen.model.OrderStatus;

import java.util.List;

public class CancelledState implements OrderState {

    @Override
    public OrderStatus getStatus() {
        return OrderStatus.CANCELLED;
    }

    @Override
    public void next(Order order) {
        throw new IllegalStateException("İptal edilmiş bir sipariş ilerletilemez.");
    }

    @Override
    public void cancel(Order order, boolean isAdmin) {
        throw new IllegalStateException("Bu sipariş zaten iptal edilmiş.");
    }

    @Override
    public List<OrderStatus> getAllowedNextStatuses(boolean isAdmin) {
        return List.of();
    }
}