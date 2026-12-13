package com.lunen.model;

import java.util.LinkedHashMap;
import java.util.Map;

public class ProductImage {

    private int id;
    private int productId;
    private Integer optionValueId; // Tekil seçenek değerine bağlı eski kayıtlar için
    private Integer variantId;     // Çoklu ana seçenek / varyant kombinasyonuna bağlı görseller için
    private String optionName;
    private String optionValueName;
    private String variantDisplayName;
    private Map<String, String> visualOptionValues = new LinkedHashMap<>();
    private String imagePath;
    private int displayOrder;

    public ProductImage() {
    }

    public ProductImage(String imagePath, int displayOrder) {
        this(0, 0, null, null, imagePath, displayOrder);
    }

    public ProductImage(Integer optionValueId, String imagePath, int displayOrder) {
        this(0, 0, optionValueId, null, imagePath, displayOrder);
    }

    public ProductImage(int id, int productId, Integer optionValueId, String imagePath, int displayOrder) {
        this(id, productId, optionValueId, null, imagePath, displayOrder);
    }

    public ProductImage(int id, int productId, Integer optionValueId, Integer variantId,
                        String imagePath, int displayOrder) {
        this.id = id;
        this.productId = productId;
        this.optionValueId = optionValueId;
        this.variantId = variantId;
        this.imagePath = imagePath;
        this.displayOrder = displayOrder;
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public int getProductId() { return productId; }
    public void setProductId(int productId) { this.productId = productId; }

    public Integer getOptionValueId() { return optionValueId; }
    public void setOptionValueId(Integer optionValueId) { this.optionValueId = optionValueId; }

    public Integer getVariantId() { return variantId; }
    public void setVariantId(Integer variantId) { this.variantId = variantId; }

    public String getOptionName() { return optionName; }
    public void setOptionName(String optionName) { this.optionName = optionName; }

    public String getOptionValueName() { return optionValueName; }
    public void setOptionValueName(String optionValueName) { this.optionValueName = optionValueName; }

    public String getVariantDisplayName() { return variantDisplayName; }
    public void setVariantDisplayName(String variantDisplayName) { this.variantDisplayName = variantDisplayName; }

    public Map<String, String> getVisualOptionValues() { return visualOptionValues; }
    public void setVisualOptionValues(Map<String, String> visualOptionValues) {
        this.visualOptionValues = visualOptionValues != null
                ? new LinkedHashMap<>(visualOptionValues)
                : new LinkedHashMap<>();
    }

    public String getImagePath() { return imagePath; }
    public void setImagePath(String imagePath) { this.imagePath = imagePath; }

    public int getDisplayOrder() { return displayOrder; }
    public void setDisplayOrder(int displayOrder) { this.displayOrder = displayOrder; }
}