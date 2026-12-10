package com.example.payment.service;

import com.example.payment.bloomfilter.BloomFilter;
import com.example.payment.dto.PaymentRequest;
import com.example.payment.entity.Payment;
import com.example.payment.exception.DuplicatePaymentException;
import com.example.payment.exception.PaymentNotFoundException;
import com.example.payment.repository.PaymentRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import java.util.Optional;

@Service
public class PaymentService {
    private final BloomFilter bloomFilter;
    private final PaymentRepository paymentRepository;

    public PaymentService(BloomFilter bloomFilter, PaymentRepository paymentRepository) {
        this.bloomFilter = bloomFilter;
        this.paymentRepository = paymentRepository;
    }

    /**
     * Bloom-filter negative skips the preliminary SELECT. The database unique constraint
     * remains the final concurrency-safe idempotency guarantee across application instances.
     */
    public Payment processPayment(PaymentRequest request) {
        String transactionId = request.transactionId();
        if (bloomFilter.mightContain(transactionId) && paymentRepository.existsByTransactionId(transactionId)) {
            throw new DuplicatePaymentException(transactionId);
        }

        try {
            // saveAndFlush executes the INSERT now; its repository transaction rolls back
            // before the unique-key exception is handled here.
            Payment saved = paymentRepository.saveAndFlush(
                    new Payment(transactionId, request.amount(), request.currency().toUpperCase()));
            bloomFilter.add(transactionId);
            return saved;
        } catch (DataIntegrityViolationException exception) {
            // Handles two concurrent requests that both observed a Bloom-filter negative.
            throw new DuplicatePaymentException(transactionId);
        }
    }

    public Payment getPayment(String transactionId) {
        return paymentRepository.findByTransactionId(transactionId)
                .orElseThrow(() -> new PaymentNotFoundException(transactionId));
    }

    public boolean mightContain(String transactionId) {
        return bloomFilter.mightContain(transactionId);
    }

    /** Useful during startup/recovery when rebuilding the in-memory filter from durable data. */
    public void rebuildBloomFilter() {
        paymentRepository.findAll().forEach(payment -> bloomFilter.add(payment.getTransactionId()));
    }
}
