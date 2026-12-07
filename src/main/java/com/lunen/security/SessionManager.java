package com.lunen.security;

import com.lunen.model.User;

/**
 * Singleton Tasarım Deseni:
 * Uygulama boyunca oturum açmış aktif kullanıcıyı tutar ve rol/yetki doğrulaması yapar.
 */
public class SessionManager {

    private static SessionManager instance;
    private User currentUser;

    private SessionManager() {
    }

    public static synchronized SessionManager getInstance() {
        if (instance == null) {
            instance = new SessionManager();
        }
        return instance;
    }

    public void login(User user) {
        if (user == null) {
            throw new IllegalArgumentException("Oturum açılacak kullanıcı boş olamaz.");
        }
        this.currentUser = user;
    }

    public void logout() {
        this.currentUser = null;
    }

    public User getCurrentUser() {
        return currentUser;
    }

    public boolean isLoggedIn() {
        return currentUser != null;
    }

    public boolean isAdmin() {
        return currentUser != null && currentUser.canAccessAdminPanel();
    }

    public boolean isCustomer() {
        return currentUser != null && "CUSTOMER".equals(currentUser.getRoleName());
    }

    public void requireLoggedIn() {
        if (!isLoggedIn()) {
            throw new SecurityException("Bu işlem için önce oturum açmalısınız.");
        }
    }

    public void requireAdmin() {
        requireLoggedIn();
        if (!isAdmin()) {
            throw new SecurityException("Bu işlem yalnızca yönetici (ADMIN) yetkisiyle yapılabilir.");
        }
    }

    public void requireCustomer() {
        requireLoggedIn();
        if (!isCustomer()) {
            throw new SecurityException("Bu işlem yalnızca müşteri (CUSTOMER) hesabı ile yapılabilir.");
        }
    }
}