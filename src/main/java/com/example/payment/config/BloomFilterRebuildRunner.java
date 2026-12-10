package com.example.payment.config;

import com.example.payment.service.PaymentService;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

@Component
public class BloomFilterRebuildRunner implements ApplicationRunner {
    private final PaymentService paymentService;
    public BloomFilterRebuildRunner(PaymentService paymentService) { this.paymentService = paymentService; }
    @Override public void run(ApplicationArguments args) { paymentService.rebuildBloomFilter(); }
}
