package com.lunen.model;

public class Product {

    private int id;
    private int categoryId;
    private String categoryName;
    private String brand = "LUNEN";
    private String name;
    private String description;
    private String imagePath;
    private boolean active = true;
    private String pcPartType;
    private String createdAt;
    private Integer createdBy; 

    // Vitrin ve detay ekranı için JOIN ile hesaplanan yardımcı alanlar
    private double minPrice;
    private double averageRating;
    private int reviewCount;

    public Product() {
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public int getCategoryId() { return categoryId; }
    public void setCategoryId(int categoryId) { this.categoryId = categoryId; }

    public String getCategoryName() { return categoryName; }
    public void setCategoryName(String categoryName) { this.categoryName = categoryName; }

    public String getBrand() { return brand; }
    public void setBrand(String brand) { this.brand = brand; }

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

    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }

    public double getMinPrice() { return minPrice; }
    public void setMinPrice(double minPrice) { this.minPrice = minPrice; }

    public double getAverageRating() { return averageRating; }
    public void setAverageRating(double averageRating) { this.averageRating = averageRating; }

    public int getReviewCount() { return reviewCount; }
    public void setReviewCount(int reviewCount) { this.reviewCount = reviewCount; }

    public Integer getCreatedBy() { return createdBy; }
    public void setCreatedBy(Integer createdBy) { this.createdBy = createdBy; }

    @Override
    public String toString() {
        return name != null ? name : "";
    }
}