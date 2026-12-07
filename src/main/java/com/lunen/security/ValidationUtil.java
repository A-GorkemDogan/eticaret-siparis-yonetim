package com.lunen.security;

import java.time.YearMonth;
import java.util.regex.Pattern;

/**
 * Uygulama genelindeki kullanıcı ve ödeme girdilerini doğrulayan yardımcı sınıf.
 */
public class ValidationUtil {

    private static final Pattern EMAIL_PATTERN =
            Pattern.compile("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");
    private static final Pattern EXPIRY_PATTERN =
            Pattern.compile("^(0[1-9]|1[0-2])/\\d{2}$");

    private ValidationUtil() {
    }

    public static boolean isNotBlank(String value) {
        return value != null && !value.trim().isEmpty();
    }

    public static boolean isValidEmail(String email) {
        return isNotBlank(email) && EMAIL_PATTERN.matcher(email.trim()).matches();
    }

    public static boolean isValidPassword(String password) {
        return password != null && password.length() >= 6;
    }

    public static boolean isValidPhone(String phone) {
        if (!isNotBlank(phone)) {
            return true; // Telefon opsiyonel bırakılabilir; doluysa format doğrulanır
        }
        String digits = cleanDigits(phone);
        return digits.length() == 10 || digits.length() == 11;
    }

    public static boolean isValidCardNumber(String cardNumber) {
        if (!isNotBlank(cardNumber)) {
            return false;
        }
        String digits = cleanDigits(cardNumber);
        return digits.length() == 16;
    }

    public static boolean isValidCardExpiry(String expiry) {
        if (!isNotBlank(expiry) || !EXPIRY_PATTERN.matcher(expiry.trim()).matches()) {
            return false;
        }
        String[] parts = expiry.trim().split("/");
        int month = Integer.parseInt(parts[0]);
        int year = 2000 + Integer.parseInt(parts[1]);
        YearMonth cardDate = YearMonth.of(year, month);
        return !cardDate.isBefore(YearMonth.now());
    }

    public static boolean isValidCvv(String cvv) {
        if (!isNotBlank(cvv)) {
            return false;
        }
        String digits = cleanDigits(cvv);
        return digits.length() == 3;
    }

    public static boolean isValidIban(String iban) {
        if (!isNotBlank(iban)) {
            return false;
        }
        String cleaned = iban.replaceAll("\\s+", "").toUpperCase();
        return cleaned.matches("^TR\\d{24}$");
    }

    public static String cleanDigits(String value) {
        return value == null ? "" : value.replaceAll("\\D", "");
    }
}