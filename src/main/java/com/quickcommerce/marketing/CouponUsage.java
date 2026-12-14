package com.quickcommerce.marketing;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "coupon_usage", uniqueConstraints = @UniqueConstraint(
        name = "uk_coupon_customer", columnNames = {"coupon_code", "customer_id"}))
public class CouponUsage {
    @Id
    private String id;

    @Column(name = "coupon_code", nullable = false, length = 40)
    private String couponCode;

    @Column(name = "customer_id", nullable = false, length = 100)
    private String customerId;

    @Column(name = "order_id", nullable = false, length = 36)
    private String orderId;

    @Column(nullable = false)
    private Instant redeemedAt;

    protected CouponUsage() {
    }

    public CouponUsage(String couponCode, String customerId, String orderId) {
        this.id = UUID.randomUUID().toString();
        this.couponCode = couponCode;
        this.customerId = customerId;
        this.orderId = orderId;
        this.redeemedAt = Instant.now();
    }
}
