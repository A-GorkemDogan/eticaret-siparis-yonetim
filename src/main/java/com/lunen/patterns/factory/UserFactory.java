package com.lunen.patterns.factory;

import com.lunen.model.Admin;
import com.lunen.model.Customer;
import com.lunen.model.Editor;
import com.lunen.model.GuestUser;
import com.lunen.model.OrderOperator;
import com.lunen.model.ProductManager;
import com.lunen.model.User;

/**
 * Factory Tasarım Deseni:
 * Rol koduna göre ilgili somut User alt sınıfını üretir.
 */
public final class UserFactory {

    private UserFactory() {
    }

    public static GuestUser createGuest() {
        return new GuestUser();
    }

    public static Customer createNewCustomer(String fullName, String email, String passwordHash,
                                             String phone, String address) {
        return new Customer(0, fullName, email, passwordHash, phone, address, null);
    }

    public static User createUser(String role) {
        if (role == null || role.isBlank()) {
            return new Customer();
        }
        return switch (role.trim().toUpperCase()) {
            case "ADMIN" -> new Admin();
            case "EDITOR" -> new Editor();
            case "PRODUCT_MANAGER" -> new ProductManager();
            case "ORDER_OPERATOR" -> new OrderOperator();
            case "GUEST" -> new GuestUser();
            default -> new Customer();
        };
    }

    /** UserDAO'nun kullandığı imza (role parametresi ilk sırada). */
    public static User createUser(String role, int id, String fullName, String email, String passwordHash,
                                  String phone, String address, String createdAt) {
        User user = createUser(role);
        user.setId(id);
        user.setFullName(fullName);
        user.setEmail(email);
        user.setPasswordHash(passwordHash);
        user.setPhone(phone);
        user.setAddress(address);
        user.setCreatedAt(createdAt);
        return user;
    }

    /** Alternatif imza (role parametresi sondan bir önce). */
    public static User createUser(int id, String fullName, String email, String passwordHash,
                                  String phone, String address, String role, String createdAt) {
        return createUser(role, id, fullName, email, passwordHash, phone, address, createdAt);
    }
}