package com.quickcommerce.identity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "customer_addresses", indexes = @Index(name = "idx_address_customer", columnList = "customer_id"))
public class CustomerAddress {
    @Id
    private String id;

    @Column(name = "customer_id", nullable = false, length = 100)
    private String customerId;

    @Column(nullable = false, length = 50)
    private String label;

    @Column(nullable = false, length = 300)
    private String line1;

    @Column(length = 300)
    private String line2;

    @Column(nullable = false, length = 100)
    private String city;

    @Column(nullable = false, length = 20)
    private String postalCode;

    @Column(nullable = false, length = 20)
    private String contactPhone;

    @Column(nullable = false)
    private boolean defaultAddress;

    @Column(nullable = false)
    private Instant createdAt;

    protected CustomerAddress() {
    }

    public CustomerAddress(String customerId, AddressRequest request, boolean defaultAddress) {
        this.id = UUID.randomUUID().toString();
        this.customerId = customerId;
        this.label = request.label().trim();
        this.line1 = request.line1().trim();
        this.line2 = request.line2() == null ? null : request.line2().trim();
        this.city = request.city().trim();
        this.postalCode = request.postalCode().trim();
        this.contactPhone = request.contactPhone().trim();
        this.defaultAddress = defaultAddress;
        this.createdAt = Instant.now();
    }

    public void update(AddressRequest request) {
        this.label = request.label().trim();
        this.line1 = request.line1().trim();
        this.line2 = request.line2() == null ? null : request.line2().trim();
        this.city = request.city().trim();
        this.postalCode = request.postalCode().trim();
        this.contactPhone = request.contactPhone().trim();
    }

    public void setDefaultAddress(boolean value) { this.defaultAddress = value; }
    public String getId() { return id; }
    public String getCustomerId() { return customerId; }
    public String getLabel() { return label; }
    public String getLine1() { return line1; }
    public String getLine2() { return line2; }
    public String getCity() { return city; }
    public String getPostalCode() { return postalCode; }
    public String getContactPhone() { return contactPhone; }
    public boolean isDefaultAddress() { return defaultAddress; }
    public Instant getCreatedAt() { return createdAt; }
}
