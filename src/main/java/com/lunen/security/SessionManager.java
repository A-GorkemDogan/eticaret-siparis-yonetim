package com.lunen.security;

import com.lunen.model.Admin;
import com.lunen.model.Customer;
import com.lunen.model.GuestUser;
import com.lunen.model.User;
import com.lunen.patterns.factory.UserFactory;

/**
 * Singleton oturum ve yetki yöneticisi.
 */
public final class SessionManager {

    private static volatile SessionManager instance;
    private User currentUser;

    private SessionManager() {
    }

    public static SessionManager getInstance() {
        if (instance == null) {
            synchronized (SessionManager.class) {
                if (instance == null) {
                    instance = new SessionManager();
                }
            }
        }
        return instance;
    }

    public void login(User user) {
        this.currentUser = user;
    }

    public void loginAsGuest() {
        this.currentUser = UserFactory.createGuest();
    }

    public void logout() {
        this.currentUser = null;
    }

    public User getCurrentUser() {
        return currentUser;
    }

    public boolean isGuest() {
        return currentUser instanceof GuestUser;
    }

    /** Misafir oturumu gerçek bir kayıtlı giriş sayılmaz. */
    public boolean isLoggedIn() {
        return currentUser != null && !currentUser.isGuest();
    }

    public boolean isCustomer() {
        return isLoggedIn() && currentUser instanceof Customer;
    }

    public boolean isAdmin() {
        return isLoggedIn() && currentUser instanceof Admin;
    }

    public boolean isStaff() {
        return isLoggedIn() && currentUser.canAccessAdminPanel();
    }

    public boolean hasPermission(Permission permission) {
        return currentUser != null && currentUser.hasPermission(permission);
    }

    public void requireLoggedIn() {
        if (!isLoggedIn()) {
            throw new SecurityException("Bu işlem için giriş yapmanız gerekiyor.");
        }
    }

    public void requireCustomer() {
        requireLoggedIn();
        if (!hasPermission(Permission.SHOP_AND_INTERACT)) {
            throw new SecurityException("Bu işlem yalnızca müşteri hesaplarına açıktır.");
        }
    }

    public void requireAdmin() {
        requireLoggedIn();
        if (!isAdmin()) {
            throw new SecurityException("Bu işlem için sistem yöneticisi yetkisi gerekiyor.");
        }
    }

    public void requirePermission(Permission permission) {
        requireLoggedIn();
        if (!hasPermission(permission)) {
            throw new SecurityException("Bu işlem için yetkiniz bulunmuyor (" + permission.name() + ").");
        }
    }
}