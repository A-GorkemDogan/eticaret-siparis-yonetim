package com.lunen.model;

import com.lunen.security.Permission;

import java.util.Set;

/**
 * Tüm kullanıcı rolleri için soyut taban sınıf.
 * Her alt sınıf kendi izin setini (Permission) ve görünen rol adını polimorfik olarak belirler.
 */
public abstract class User {

    protected int id;
    protected String fullName;
    protected String email;
    protected String passwordHash;
    protected String phone;
    protected String address;
    protected String role;
    protected String createdAt;

    protected User() {
    }

    protected User(int id, String fullName, String email, String passwordHash,
                   String phone, String address, String role, String createdAt) {
        this.id = id;
        this.fullName = fullName;
        this.email = email;
        this.passwordHash = passwordHash;
        this.phone = phone;
        this.address = address;
        this.role = role;
        this.createdAt = createdAt;
    }

    public abstract Set<Permission> getPermissions();
    public abstract String getRoleDisplayName();

    public boolean hasPermission(Permission permission) {
        return permission != null && getPermissions().contains(permission);
    }

    public boolean isGuest() {
        return false;
    }

    /**
     * En az bir yönetim iznine sahip roller (Editor, ProductManager, OrderOperator, Admin)
     * yönetim paneline erişebilir; görecekleri sekmeler izinlerine göre filtrelenir.
     */
    public boolean canAccessAdminPanel() {
        return hasPermission(Permission.MANAGE_BANNERS)
                || hasPermission(Permission.MANAGE_PRODUCTS)
                || hasPermission(Permission.MANAGE_ORDERS)
                || hasPermission(Permission.MANAGE_CATEGORIES)
                || hasPermission(Permission.MANAGE_USERS);
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getPasswordHash() { return passwordHash; }
    public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }

    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }

    public String getAddress() { return address; }
    public void setAddress(String address) { this.address = address; }

    public String getRole() { return role; }
    public void setRole(String role) { this.role = role; }

    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
}