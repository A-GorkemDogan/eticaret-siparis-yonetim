package com.lunen.model;

import com.lunen.security.Permission;

import java.util.EnumSet;
import java.util.Set;

public class ProductManager extends User {

    private static final Set<Permission> PERMISSIONS = EnumSet.of(
            Permission.BROWSE_STORE,
            Permission.MANAGE_PRODUCTS
    );

    public ProductManager() {
        this.role = "PRODUCT_MANAGER";
    }

    public ProductManager(int id, String fullName, String email, String passwordHash,
                          String phone, String address, String createdAt) {
        super(id, fullName, email, passwordHash, phone, address, "PRODUCT_MANAGER", createdAt);
    }

    @Override
    public Set<Permission> getPermissions() {
        return PERMISSIONS;
    }

    @Override
    public String getRoleDisplayName() {
        return "Katalog Yöneticisi";
    }
}