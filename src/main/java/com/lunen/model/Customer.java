package com.lunen.model;

import com.lunen.security.Permission;

import java.util.EnumSet;
import java.util.Set;

public class Customer extends User {

    private static final Set<Permission> PERMISSIONS = EnumSet.of(
            Permission.BROWSE_STORE,
            Permission.SHOP_AND_INTERACT
    );

    public Customer() {
        this.role = "CUSTOMER";
    }

    public Customer(int id, String fullName, String email, String passwordHash,
                    String phone, String address, String createdAt) {
        super(id, fullName, email, passwordHash, phone, address, "CUSTOMER", createdAt);
    }

    @Override
    public Set<Permission> getPermissions() {
        return PERMISSIONS;
    }

    @Override
    public String getRoleDisplayName() {
        return "Müşteri";
    }
}