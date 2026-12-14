package com.quickcommerce.marketing;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "coupons")
public class Coupon {
    public enum Type { FIXED, PERCENT }

    @Id
    @Column(length = 40)
    private String code;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 12)
    private Type type;

    @Column(name = "coupon_value", nullable = false, precision = 8, scale = 2)
    private BigDecimal value;

    @Column(nullable = false)
    private int maxRedemptions;

    @Column(nullable = false)
    private int redeemedCount;

    @Column(nullable = false)
    private Instant startsAt;

    @Column(nullable = false)
    private Instant endsAt;

    @Column(nullable = false)
    private boolean active;

    @Version
    private long version;

    protected Coupon() {
    }

    public Coupon(String code, Type type, BigDecimal value, int maxRedemptions, Instant startsAt, Instant endsAt) {
        this.code = code.trim().toUpperCase();
        this.type = type;
        this.value = value;
        this.maxRedemptions = maxRedemptions;
        this.startsAt = startsAt;
        this.endsAt = endsAt;
        this.active = true;
    }

    public boolean isEligible(Instant now) {
        return active && startsAt.compareTo(now) <= 0 && endsAt.compareTo(now) > 0
                && redeemedCount < maxRedemptions;
    }

    public BigDecimal discount(BigDecimal subtotal) {
        BigDecimal amount = type == Type.FIXED
                ? value
                : subtotal.multiply(value).divide(new BigDecimal("100"), 2, java.math.RoundingMode.HALF_UP);
        return amount.min(subtotal).setScale(2, java.math.RoundingMode.HALF_UP);
    }

    public void redeem() {
        redeemedCount++;
    }

    public String getCode() { return code; }
    public Type getType() { return type; }
    public BigDecimal getValue() { return value; }
    public int getMaxRedemptions() { return maxRedemptions; }
    public int getRedeemedCount() { return redeemedCount; }
    public Instant getStartsAt() { return startsAt; }
    public Instant getEndsAt() { return endsAt; }
    public boolean isActive() { return active; }
}
