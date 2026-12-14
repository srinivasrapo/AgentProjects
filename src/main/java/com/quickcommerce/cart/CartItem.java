package com.quickcommerce.cart;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "cart_items", uniqueConstraints = @UniqueConstraint(
        name = "uk_cart_customer_product", columnNames = {"customerId", "productId"}))
public class CartItem {
    @Id
    private String id;

    @Column(nullable = false, length = 100)
    private String customerId;

    @Column(nullable = false, length = 36)
    private String productId;

    @Column(nullable = false)
    private int quantity;

    @Column(nullable = false)
    private Instant updatedAt;

    protected CartItem() {
    }

    public CartItem(String customerId, String productId, int quantity) {
        this.id = UUID.randomUUID().toString();
        this.customerId = customerId;
        this.productId = productId;
        this.quantity = quantity;
        this.updatedAt = Instant.now();
    }

    public void setQuantity(int quantity) {
        this.quantity = quantity;
        this.updatedAt = Instant.now();
    }

    public String getId() { return id; }
    public String getCustomerId() { return customerId; }
    public String getProductId() { return productId; }
    public int getQuantity() { return quantity; }
    public Instant getUpdatedAt() { return updatedAt; }
}
