package com.lunen.model;

public class Admin extends User {

    public Admin() {
        super();
    }

    public Admin(int id, String fullName, String email, String passwordHash,
                 String phone, String address, String createdAt) {
        super(id, fullName, email, passwordHash, phone, address, createdAt);
    }

    @Override
    public boolean canAccessAdminPanel() {
        return true;
    }

    @Override
    public String getRoleName() {
        return "ADMIN";
    }
}