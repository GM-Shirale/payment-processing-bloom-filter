package com.example.payment.service;

import com.example.payment.dto.PaymentRequest;
import com.example.payment.exception.DuplicatePaymentException;
import com.example.payment.repository.PaymentRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest
class PaymentConcurrencyIntegrationTest {
    @Autowired PaymentService paymentService;
    @Autowired PaymentRepository paymentRepository;

    @Test void concurrentRequestsForSameTransactionPersistOnlyOnePayment() throws Exception {
        String id = "CONCURRENT-" + System.nanoTime();
        int requests = 20;
        ExecutorService executor = Executors.newFixedThreadPool(requests);
        CountDownLatch ready = new CountDownLatch(requests);
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger successes = new AtomicInteger();
        AtomicInteger duplicates = new AtomicInteger();
        List<Future<?>> futures = new ArrayList<>();
        for (int i = 0; i < requests; i++) {
            futures.add(executor.submit(() -> {
                ready.countDown();
                start.await();
                try {
                    paymentService.processPayment(new PaymentRequest(id, new BigDecimal("99.00"), "INR"));
                    successes.incrementAndGet();
                } catch (DuplicatePaymentException expected) {
                    duplicates.incrementAndGet();
                }
                return null;
            }));
        }
        ready.await(10, TimeUnit.SECONDS);
        start.countDown();
        for (Future<?> future : futures) future.get(20, TimeUnit.SECONDS);
        executor.shutdownNow();
        assertEquals(1, successes.get());
        assertEquals(requests - 1, duplicates.get());
        assertEquals(1, paymentRepository.findAll().stream().filter(p -> p.getTransactionId().equals(id)).count());
    }
}
