package com.quickcommerce.inventory;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;

import java.util.UUID;

@Entity
@Table(name = "inventory", uniqueConstraints = @UniqueConstraint(
        name = "uk_inventory_product_warehouse", columnNames = {"product_id", "warehouse_id"}))
public class Inventory {
    @Id
    private String id;

    @Column(nullable = false, length = 36)
    private String productId;

    @Column(nullable = false, length = 80)
    private String warehouseId;

    @Column(nullable = false)
    private int availableQty;

    @Column(nullable = false)
    private int reservedQty;

    @Column(nullable = false)
    private int soldQty;

    @Version
    private long version;

    protected Inventory() {
    }

    public Inventory(String productId, String warehouseId, int initialQty) {
        this.id = UUID.randomUUID().toString();
        this.productId = productId;
        this.warehouseId = warehouseId;
        this.availableQty = initialQty;
    }

    public void reserve(int quantity) {
        if (quantity <= 0 || availableQty < quantity) {
            throw new IllegalStateException("Inventory quantity is no longer available");
        }
        availableQty -= quantity;
        reservedQty += quantity;
    }

    public void release(int quantity) {
        if (quantity <= 0 || reservedQty < quantity) {
            throw new IllegalStateException("Reservation quantity is inconsistent");
        }
        reservedQty -= quantity;
        availableQty += quantity;
    }

    public void markSold(int quantity) {
        if (quantity <= 0 || reservedQty < quantity) {
            throw new IllegalStateException("Reservation quantity is inconsistent");
        }
        reservedQty -= quantity;
        soldQty += quantity;
    }

    public void addStock(int quantity) {
        if (availableQty + quantity < 0) {
            throw new IllegalArgumentException("Available stock cannot be negative");
        }
        availableQty += quantity;
    }

    public String getId() { return id; }
    public String getProductId() { return productId; }
    public String getWarehouseId() { return warehouseId; }
    public int getAvailableQty() { return availableQty; }
    public int getReservedQty() { return reservedQty; }
    public int getSoldQty() { return soldQty; }
    public long getVersion() { return version; }
}
