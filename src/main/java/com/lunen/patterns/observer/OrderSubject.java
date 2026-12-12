package com.lunen.patterns.observer;

import com.lunen.model.Order;
import com.lunen.model.OrderItem;
import com.lunen.model.OrderStatus;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Gözlemcileri (OrderObserver) yöneten ve sipariş olaylarında hepsini bilgilendiren Subject sınıfı.
 */
public class OrderSubject {

    public static final String EVENT_ORDER_CREATED = "ORDER_CREATED";
    public static final String EVENT_STATUS_CHANGED = "STATUS_CHANGED";
    public static final String EVENT_ORDER_CANCELLED = "ORDER_CANCELLED";

    private final List<OrderObserver> observers = new ArrayList<>();

    public OrderSubject() {
    }

    /**
     * Projenin 3 standart gözlemcisi eklenmiş hazır bir OrderSubject döndürür.
     * Sıralama bilinçlidir: önce stok güncellenir, ardından denetim izi ve müşteri bildirimi yazılır.
     */
    public static OrderSubject createDefault() {
        OrderSubject subject = new OrderSubject();
        subject.addObserver(new StockObserver());
        subject.addObserver(new AuditLogObserver());
        subject.addObserver(new NotificationObserver());
        return subject;
    }

    public void addObserver(OrderObserver observer) {
        if (observer != null && !observers.contains(observer)) {
            observers.add(observer);
        }
    }

    public void removeObserver(OrderObserver observer) {
        observers.remove(observer);
    }

    public List<OrderObserver> getObservers() {
        return Collections.unmodifiableList(observers);
    }

    public void notifyObservers(Order order,
                                List<OrderItem> items,
                                OrderStatus oldStatus,
                                OrderStatus newStatus,
                                int actorUserId,
                                String eventType) {
        for (OrderObserver observer : new ArrayList<>(observers)) {
            observer.update(order, items, oldStatus, newStatus, actorUserId, eventType);
        }
    }
}