package com.lunen.patterns.observer;

import com.lunen.model.Order;
import com.lunen.model.OrderItem;
import com.lunen.model.OrderStatus;

import java.util.List;

/**
 * Observer Tasarım Deseni:
 * Sipariş oluşturma, durum değişikliği ve iptal olaylarını dinleyen gözlemcilerin ortak sözleşmesi.
 */
public interface OrderObserver {

    void update(Order order,
                List<OrderItem> items,
                OrderStatus oldStatus,
                OrderStatus newStatus,
                int actorUserId,
                String eventType);
}