package com.lunen.model;

public class ProductSpec {

    private int id;
    private int productId;
    private String specKey;
    private String specValue;
    private int displayOrder;

    public ProductSpec() {
    }

    public ProductSpec(String specKey, String specValue, int displayOrder) {
        this(0, 0, specKey, specValue, displayOrder);
    }

    public ProductSpec(int id, int productId, String specKey, String specValue, int displayOrder) {
        this.id = id;
        this.productId = productId;
        this.specKey = specKey;
        this.specValue = specValue;
        this.displayOrder = displayOrder;
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public int getProductId() { return productId; }
    public void setProductId(int productId) { this.productId = productId; }

    public String getSpecKey() { return specKey; }
    public void setSpecKey(String specKey) { this.specKey = specKey; }

    public String getSpecValue() { return specValue; }
    public void setSpecValue(String specValue) { this.specValue = specValue; }

    public int getDisplayOrder() { return displayOrder; }
    public void setDisplayOrder(int displayOrder) { this.displayOrder = displayOrder; }
}
