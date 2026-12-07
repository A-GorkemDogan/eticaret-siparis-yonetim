package com.lunen.model;

import java.util.LinkedHashMap;
import java.util.Map;

public class ProductVariant {

    private int id;
    private int productId;
    private String productName; // PC Toplama ve sepet ekranları için yardımcı alan
    private String displayName = "Standart";
    private double price;
    private int stock;
    private String imagePath;
    private boolean active = true;
    private Map<String, String> options = new LinkedHashMap<>(); // Ör: {"Renk": "Siyah - Gri", "Switch": "TTC Optical"}

    public ProductVariant() {
    }

    public boolean isLowStock() {
        return stock > 0 && stock < 10;
    }

    public boolean isOutOfStock() {
        return stock <= 0;
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public int getProductId() { return productId; }
    public void setProductId(int productId) { this.productId = productId; }

    public String getProductName() { return productName; }
    public void setProductName(String productName) { this.productName = productName; }

    public String getDisplayName() { return displayName; }
    public void setDisplayName(String displayName) { this.displayName = displayName; }

    public double getPrice() { return price; }
    public void setPrice(double price) { this.price = price; }

    public int getStock() { return stock; }
    public void setStock(int stock) { this.stock = stock; }

    public String getImagePath() { return imagePath; }
    public void setImagePath(String imagePath) { this.imagePath = imagePath; }

    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }

    public Map<String, String> getOptions() { return options; }
    public void setOptions(Map<String, String> options) {
        this.options = options != null ? options : new LinkedHashMap<>();
    }

    @Override
    public String toString() {
        if (productName != null && !productName.isBlank()) {
            return productName + " (" + displayName + ")";
        }
        return displayName;
    }
}