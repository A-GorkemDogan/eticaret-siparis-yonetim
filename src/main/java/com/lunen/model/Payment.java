package com.lunen.model;

import java.util.UUID;

/**
 * Abstract Class 2:
 * Kredi Kartı ve Havale/EFT (IBAN) ödemelerinin ortak tutar doğrulama ve referans numarası mantığını taşır.
 */
public abstract class Payment {

    private String paymentReference;

    public abstract boolean pay(double amount);

    public abstract String getMethodName();

    protected void validateAmount(double amount) {
        if (amount <= 0) {
            throw new IllegalArgumentException("Ödeme tutarı 0'dan büyük olmalıdır.");
        }
    }

    protected String generateReference(String prefix) {
        String code = UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        this.paymentReference = prefix + "-" + code;
        return this.paymentReference;
    }

    public String getPaymentReference() {
        return paymentReference;
    }
}