package com.lunen.model;

public class ProductOptionValue {

    private int id;
    private int optionId;
    private String valueName;

    public ProductOptionValue() {
    }

    public ProductOptionValue(int id, int optionId, String valueName) {
        this.id = id;
        this.optionId = optionId;
        this.valueName = valueName;
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public int getOptionId() { return optionId; }
    public void setOptionId(int optionId) { this.optionId = optionId; }

    public String getValueName() { return valueName; }
    public void setValueName(String valueName) { this.valueName = valueName; }

    @Override
    public String toString() {
        return valueName != null ? valueName : "";
    }
}