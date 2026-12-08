package com.lunen.model;

import com.lunen.security.Permission;

import java.util.EnumSet;
import java.util.Set;

/**
 * Null Object Pattern: Giriş yapmamış ziyaretçiyi temsil eder (veritabanında saklanmaz).
 */
public class GuestUser extends User {

    private static final Set<Permission> PERMISSIONS = EnumSet.of(Permission.BROWSE_STORE);

    public GuestUser() {
        super(0, "Misafir", "", "", "", "", "GUEST", "");
    }

    @Override
    public Set<Permission> getPermissions() {
        return PERMISSIONS;
    }

    @Override
    public String getRoleDisplayName() {
        return "Misafir";
    }

    @Override
    public boolean isGuest() {
        return true;
    }
}