package com.quickcommerce.ordering;

import com.quickcommerce.cart.CartItemRepository;
import com.quickcommerce.catalog.Product;
import com.quickcommerce.catalog.ProductRepository;
import com.quickcommerce.common.ApiException;
import com.quickcommerce.events.OutboxService;
import com.quickcommerce.inventory.InventoryService;
import com.quickcommerce.marketing.CouponService;
import com.quickcommerce.payment.Payment;
import com.quickcommerce.payment.PaymentRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

@Service
public class OrderService {
    private static final int RESERVATION_MINUTES = 15;
    private final OrderRepository orders;
    private final CartItemRepository cartItems;
    private final ProductRepository products;
    private final InventoryService inventory;
    private final PaymentRepository payments;
    private final OrderWorkflowService workflow;
    private final CouponService coupons;
    private final OutboxService outbox;

    public OrderService(OrderRepository orders, CartItemRepository cartItems, ProductRepository products,
                        InventoryService inventory, PaymentRepository payments, OrderWorkflowService workflow,
                        CouponService coupons, OutboxService outbox) {
        this.orders = orders;
        this.cartItems = cartItems;
        this.products = products;
        this.inventory = inventory;
        this.payments = payments;
        this.workflow = workflow;
        this.coupons = coupons;
        this.outbox = outbox;
    }

    @Transactional
    public OrderRequests.OrderResponse checkout(String customerId, String key, OrderRequests.Checkout request) {
        Order existing = orders.findByCustomerIdAndIdempotencyKey(customerId, key).orElse(null);
        if (existing != null) {
            return response(existing);
        }
        String method = request.paymentMethod().trim().toUpperCase();
        if (!method.equals("COD") && !method.equals("ONLINE")) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "paymentMethod must be COD or ONLINE");
        }
        var cart = cartItems.findByCustomerIdOrderByUpdatedAtDesc(customerId);
        if (cart.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Cannot checkout an empty cart");
        }
        Instant expiresAt = Instant.now().plus(RESERVATION_MINUTES, ChronoUnit.MINUTES);
        BigDecimal subtotal = BigDecimal.ZERO;
        List<Product> orderProducts = cart.stream().map(item -> {
            Product product = products.findById(item.getProductId()).filter(Product::isActive)
                    .orElseThrow(() -> new ApiException(HttpStatus.CONFLICT,
                            "Cart contains a product that is no longer available: " + item.getProductId()));
            return product;
        }).toList();
        for (int i = 0; i < cart.size(); i++) {
            var item = cart.get(i);
            Product product = orderProducts.get(i);
            subtotal = subtotal.add(product.getPrice().multiply(BigDecimal.valueOf(item.getQuantity())));
        }
        if (subtotal.compareTo(new BigDecimal("1000000.00")) > 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Order total exceeds the supported limit");
        }
        String normalizedAddress = request.deliveryAddress().trim();
        if (normalizedAddress.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Delivery address is required");
        }
        OrderStatus initialStatus = method.equals("COD") ? OrderStatus.CONFIRMED : OrderStatus.PAYMENT_PENDING;
        String couponCode = request.couponCode() == null || request.couponCode().isBlank()
                ? null : request.couponCode().trim().toUpperCase();
        Order order = new Order(customerId, key, normalizedAddress, method, couponCode, subtotal,
                BigDecimal.ZERO.setScale(2), subtotal, expiresAt, initialStatus);
        for (int i = 0; i < cart.size(); i++) {
            var item = cart.get(i);
            Product product = orderProducts.get(i);
            inventory.reserve(order.getId(), product.getId(), item.getQuantity(), expiresAt);
            order.addItem(product.getId(), product.getName(), item.getQuantity(), product.getPrice());
        }
        BigDecimal discount = coupons.redeem(couponCode, customerId, order.getId(), subtotal);
        BigDecimal total = subtotal.subtract(discount);
        order.setTotals(discount, total);
        order = orders.save(order);
        Payment payment = payments.save(new Payment(order.getId(), customerId, order.getTotal(), method));
        outbox.record("order", order.getId(), "order-created",
                new OrderEvent(order.getId(), customerId, order.getStatus(), order.getTotal(), Instant.now()));
        cartItems.deleteByCustomerId(customerId);
        return OrderRequests.OrderResponse.from(order, payment);
    }

    @Transactional(readOnly = true)
    public OrderRequests.OrderResponse get(String customerId, String orderId) {
        return response(orders.findByIdAndCustomerId(orderId, customerId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Order not found")));
    }

    @Transactional(readOnly = true)
    public Page<OrderRequests.OrderResponse> history(String customerId, int page, int size) {
        PageRequest request = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<Order> result = orders.findByCustomerIdOrderByCreatedAtDesc(customerId, request);
        List<String> orderIds = result.getContent().stream().map(Order::getId).toList();
        var paymentByOrder = payments.findByOrderIdIn(orderIds).stream()
                .collect(java.util.stream.Collectors.toMap(Payment::getOrderId, payment -> payment));
        return new PageImpl<>(result.getContent().stream()
                .map(order -> OrderRequests.OrderResponse.from(order, requirePayment(order, paymentByOrder)))
                .toList(), request, result.getTotalElements());
    }

    @Transactional
    public OrderRequests.OrderResponse cancel(String customerId, String orderId) {
        Order order = orders.findByIdAndCustomerId(orderId, customerId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Order not found"));
        if (order.getStatus() == OrderStatus.CANCELLED) {
            return response(order);
        }
        if (order.getStatus() == OrderStatus.PAYMENT_PENDING) {
            payments.findByOrderId(orderId)
                    .flatMap(payment -> payments.findWithLockingById(payment.getId()))
                    .filter(payment -> payment.getStatus() == Payment.Status.INITIATED)
                    .ifPresent(payment -> {
                        payment.fail("cancelled-by-customer");
                        payments.save(payment);
                    });
            Order cancelled = workflow.paymentFailed(orderId);
            return response(cancelled);
        }
        Payment payment = payments.findByOrderId(orderId).orElse(null);
        if (payment != null && (payment.getStatus() == Payment.Status.SUCCEEDED
                || payment.getStatus() == Payment.Status.REFUND_REQUIRED)) {
            throw new ApiException(HttpStatus.CONFLICT, "Paid orders require the refund workflow before cancellation");
        }
        return response(workflow.transition(orderId, OrderStatus.CANCELLED));
    }

    @Transactional(readOnly = true)
    public OrderRequests.OrderResponse getForAdmin(String orderId) {
        Order order = orders.findById(orderId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Order not found"));
        return response(order);
    }

    @Transactional
    public void expirePendingOrders() {
        Instant now = Instant.now();
        List<Order> expired = orders.findTop500ByStatusAndReservationExpiresAtBeforeOrderByReservationExpiresAt(
                OrderStatus.PAYMENT_PENDING, now);
        for (Order order : expired) {
            payments.findByOrderId(order.getId())
                    .flatMap(payment -> payments.findWithLockingById(payment.getId()))
                    .filter(payment -> payment.getStatus() == Payment.Status.INITIATED)
                    .ifPresent(payment -> {
                        payment.fail("reservation-expired");
                        payments.save(payment);
                    });
            workflow.paymentFailed(order.getId());
        }
    }

    public record OrderEvent(String orderId, String customerId, OrderStatus status,
                             BigDecimal total, Instant occurredAt) {
    }

    private OrderRequests.OrderResponse response(Order order) {
        Payment payment = payments.findByOrderId(order.getId())
                .orElseThrow(() -> new IllegalStateException("Payment missing for order " + order.getId()));
        return OrderRequests.OrderResponse.from(order, payment);
    }

    private Payment requirePayment(Order order, java.util.Map<String, Payment> paymentByOrder) {
        Payment payment = paymentByOrder.get(order.getId());
        if (payment == null) {
            throw new IllegalStateException("Payment missing for order " + order.getId());
        }
        return payment;
    }
}
