package com.quickcommerce.payment;

import com.quickcommerce.common.ApiException;
import com.quickcommerce.events.OutboxService;
import com.quickcommerce.ordering.OrderWorkflowService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PaymentWorkflowService {
    private final PaymentRepository payments;
    private final OrderWorkflowService orders;
    private final RefundService refunds;
    private final OutboxService outbox;

    public PaymentWorkflowService(PaymentRepository payments, OrderWorkflowService orders, RefundService refunds,
                                  OutboxService outbox) {
        this.payments = payments;
        this.orders = orders;
        this.refunds = refunds;
        this.outbox = outbox;
    }

    @Transactional
    public Payment process(String paymentId, String transactionId, String result) {
        Payment payment = payments.findWithLockingById(paymentId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Payment not found"));
        if (payment.getStatus() == Payment.Status.FAILED && result.equals("SUCCESS")) {
            payment.requireRefund(transactionId);
            Payment saved = payments.save(payment);
            refunds.request(saved, "Late payment succeeded after order cancellation or failure");
            recordPaymentEvent(saved, "payment-refund-required");
            return saved;
        }
        if (payment.getGatewayTransactionId() != null) {
            if (payment.getStatus() == Payment.Status.REFUND_REQUIRED
                    && payment.getGatewayTransactionId().equals(transactionId)
                    && result.equals("SUCCESS")) {
                return payment;
            }
            if (payment.getGatewayTransactionId().equals(transactionId)
                    && ((result.equals("SUCCESS") && payment.getStatus() == Payment.Status.SUCCEEDED)
                    || (result.equals("FAILED") && payment.getStatus() == Payment.Status.FAILED))) {
                return payment;
            }
            throw new ApiException(HttpStatus.CONFLICT, "Payment already has a different terminal result");
        }
        if (payment.getStatus() != Payment.Status.INITIATED) {
            throw new ApiException(HttpStatus.CONFLICT, "Payment is not awaiting a gateway result");
        }
        if (result.equals("SUCCESS")) {
            payment.succeed(transactionId);
            orders.paymentSucceeded(payment.getOrderId());
        } else {
            payment.fail(transactionId);
            orders.paymentFailed(payment.getOrderId());
        }
        Payment saved = payments.save(payment);
        recordPaymentEvent(saved, result.equals("SUCCESS") ? "payment-success" : "payment-failed");
        return saved;
    }

    private void recordPaymentEvent(Payment payment, String eventType) {
        outbox.record("payment", payment.getId(), eventType,
                new PaymentEvent(payment.getId(), payment.getOrderId(), payment.getCustomerId(),
                        payment.getAmount(), payment.getStatus(), java.time.Instant.now()));
    }

    public record PaymentEvent(String paymentId, String orderId, String customerId,
                               java.math.BigDecimal amount, Payment.Status status,
                               java.time.Instant occurredAt) {
    }
}
