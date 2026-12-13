package com.lunen.model;

public class ProductDescriptionBlock {

    public static final String LAYOUT_FULL_BANNER = "FULL_BANNER";
    public static final String LAYOUT_GRID_CARD = "GRID_CARD";
    public static final String LAYOUT_TEXT_ONLY = "TEXT_ONLY";

    private int id;
    private int productId;
    private String layoutType = LAYOUT_GRID_CARD;
    private String title;
    private String bodyText;
    private String imagePath;
    private int displayOrder;

    public ProductDescriptionBlock() {
    }

    public ProductDescriptionBlock(String layoutType, String title, String bodyText,
                                   String imagePath, int displayOrder) {
        this(0, 0, layoutType, title, bodyText, imagePath, displayOrder);
    }

    public ProductDescriptionBlock(int id, int productId, String layoutType, String title,
                                   String bodyText, String imagePath, int displayOrder) {
        this.id = id;
        this.productId = productId;
        this.layoutType = (layoutType != null && !layoutType.isBlank()) ? layoutType.trim() : LAYOUT_GRID_CARD;
        this.title = title;
        this.bodyText = bodyText;
        this.imagePath = imagePath;
        this.displayOrder = displayOrder;
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public int getProductId() { return productId; }
    public void setProductId(int productId) { this.productId = productId; }

    public String getLayoutType() { return layoutType; }
    public void setLayoutType(String layoutType) {
        this.layoutType = (layoutType != null && !layoutType.isBlank()) ? layoutType.trim() : LAYOUT_GRID_CARD;
    }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getBodyText() { return bodyText; }
    public void setBodyText(String bodyText) { this.bodyText = bodyText; }

    public String getImagePath() { return imagePath; }
    public void setImagePath(String imagePath) { this.imagePath = imagePath; }

    public int getDisplayOrder() { return displayOrder; }
    public void setDisplayOrder(int displayOrder) { this.displayOrder = displayOrder; }
}
