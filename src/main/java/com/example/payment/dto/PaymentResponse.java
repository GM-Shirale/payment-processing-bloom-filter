package com.example.payment.dto;

import com.example.payment.entity.Payment;
import java.math.BigDecimal;
import java.time.Instant;

public record PaymentResponse(String transactionId, BigDecimal amount, String currency, String status, Instant createdAt) {
    public static PaymentResponse from(Payment payment) {
        return new PaymentResponse(payment.getTransactionId(), payment.getAmount(), payment.getCurrency(), payment.getStatus(), payment.getCreatedAt());
    }
}
