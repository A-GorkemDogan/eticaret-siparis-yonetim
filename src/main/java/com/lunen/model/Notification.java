package com.lunen.model;

public class Notification {

    private int id;
    private int orderId;
    private Integer userId; // STOCK_ALERT kayıtlarında null olabilir
    private String type;    // CUSTOMER veya STOCK_ALERT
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