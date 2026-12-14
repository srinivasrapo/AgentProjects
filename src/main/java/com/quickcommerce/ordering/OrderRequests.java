package com.quickcommerce.ordering;

import com.quickcommerce.payment.Payment;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public final class OrderRequests {
    private OrderRequests() {
    }

    public record Checkout(
            @NotBlank @Size(max = 500) String deliveryAddress,
            @NotBlank String paymentMethod,
            @Size(max = 40) String couponCode) {
    }

    public record OrderItemResponse(String productId, String productName, int quantity, java.math.BigDecimal unitPrice) {
    }

    public record OrderResponse(
            String id,
            OrderStatus status,
            String paymentMethod,
            String paymentId,
            Payment.Status paymentStatus,
            String couponCode,
            String deliveryAddress,
            java.math.BigDecimal subtotal,
            java.math.BigDecimal discount,
            java.math.BigDecimal total,
            java.time.Instant createdAt,
            java.time.Instant reservationExpiresAt,
            java.util.List<OrderItemResponse> items) {
        static OrderResponse from(Order order, Payment payment) {
            return new OrderResponse(order.getId(), order.getStatus(), order.getPaymentMethod(),
                    payment.getId(), payment.getStatus(),
                    order.getCouponCode(), order.getDeliveryAddress(), order.getSubtotal(), order.getDiscount(), order.getTotal(),
                    order.getCreatedAt(), order.getReservationExpiresAt(),
                    order.getItems().stream().map(item -> new OrderItemResponse(item.getProductId(),
                            item.getProductName(), item.getQuantity(), item.getUnitPrice())).toList());
        }
    }
}
