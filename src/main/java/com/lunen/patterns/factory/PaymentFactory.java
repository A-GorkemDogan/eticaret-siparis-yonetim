package com.lunen.patterns.factory;

import com.lunen.model.CreditCardPayment;
import com.lunen.model.IbanPayment;
import com.lunen.model.Payment;

/**
 * Factory Tasarım Deseni:
 * Ödeme türüne göre CreditCardPayment veya IbanPayment nesnesini tek merkezden üretir.
 */
public final class PaymentFactory {

    private PaymentFactory() {
    }

    public static Payment createCreditCardPayment(String cardHolder, String cardNumber,
                                                  String expiryDate, String cvv) {
        return new CreditCardPayment(cardHolder, cardNumber, expiryDate, cvv);
    }

    public static Payment createIbanPayment(String senderFullName, String senderIban) {
        return new IbanPayment(senderFullName, senderIban);
    }

    /**
     * Genel tip tabanlı fabrika metodu (KART veya IBAN).
     */
    public static Payment createPayment(String method, String... params) {
        if (method == null || method.isBlank()) {
            throw new IllegalArgumentException("Ödeme yöntemi seçilmelidir.");
        }
        return switch (method.trim().toUpperCase()) {
            case "KART" -> {
                if (params == null || params.length < 4) {
                    throw new IllegalArgumentException("Kart bilgileri eksik.");
                }
                yield createCreditCardPayment(params[0], params[1], params[2], params[3]);
            }
            case "IBAN" -> {
                if (params == null || params.length < 2) {
                    throw new IllegalArgumentException("IBAN gönderen bilgileri eksik.");
                }
                yield createIbanPayment(params[0], params[1]);
            }
            default -> throw new IllegalArgumentException("Desteklenmeyen ödeme yöntemi: " + method);
        };
    }
}