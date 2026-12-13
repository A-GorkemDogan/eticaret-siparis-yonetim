package com.lunen.model;

import java.util.ArrayList;
import java.util.List;

public class ProductOption {

    private int id;
    private int productId;
    private String optionName;
    private boolean primary;
    private List<ProductOptionValue> values = new ArrayList<>();

    public ProductOption() {
    }

    public ProductOption(int id, int productId, String optionName) {
        this(id, productId, optionName, false);
    }

    public ProductOption(int id, int productId, String optionName, boolean primary) {
        this.id = id;
        this.productId = productId;
        this.optionName = optionName;
        this.primary = primary;
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public int getProductId() { return productId; }
    public void setProductId(int productId) { this.productId = productId; }

    public String getOptionName() { return optionName; }
    public void setOptionName(String optionName) { this.optionName = optionName; }

    public boolean isPrimary() { return primary; }
    public void setPrimary(boolean primary) { this.primary = primary; }

    public List<ProductOptionValue> getValues() { return values; }
    public void setValues(List<ProductOptionValue> values) {
        this.values = values != null ? values : new ArrayList<>();
    }

    @Override
    public String toString() {
        return optionName != null ? optionName : "";
    }
}