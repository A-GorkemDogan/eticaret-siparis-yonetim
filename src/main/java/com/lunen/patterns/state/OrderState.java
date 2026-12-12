package com.lunen.patterns.state;

import com.lunen.model.Order;
import com.lunen.model.OrderStatus;

import java.util.List;

/**
 * State Tasarım Deseni:
 * Her sipariş durumunun kendi geçiş ve iptal kurallarını kapsüllemesini sağlar.
 */
public interface OrderState {

    OrderStatus getStatus();

    void next(Order order);

    void cancel(Order order, boolean isAdmin);

    List<OrderStatus> getAllowedNextStatuses(boolean isAdmin);
}