package com.quickcommerce.payment;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "payments", uniqueConstraints = {
        @UniqueConstraint(name = "uk_payment_order", columnNames = "order_id"),
        @UniqueConstraint(name = "uk_payment_gateway_transaction", columnNames = "gateway_transaction_id")
})
public class Payment {
    public enum Status { INITIATED, SUCCEEDED, FAILED, COD_DUE, REFUND_REQUIRED, REFUNDED }

    @Id
    private String id;

    @Column(name = "order_id", nullable = false, length = 36)
    private String orderId;

    @Column(nullable = false, length = 100)
    private String customerId;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal amount;

    @Column(nullable = false, length = 3)
    private String currency = "INR";

    @Column(nullable = false, length = 20)
    private String method;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Status status;

    @Column(name = "gateway_transaction_id", length = 120)
    private String gatewayTransactionId;

    @Column(nullable = false)
    private Instant createdAt;

    private Instant updatedAt;

    protected Payment() {
    }

    public Payment(String orderId, String customerId, BigDecimal amount, String method) {
        this.id = UUID.randomUUID().toString();
        this.orderId = orderId;
        this.customerId = customerId;
        this.amount = amount;
        this.method = method;
        this.status = method.equals("COD") ? Status.COD_DUE : Status.INITIATED;
        this.createdAt = Instant.now();
    }

    public void succeed(String transactionId) {
        this.status = Status.SUCCEEDED;
        this.gatewayTransactionId = transactionId;
        this.updatedAt = Instant.now();
    }

    public void fail(String transactionId) {
        this.status = Status.FAILED;
        this.gatewayTransactionId = transactionId;
        this.updatedAt = Instant.now();
    }

    public void requireRefund(String transactionId) {
        this.status = Status.REFUND_REQUIRED;
        this.gatewayTransactionId = transactionId;
        this.updatedAt = Instant.now();
    }

    public void markRefunded() {
        this.status = Status.REFUNDED;
        this.updatedAt = Instant.now();
    }

    public String getId() { return id; }
    public String getOrderId() { return orderId; }
    public String getCustomerId() { return customerId; }
    public BigDecimal getAmount() { return amount; }
    public String getCurrency() { return currency; }
    public String getMethod() { return method; }
    public Status getStatus() { return status; }
    public String getGatewayTransactionId() { return gatewayTransactionId; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
