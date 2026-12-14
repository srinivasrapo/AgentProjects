package com.quickcommerce.payment;

import com.quickcommerce.common.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RefundService {
    private final RefundRepository refunds;
    private final PaymentRepository payments;

    public RefundService(RefundRepository refunds, PaymentRepository payments) {
        this.refunds = refunds;
        this.payments = payments;
    }

    @Transactional
    public Refund request(Payment payment, String reason) {
        Refund existing = refunds.findByPaymentId(payment.getId()).orElse(null);
        if (existing != null) {
            return existing;
        }
        if (payment.getStatus() != Payment.Status.SUCCEEDED && payment.getStatus() != Payment.Status.REFUND_REQUIRED) {
            throw new ApiException(HttpStatus.CONFLICT, "Only settled or late-success payments can be refunded");
        }
        return refunds.save(new Refund(payment.getId(), payment.getAmount(), reason));
    }

    @Transactional
    public Refund requestByPaymentId(String paymentId) {
        Payment payment = payments.findWithLockingById(paymentId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Payment not found"));
        return request(payment, "Customer order cancellation");
    }

    @Transactional
    public Refund complete(String refundId) {
        Refund refund = refunds.findWithLockingById(refundId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Refund not found"));
        if (refund.getStatus() == Refund.Status.COMPLETED) {
            return refund;
        }
        Payment payment = payments.findWithLockingById(refund.getPaymentId())
                .orElseThrow(() -> new IllegalStateException("Payment missing for refund " + refundId));
        if (payment.getStatus() != Payment.Status.SUCCEEDED && payment.getStatus() != Payment.Status.REFUND_REQUIRED) {
            throw new ApiException(HttpStatus.CONFLICT, "Payment is not in a refundable state");
        }
        refund.complete();
        payment.markRefunded();
        return refunds.save(refund);
    }
}
