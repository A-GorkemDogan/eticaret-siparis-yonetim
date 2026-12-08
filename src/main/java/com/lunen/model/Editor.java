package com.lunen.model;

import com.lunen.security.Permission;

import java.util.EnumSet;
import java.util.Set;

public class Editor extends User {

    private static final Set<Permission> PERMISSIONS = EnumSet.of(
            Permission.BROWSE_STORE,
            Permission.MANAGE_BANNERS
    );

    public Editor() {
        this.role = "EDITOR";
    }

    public Editor(int id, String fullName, String email, String passwordHash,
                  String phone, String address, String createdAt) {
        super(id, fullName, email, passwordHash, phone, address, "EDITOR", createdAt);
    }

    @Override
    public Set<Permission> getPermissions() {
        return PERMISSIONS;
    }

    @Override
    public String getRoleDisplayName() {
        return "Kampanya Editörü";
    }
}