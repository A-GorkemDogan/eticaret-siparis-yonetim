package com.lunen.model;

public class Product {

    private int id;
    private int categoryId;
    private String categoryName; // Listeleme ekranları için yardımcı alan
    private String name;
    private String description;
    private String imagePath;
    private boolean active = true;
    private String pcPartType;   // NULL veya CPU, GPU, MOTHERBOARD, RAM, SSD, CASE_PSU
    private double minPrice;     // Vitrin kartında başlangıç fiyatı göstermek için yardımcı alan

    public Product() {
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public int getCategoryId() { return categoryId; }
    public void setCategoryId(int categoryId) { this.categoryId = categoryId; }

    public String getCategoryName() { return categoryName; }
    public void setCategoryName(String categoryName) { this.categoryName = categoryName; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public String getImagePath() { return imagePath; }
    public void setImagePath(String imagePath) { this.imagePath = imagePath; }

    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }

    public String getPcPartType() { return pcPartType; }
    public void setPcPartType(String pcPartType) { this.pcPartType = pcPartType; }

    public double getMinPrice() { return minPrice; }
    public void setMinPrice(double minPrice) { this.minPrice = minPrice; }

    @Override
    public String toString() {
        return name != null ? name : "";
    }
}