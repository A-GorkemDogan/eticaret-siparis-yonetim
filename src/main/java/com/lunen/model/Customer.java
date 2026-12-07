package com.lunen.model;

public class Customer extends User {

    public Customer() {
        super();
    }

    public Customer(int id, String fullName, String email, String passwordHash,
                    String phone, String address, String createdAt) {
        super(id, fullName, email, passwordHash, phone, address, createdAt);
    }

    @Override
    public boolean canAccessAdminPanel() {
        return false;
    }

    @Override
    public String getRoleName() {
        return "CUSTOMER";
    }
}