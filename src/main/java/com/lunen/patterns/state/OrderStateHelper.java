package com.lunen.patterns.state;

import com.lunen.model.Order;
import com.lunen.model.OrderStatus;

import java.util.EnumMap;
import java.util.Map;

/**
 * Veritabanından gelen OrderStatus enum değerini karşılık gelen polimorfik OrderState nesnesine çevirir.
 */
public final class OrderStateHelper {

    private static final Map<OrderStatus, OrderState> STATE_MAP = new EnumMap<>(OrderStatus.class);

    static {
        STATE_MAP.put(OrderStatus.CREATED, new CreatedState());
        STATE_MAP.put(OrderStatus.APPROVED, new ApprovedState());
        STATE_MAP.put(OrderStatus.PREPARING, new PreparingState());
        STATE_MAP.put(OrderStatus.SHIPPED, new ShippedState());
        STATE_MAP.put(OrderStatus.DELIVERED, new DeliveredState());
        STATE_MAP.put(OrderStatus.CANCELLED, new CancelledState());
    }

    private OrderStateHelper() {
    }

    public static OrderState fromStatus(OrderStatus status) {
        if (status == null) {
            throw new IllegalArgumentException("Sipariş durumu boş olamaz.");
        }
        OrderState state = STATE_MAP.get(status);
        if (state == null) {
            throw new IllegalArgumentException("Desteklenmeyen sipariş durumu: " + status);
        }
        return state;
    }

    public static OrderState fromOrder(Order order) {
        if (order == null) {
            throw new IllegalArgumentException("Sipariş bilgisi boş olamaz.");
        }
        return fromStatus(order.getStatus());
    }
}