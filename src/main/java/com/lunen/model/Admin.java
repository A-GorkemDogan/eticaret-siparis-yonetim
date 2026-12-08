package com.lunen.model;

import com.lunen.security.Permission;

import java.util.EnumSet;
import java.util.Set;

public class Admin extends User {

    private static final Set<Permission> PERMISSIONS = EnumSet.of(
            Permission.BROWSE_STORE,
            Permission.MANAGE_BANNERS,
            Permission.MANAGE_PRODUCTS,
            Permission.MANAGE_ORDERS,
            Permission.MANAGE_CATEGORIES,
            Permission.MANAGE_USERS
    );

    public Admin() {
        this.role = "ADMIN";
    }

    public Admin(int id, String fullName, String email, String passwordHash,
                 String phone, String address, String createdAt) {
        super(id, fullName, email, passwordHash, phone, address, "ADMIN", createdAt);
    }

    @Override
    public Set<Permission> getPermissions() {
        return PERMISSIONS;
    }

    @Override
    public String getRoleDisplayName() {
        return "Sistem Yöneticisi";
    }
}