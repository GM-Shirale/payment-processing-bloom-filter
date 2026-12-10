package com.example.payment.service;

import com.example.payment.bloomfilter.BloomFilter;
import com.example.payment.dto.PaymentRequest;
import com.example.payment.entity.Payment;
import com.example.payment.exception.DuplicatePaymentException;
import com.example.payment.repository.PaymentRepository;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PaymentServiceTest {
    @Test void definitelyAbsentSkipsPreliminaryExistenceQueryAndPersists() {
        BloomFilter filter = new BloomFilter(100_000, 5);
        PaymentRepository repo = mock(PaymentRepository.class);
        PaymentService paymentService = new PaymentService(filter, repo);
        Payment saved = new Payment("TXN-1", new BigDecimal("1500.00"), "INR");
        when(repo.saveAndFlush(any(Payment.class))).thenReturn(saved);
        assertEquals("TXN-1", paymentService.processPayment(new PaymentRequest("TXN-1", new BigDecimal("1500.00"), "INR")).getTransactionId());
        verify(repo, never()).existsByTransactionId("TXN-1");
        assertTrue(filter.mightContain("TXN-1"));
    }

    @Test void possibleDuplicateIsConfirmedByDatabase() {
        BloomFilter filter = new BloomFilter(100_000, 5);
        filter.add("TXN-2");
        PaymentRepository repo = mock(PaymentRepository.class);
        PaymentService paymentService = new PaymentService(filter, repo);
        when(repo.existsByTransactionId("TXN-2")).thenReturn(true);
        assertThrows(DuplicatePaymentException.class, () -> paymentService.processPayment(
                new PaymentRequest("TXN-2", new BigDecimal("10.00"), "INR")));
        verify(repo, never()).saveAndFlush(any());
    }
}
