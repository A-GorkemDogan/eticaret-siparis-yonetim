package com.lunen.model;

import java.util.ArrayList;
import java.util.List;

public class Order {

    public static final double FREE_SHIPPING_THRESHOLD = 1500.0;
    public static final double STANDARD_SHIPPING_FEE = 79.90;

    private int id;
    private int userId;
    private String customerName;
    private String customerEmail;
    private double subtotalAmount;
    private double shippingFee;
    private double totalAmount;
    private String shippingAddressTitle;
    private String shippingAddress;
    private String orderNote;
    private String paymentMethod; // KART veya IBAN
    private String paymentRef;
    private OrderStatus status = OrderStatus.CREATED;
    private String createdAt;
    private List<OrderItem> items = new ArrayList<>();

    public Order() {
    }

    public static double calculateShippingFee(double subtotal) {
        if (subtotal <= 0 || subtotal >= FREE_SHIPPING_THRESHOLD) {
            return 0.0;
        }
        return STANDARD_SHIPPING_FEE;
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public int getUserId() { return userId; }
    public void setUserId(int userId) { this.userId = userId; }

    public String getCustomerName() { return customerName; }
    public void setCustomerName(String customerName) { this.customerName = customerName; }

    public String getCustomerEmail() { return customerEmail; }
    public void setCustomerEmail(String customerEmail) { this.customerEmail = customerEmail; }

    public double getSubtotalAmount() { return subtotalAmount; }
    public void setSubtotalAmount(double subtotalAmount) { this.subtotalAmount = subtotalAmount; }

    public double getShippingFee() { return shippingFee; }
    public void setShippingFee(double shippingFee) { this.shippingFee = shippingFee; }

    public double getTotalAmount() { return totalAmount; }
    public void setTotalAmount(double totalAmount) { this.totalAmount = totalAmount; }

    public String getShippingAddressTitle() { return shippingAddressTitle; }
    public void setShippingAddressTitle(String shippingAddressTitle) { this.shippingAddressTitle = shippingAddressTitle; }

    public String getShippingAddress() { return shippingAddress; }
    public void setShippingAddress(String shippingAddress) { this.shippingAddress = shippingAddress; }

    public String getOrderNote() { return orderNote; }
    public void setOrderNote(String orderNote) { this.orderNote = orderNote; }

    public String getPaymentMethod() { return paymentMethod; }
    public void setPaymentMethod(String paymentMethod) { this.paymentMethod = paymentMethod; }

    public String getPaymentRef() { return paymentRef; }
    public void setPaymentRef(String paymentRef) { this.paymentRef = paymentRef; }

    public OrderStatus getStatus() { return status; }
    public void setStatus(OrderStatus status) { this.status = status; }

    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }

    public List<OrderItem> getItems() { return items; }
    public void setItems(List<OrderItem> items) {
        this.items = items != null ? items : new ArrayList<>();
    }
}