package com.lunen.patterns.observer;

import com.lunen.dao.NotificationDAO;
import com.lunen.dao.OrderDAO;
import com.lunen.dao.ProductDAO;
import com.lunen.model.Notification;
import com.lunen.model.Order;
import com.lunen.model.OrderItem;
import com.lunen.model.OrderStatus;
import com.lunen.model.ProductVariant;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Sipariş oluşturulduğunda stok düşer ve kritik stok (<10) uyarısı üretir;
 * sipariş iptal edildiğinde ise stokları geri yükler.
 */
public class StockObserver implements OrderObserver {

    private static final int LOW_STOCK_THRESHOLD = 10;

    private final ProductDAO productDAO;
    private final NotificationDAO notificationDAO;
    private final OrderDAO orderDAO;

    public StockObserver() {
        this(new ProductDAO(), new NotificationDAO(), new OrderDAO());
    }

    public StockObserver(ProductDAO productDAO, NotificationDAO notificationDAO, OrderDAO orderDAO) {
        this.productDAO = productDAO;
        this.notificationDAO = notificationDAO;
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

        List<OrderItem> effectiveItems = resolveItems(order, items);
        if (effectiveItems.isEmpty()) {
            return;
        }

        boolean isCreatedEvent = newStatus == OrderStatus.CREATED
                && (oldStatus == null || OrderSubject.EVENT_ORDER_CREATED.equalsIgnoreCase(eventType));
        boolean isCancelledEvent = newStatus == OrderStatus.CANCELLED
                && oldStatus != OrderStatus.CANCELLED;

        if (isCreatedEvent) {
            handleStockDeduction(order, effectiveItems);
        } else if (isCancelledEvent) {
            handleStockRestore(effectiveItems);
        }
    }

    private void handleStockDeduction(Order order, List<OrderItem> items) {
        Set<Integer> alertedVariantIds = new HashSet<>();

        for (OrderItem item : items) {
            productDAO.changeVariantStock(item.getVariantId(), -item.getQuantity());

            if (alertedVariantIds.contains(item.getVariantId())) {
                continue;
            }

            ProductVariant updatedVariant = productDAO.getVariantById(item.getVariantId());
            if (updatedVariant != null && updatedVariant.getStock() < LOW_STOCK_THRESHOLD) {
                String label = buildVariantLabel(updatedVariant, item);
                String alertMessage = updatedVariant.getStock() == 0
                        ? "STOK TÜKENDİ: " + label + " için kalan stok 0 (Sipariş #" + order.getId() + ")."
                        : "KRİTİK STOK: " + label + " için kalan stok " + updatedVariant.getStock()
                        + " adet (Sipariş #" + order.getId() + ").";

                Notification alert = new Notification(order.getId(), null, "STOCK_ALERT", alertMessage);
                notificationDAO.addNotification(alert);
                alertedVariantIds.add(item.getVariantId());
            }
        }
    }

    private void handleStockRestore(List<OrderItem> items) {
        for (OrderItem item : items) {
            productDAO.changeVariantStock(item.getVariantId(), item.getQuantity());
        }
    }

    private List<OrderItem> resolveItems(Order order, List<OrderItem> items) {
        if (items != null && !items.isEmpty()) {
            return items;
        }
        if (order.getItems() != null && !order.getItems().isEmpty()) {
            return order.getItems();
        }
        return orderDAO.getOrderItems(order.getId());
    }

    private String buildVariantLabel(ProductVariant variant, OrderItem item) {
        String productName = variant.getProductName() != null ? variant.getProductName() : item.getProductName();
        String variantName = variant.getDisplayName() != null ? variant.getDisplayName() : item.getVariantName();
        return productName + " (" + variantName + ")";
    }
}