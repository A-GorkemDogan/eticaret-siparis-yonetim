package com.lunen.model;

public class Notification {

    public static final String TYPE_CUSTOMER = "CUSTOMER";
    public static final String TYPE_STOCK_ALERT = "STOCK_ALERT";
    public static final String TYPE_ADDRESS_CHANGE = "ADDRESS_CHANGE";

    private int id;
    private int orderId;
    private Integer userId; // STOCK_ALERT ve ADDRESS_CHANGE kayıtlarında null olabilir
    private String type;    // CUSTOMER, STOCK_ALERT veya ADDRESS_CHANGE
    private String message;
    private String createdAt;

    public Notification() {
    }

    public Notification(int orderId, Integer userId, String type, String message) {
        this.orderId = orderId;
        this.userId = userId;
        this.type = type;
        this.message = message;
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public int getOrderId() { return orderId; }
    public void setOrderId(int orderId) { this.orderId = orderId; }

    public Integer getUserId() { return userId; }
    public void setUserId(Integer userId) { this.userId = userId; }

    public String getType() { return type; }
    public void setType(String type) { this.type = type; }

    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }

    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
}