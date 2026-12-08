package com.lunen.model;

/**
 * Ana sayfa hero alanındaki duyuru ve kampanya banner'larını temsil eden model (banners tablosu).
 */
public class Banner {

    public static final String TARGET_NONE = "NONE";
    public static final String TARGET_PC_BUILDER = "PC_BUILDER";
    public static final String TARGET_CATEGORY = "CATEGORY";
    public static final String TARGET_PRODUCT = "PRODUCT";

    private int id;
    private String title;
    private String subtitle;
    private String imagePath;
    private String targetType = TARGET_NONE;
    private Integer targetId;
    private int displayOrder;
    private boolean active = true;
    private Integer createdBy;
    private String createdByName; // JOIN users üzerinden denetim izi gösterimi
    private String createdAt;

    public Banner() {
    }

    public Banner(int id, String title, String subtitle, String imagePath,
                  String targetType, Integer targetId, int displayOrder,
                  boolean active, Integer createdBy, String createdAt) {
        this.id = id;
        this.title = title;
        this.subtitle = subtitle;
        this.imagePath = imagePath;
        this.targetType = targetType != null ? targetType : TARGET_NONE;
        this.targetId = targetId;
        this.displayOrder = displayOrder;
        this.active = active;
        this.createdBy = createdBy;
        this.createdAt = createdAt;
    }

    public String getTargetTypeDisplayName() {
        return displayNameForTargetType(targetType);
    }

    public static String displayNameForTargetType(String type) {
        if (type == null) {
            return "Yönlendirme Yok";
        }
        return switch (type) {
            case TARGET_PC_BUILDER -> "Kendi PC'ni Topla";
            case TARGET_PRODUCT -> "Ürün Detayı";
            case TARGET_CATEGORY -> "Kategori Sayfası";
            default -> "Yönlendirme Yok";
        };
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getSubtitle() { return subtitle; }
    public void setSubtitle(String subtitle) { this.subtitle = subtitle; }

    public String getImagePath() { return imagePath; }
    public void setImagePath(String imagePath) { this.imagePath = imagePath; }

    public String getTargetType() { return targetType; }
    public void setTargetType(String targetType) {
        this.targetType = (targetType != null && !targetType.isBlank()) ? targetType.trim() : TARGET_NONE;
    }

    public Integer getTargetId() { return targetId; }
    public void setTargetId(Integer targetId) { this.targetId = targetId; }

    public int getDisplayOrder() { return displayOrder; }
    public void setDisplayOrder(int displayOrder) { this.displayOrder = displayOrder; }

    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }

    public Integer getCreatedBy() { return createdBy; }
    public void setCreatedBy(Integer createdBy) { this.createdBy = createdBy; }

    public String getCreatedByName() { return createdByName; }
    public void setCreatedByName(String createdByName) { this.createdByName = createdByName; }

    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }

    @Override
    public String toString() {
        return title != null ? title : "";
    }
}
