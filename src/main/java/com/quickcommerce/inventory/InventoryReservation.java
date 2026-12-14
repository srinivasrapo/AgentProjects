package com.quickcommerce.inventory;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "inventory_reservations", indexes = {
        @Index(name = "idx_reservation_order", columnList = "order_id"),
        @Index(name = "idx_reservation_expiry", columnList = "status, expires_at")
})
public class InventoryReservation {
    public enum Status { RESERVED, COMMITTED, RELEASED }

    @Id
    private String id;

    @Column(name = "order_id", nullable = false, length = 36)
    private String orderId;

    @Column(nullable = false, length = 36)
    private String inventoryId;

    @Column(nullable = false, length = 36)
    private String productId;

    @Column(nullable = false)
    private int quantity;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Status status;

    protected InventoryReservation() {
    }

    public InventoryReservation(String orderId, Inventory inventory, int quantity, Instant expiresAt) {
        this.id = UUID.randomUUID().toString();
        this.orderId = orderId;
        this.inventoryId = inventory.getId();
        this.productId = inventory.getProductId();
        this.quantity = quantity;
        this.expiresAt = expiresAt;
        this.status = Status.RESERVED;
    }

    public void setStatus(Status status) { this.status = status; }
    public String getId() { return id; }
    public String getOrderId() { return orderId; }
    public String getInventoryId() { return inventoryId; }
    public String getProductId() { return productId; }
    public int getQuantity() { return quantity; }
    public Instant getExpiresAt() { return expiresAt; }
    public Status getStatus() { return status; }
}
