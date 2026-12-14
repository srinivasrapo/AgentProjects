package com.quickcommerce.payment;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/admin")
public class RefundController {
    private final RefundService refunds;

    public RefundController(RefundService refunds) {
        this.refunds = refunds;
    }

    @PostMapping("/payments/{paymentId}/refund")
    @ResponseStatus(HttpStatus.CREATED)
    public Refund request(@PathVariable String paymentId) {
        return refunds.requestByPaymentId(paymentId);
    }

    @PutMapping("/refunds/{refundId}/complete")
    public Refund complete(@PathVariable String refundId) {
        return refunds.complete(refundId);
    }
}
