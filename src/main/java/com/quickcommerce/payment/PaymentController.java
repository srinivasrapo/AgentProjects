package com.quickcommerce.payment;

import com.quickcommerce.common.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.Instant;

@RestController
@RequestMapping("/api/v1/payments")
public class PaymentController {
    private final PaymentRepository payments;

    public PaymentController(PaymentRepository payments) {
        this.payments = payments;
    }

    @GetMapping("/{paymentId}")
    public PaymentResponse get(Authentication authentication, @PathVariable String paymentId) {
        Payment payment = payments.findByIdAndCustomerId(paymentId, authentication.getName())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Payment not found"));
        return PaymentResponse.from(payment);
    }

    public record PaymentResponse(String id, String orderId, BigDecimal amount, String currency,
                                  String method, Payment.Status status, Instant createdAt, Instant updatedAt) {
        private static PaymentResponse from(Payment payment) {
            return new PaymentResponse(payment.getId(), payment.getOrderId(), payment.getAmount(),
                    payment.getCurrency(), payment.getMethod(), payment.getStatus(),
                    payment.getCreatedAt(), payment.getUpdatedAt());
        }
    }
}
