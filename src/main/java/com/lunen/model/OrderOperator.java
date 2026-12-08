package com.lunen.model;

import com.lunen.security.Permission;

import java.util.EnumSet;
import java.util.Set;

public class OrderOperator extends User {

    private static final Set<Permission> PERMISSIONS = EnumSet.of(
            Permission.BROWSE_STORE,
            Permission.MANAGE_ORDERS
    );

    public OrderOperator() {
        this.role = "ORDER_OPERATOR";
    }

    public OrderOperator(int id, String fullName, String email, String passwordHash,
                         String phone, String address, String createdAt) {
        super(id, fullName, email, passwordHash, phone, address, "ORDER_OPERATOR", createdAt);
    }

    @Override
    public Set<Permission> getPermissions() {
        return PERMISSIONS;
    }

    @Override
    public String getRoleDisplayName() {
        return "Sipariş Operatörü";
    }
}