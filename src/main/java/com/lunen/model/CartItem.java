package com.lunen.model;

public class CartItem {

    private int id;
    private int userId;
    private int variantId;
    private int quantity;
    private String bundleName; // Normal üründe null, toplama PC'de ör. "Özel PC #1"
    private int productId;

    // Sepet görünümü için JOIN ile dolacak yardımcı alanlar
    private String productName;
    private String variantName;
    private double unitPrice;
    private int availableStock;
    private String imagePath;
    private String pcPartType;

    public CartItem() {
    }

    public double getLineTotal() {
        return unitPrice * quantity;
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public int getUserId() { return userId; }
    public void setUserId(int userId) { this.userId = userId; }

    public int getVariantId() { return variantId; }
    public void setVariantId(int variantId) { this.variantId = variantId; }

    public int getQuantity() { return quantity; }
    public void setQuantity(int quantity) { this.quantity = quantity; }

    public String getBundleName() { return bundleName; }
    public void setBundleName(String bundleName) { this.bundleName = bundleName; }

    public String getProductName() { return productName; }
    public void setProductName(String productName) { this.productName = productName; }

    public String getVariantName() { return variantName; }
    public void setVariantName(String variantName) { this.variantName = variantName; }

    public double getUnitPrice() { return unitPrice; }
    public void setUnitPrice(double unitPrice) { this.unitPrice = unitPrice; }

    public int getAvailableStock() { return availableStock; }
    public void setAvailableStock(int availableStock) { this.availableStock = availableStock; }

    public String getImagePath() { return imagePath; }
    public void setImagePath(String imagePath) { this.imagePath = imagePath; }

    public int getProductId() { return productId; }
    public void setProductId(int productId) { this.productId = productId; }

    public String getPcPartType() { return pcPartType; }
    public void setPcPartType(String pcPartType) { this.pcPartType = pcPartType; }
}