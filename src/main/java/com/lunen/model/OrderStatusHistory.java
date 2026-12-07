package com.lunen.model;

public class OrderStatusHistory {

    private int id;
    private int orderId;
    private String oldStatus;
    private String newStatus;
    private int changedByUserId;
    private String changedByName; // Zaman çizelgesi / denetim ekranı için yardımcı alan
    private String changedAt;

    public OrderStatusHistory() {
    }

    public OrderStatusHistory(int orderId, String oldStatus, String newStatus, int changedByUserId) {
        this.orderId = orderId;
        this.oldStatus = oldStatus;
        this.newStatus = newStatus;
        this.changedByUserId = changedByUserId;
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public int getOrderId() { return orderId; }
    public void setOrderId(int orderId) { this.orderId = orderId; }

    public String getOldStatus() { return oldStatus; }
    public void setOldStatus(String oldStatus) { this.oldStatus = oldStatus; }

    public String getNewStatus() { return newStatus; }
    public void setNewStatus(String newStatus) { this.newStatus = newStatus; }

    public int getChangedByUserId() { return changedByUserId; }
    public void setChangedByUserId(int changedByUserId) { this.changedByUserId = changedByUserId; }

    public String getChangedByName() { return changedByName; }
    public void setChangedByName(String changedByName) { this.changedByName = changedByName; }

    public String getChangedAt() { return changedAt; }
    public void setChangedAt(String changedAt) { this.changedAt = changedAt; }
}