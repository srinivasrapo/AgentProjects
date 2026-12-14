package com.quickcommerce.ordering;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "orders",
        uniqueConstraints = @UniqueConstraint(name = "uk_order_customer_idempotency", columnNames = {"customer_id", "idempotency_key"}),
        indexes = @Index(name = "idx_order_customer_created", columnList = "customer_id, created_at"))
public class Order {
    @Id
    private String id;

    @Column(nullable = false, length = 100)
    private String customerId;

    @Column(nullable = false, length = 100)
    private String idempotencyKey;

    @Column(nullable = false, length = 500)
    private String deliveryAddress;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private OrderStatus status;

    @Column(nullable = false, length = 24)
    private String paymentMethod;

    @Column(length = 40)
    private String couponCode;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal subtotal;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal discount;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal total;

    @Column(nullable = false)
    private Instant createdAt;

    @Column(nullable = false)
    private Instant reservationExpiresAt;

    @Version
    private long version;

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<OrderItem> items = new ArrayList<>();

    protected Order() {
    }

    public Order(String customerId, String idempotencyKey, String deliveryAddress, String paymentMethod,
                 String couponCode,
                 BigDecimal subtotal, BigDecimal discount, BigDecimal total, Instant reservationExpiresAt,
                 OrderStatus status) {
        this.id = UUID.randomUUID().toString();
        this.customerId = customerId;
        this.idempotencyKey = idempotencyKey;
        this.deliveryAddress = deliveryAddress;
        this.paymentMethod = paymentMethod;
        this.couponCode = couponCode;
        this.subtotal = subtotal;
        this.discount = discount;
        this.total = total;
        this.reservationExpiresAt = reservationExpiresAt;
        this.status = status;
        this.createdAt = Instant.now();
    }

    public void addItem(String productId, String productName, int quantity, BigDecimal unitPrice) {
        items.add(new OrderItem(this, productId, productName, quantity, unitPrice));
    }

    public void setStatus(OrderStatus status) { this.status = status; }
    public void setTotals(BigDecimal discount, BigDecimal total) {
        this.discount = discount;
        this.total = total;
    }
    public String getId() { return id; }
    public String getCustomerId() { return customerId; }
    public String getIdempotencyKey() { return idempotencyKey; }
    public String getDeliveryAddress() { return deliveryAddress; }
    public OrderStatus getStatus() { return status; }
    public String getPaymentMethod() { return paymentMethod; }
    public String getCouponCode() { return couponCode; }
    public BigDecimal getSubtotal() { return subtotal; }
    public BigDecimal getDiscount() { return discount; }
    public BigDecimal getTotal() { return total; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getReservationExpiresAt() { return reservationExpiresAt; }
    public long getVersion() { return version; }
    public List<OrderItem> getItems() { return items; }
}
