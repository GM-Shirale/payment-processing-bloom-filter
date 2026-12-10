package com.example.payment.exception;

public class DuplicatePaymentException extends RuntimeException {
    public DuplicatePaymentException(String transactionId) {
        super("Transaction has already been processed: " + transactionId);
    }
}
