package com.lunen.model;

public enum OrderStatus {
    CREATED("Oluşturuldu"),
    APPROVED("Onaylandı"),
    PREPARING("Hazırlanıyor"),
    SHIPPED("Kargoya Verildi"),
    DELIVERED("Teslim Edildi"),
    CANCELLED("İptal Edildi");

    private final String displayName;

    OrderStatus(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }

    public static OrderStatus fromString(String value) {
        if (value == null || value.isBlank()) {
            return CREATED;
        }
        return OrderStatus.valueOf(value.trim().toUpperCase());
    }

    @Override
    public String toString() {
        return displayName;
    }
}