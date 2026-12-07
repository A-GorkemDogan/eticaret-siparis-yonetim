package com.lunen.model;

import com.lunen.security.ValidationUtil;

public class CreditCardPayment extends Payment {

    private final String cardHolder;
    private final String cardNumber;
    private final String expiryDate;
    private final String cvv;

    public CreditCardPayment(String cardHolder, String cardNumber, String expiryDate, String cvv) {
        this.cardHolder = cardHolder;
        this.cardNumber = cardNumber;
        this.expiryDate = expiryDate;
        this.cvv = cvv;
    }

    @Override
    public boolean pay(double amount) {
        validateAmount(amount);
        if (!ValidationUtil.isNotBlank(cardHolder)) {
            throw new IllegalArgumentException("Kart üzerindeki isim boş bırakılamaz.");
        }
        if (!ValidationUtil.isValidCardNumber(cardNumber)) {
            throw new IllegalArgumentException("Kart numarası 16 haneli olmalıdır.");
        }
        if (!ValidationUtil.isValidCardExpiry(expiryDate)) {
            throw new IllegalArgumentException("Son kullanma tarihi geçersiz veya süresi dolmuş (AA/YY).");
        }
        if (!ValidationUtil.isValidCvv(cvv)) {
            throw new IllegalArgumentException("CVV kodu 3 haneli olmalıdır.");
        }
        generateReference("KART");
        return true;
    }

    @Override
    public String getMethodName() {
        return "KART";
    }
}