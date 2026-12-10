package com.example.payment.controller;

import com.example.payment.dto.PaymentRequest;
import com.example.payment.dto.PaymentResponse;
import com.example.payment.service.PaymentService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class PaymentController {
    private final PaymentService paymentService;
    public PaymentController(PaymentService paymentService) { this.paymentService = paymentService; }

    @PostMapping("/payments")
    public ResponseEntity<PaymentResponse> processPayment(@Valid @RequestBody PaymentRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(PaymentResponse.from(paymentService.processPayment(request)));
    }
    @GetMapping("/payments/{transactionId}")
    public PaymentResponse getPayment(@PathVariable String transactionId) {
        return PaymentResponse.from(paymentService.getPayment(transactionId));
    }
    @GetMapping("/bloom-filter/check/{transactionId}")
    public BloomCheckResponse check(@PathVariable String transactionId) {
        boolean possible = paymentService.mightContain(transactionId);
        return new BloomCheckResponse(transactionId, possible,
                possible ? "Might be present; verify in database" : "Definitely absent from current filter");
    }
    public record BloomCheckResponse(String transactionId, boolean mightContain, String message) { }
}
