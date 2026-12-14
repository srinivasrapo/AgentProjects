package com.quickcommerce.ordering;

public enum OrderStatus {
    PAYMENT_PENDING,
    CONFIRMED,
    PICKING,
    PACKING,
    OUT_FOR_DELIVERY,
    DELIVERED,
    CANCELLED
}
