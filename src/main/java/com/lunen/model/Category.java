package com.lunen.model;

public class Category {

    private int id;
    private String name;
    private String description;
    private String imagePath;
    private boolean active = true;

    public Category() {
    }

    public Category(int id, String name, String description, String imagePath) {
        this(id, name, description, imagePath, true);
    }

    public Category(int id, String name, String description, String imagePath, boolean active) {
        this.id = id;
        this.name = name;
        this.description = description;
        this.imagePath = imagePath;
        this.active = active;
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public String getImagePath() { return imagePath; }
    public void setImagePath(String imagePath) { this.imagePath = imagePath; }

    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }

    @Override
    public String toString() {
        return name != null ? name : "";
    }
}