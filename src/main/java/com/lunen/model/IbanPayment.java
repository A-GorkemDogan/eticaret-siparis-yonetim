package com.lunen.model;

import com.lunen.security.ValidationUtil;

public class IbanPayment extends Payment {

    private final String senderFullName;
    private final String senderIban;

    public IbanPayment(String senderFullName, String senderIban) {
        this.senderFullName = senderFullName;
        this.senderIban = senderIban;
    }

    @Override
    public boolean pay(double amount) {
        validateAmount(amount);
        if (!ValidationUtil.isNotBlank(senderFullName)) {
            throw new IllegalArgumentException("Gönderen ad soyad bilgisi boş bırakılamaz.");
        }
        if (!ValidationUtil.isValidIban(senderIban)) {
            throw new IllegalArgumentException("IBAN 'TR' ile başlamalı ve toplam 26 karakter olmalıdır.");
        }
        generateReference("IBAN");
        return true;
    }

    @Override
    public String getMethodName() {
        return "IBAN";
    }
}