package com.lunen.patterns.factory;

import com.lunen.model.Admin;
import com.lunen.model.Customer;
import com.lunen.model.User;

/**
 * Factory Tasarım Deseni:
 * Rol bilgisine göre Customer veya Admin nesnesini tek merkezden üretir.
 */
public final class UserFactory {

    private UserFactory() {
    }

    public static User createUser(String role, int id, String fullName, String email,
                                  String passwordHash, String phone, String address, String createdAt) {
        if (role == null || role.isBlank()) {
            throw new IllegalArgumentException("Kullanıcı rolü boş olamaz.");
        }
        return switch (role.trim().toUpperCase()) {
            case "ADMIN" -> new Admin(id, fullName, email, passwordHash, phone, address, createdAt);
            case "CUSTOMER" -> new Customer(id, fullName, email, passwordHash, phone, address, createdAt);
            default -> throw new IllegalArgumentException("Desteklenmeyen kullanıcı rolü: " + role);
        };
    }

    public static Customer createNewCustomer(String fullName, String email, String passwordHash,
                                             String phone, String address) {
        return new Customer(0, fullName, email, passwordHash, phone, address, null);
    }
}