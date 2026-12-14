package com.quickcommerce.ordering;

import com.quickcommerce.common.ApiException;
import com.quickcommerce.events.OutboxService;
import com.quickcommerce.inventory.InventoryService;
import com.quickcommerce.payment.Payment;
import com.quickcommerce.payment.PaymentRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OrderWorkflowService {
    private final OrderRepository orders;
    private final InventoryService inventory;
    private final PaymentRepository payments;
    private final OutboxService outbox;

    public OrderWorkflowService(OrderRepository orders, InventoryService inventory, PaymentRepository payments,
                                OutboxService outbox) {
        this.orders = orders;
        this.inventory = inventory;
        this.payments = payments;
        this.outbox = outbox;
    }

    @Transactional
    public Order paymentSucceeded(String orderId) {
        Order order = lock(orderId);
        if (order.getStatus() == OrderStatus.CONFIRMED) {
            return order;
        }
        if (order.getStatus() != OrderStatus.PAYMENT_PENDING) {
            throw new ApiException(HttpStatus.CONFLICT, "Order is not awaiting payment");
        }
        order.setStatus(OrderStatus.CONFIRMED);
        recordStatusEvent(order);
        return orders.save(order);
    }

    @Transactional
    public Order paymentFailed(String orderId) {
        Order order = lock(orderId);
        if (order.getStatus() == OrderStatus.CANCELLED) {
            return order;
        }
        if (order.getStatus() != OrderStatus.PAYMENT_PENDING) {
            throw new ApiException(HttpStatus.CONFLICT, "Order is not awaiting payment");
        }
        inventory.release(orderId);
        order.setStatus(OrderStatus.CANCELLED);
        recordStatusEvent(order);
        return orders.save(order);
    }

    @Transactional
    public Order transition(String orderId, OrderStatus nextStatus) {
        Order order = lock(orderId);
        boolean allowed = switch (order.getStatus()) {
            case CONFIRMED -> nextStatus == OrderStatus.PICKING || nextStatus == OrderStatus.CANCELLED;
            case PICKING -> nextStatus == OrderStatus.PACKING || nextStatus == OrderStatus.CANCELLED;
            case PACKING -> nextStatus == OrderStatus.OUT_FOR_DELIVERY || nextStatus == OrderStatus.CANCELLED;
            case OUT_FOR_DELIVERY -> nextStatus == OrderStatus.DELIVERED;
            default -> false;
        };
        if (!allowed) {
            throw new ApiException(HttpStatus.CONFLICT,
                    "Order cannot move from " + order.getStatus() + " to " + nextStatus);
        }
        if (nextStatus == OrderStatus.CANCELLED) {
            Payment payment = payments.findByOrderId(orderId).orElse(null);
            if (payment != null && (payment.getStatus() == Payment.Status.SUCCEEDED
                    || payment.getStatus() == Payment.Status.REFUND_REQUIRED)) {
                throw new ApiException(HttpStatus.CONFLICT, "Paid orders require a completed refund before cancellation");
            }
            inventory.release(orderId);
        } else if (nextStatus == OrderStatus.DELIVERED) {
            inventory.commit(orderId);
        }
        order.setStatus(nextStatus);
        recordStatusEvent(order);
        return orders.save(order);
    }

    private void recordStatusEvent(Order order) {
        String eventType = "order-" + order.getStatus().name().toLowerCase();
        outbox.record("order", order.getId(), eventType,
                new OrderService.OrderEvent(order.getId(), order.getCustomerId(), order.getStatus(),
                        order.getTotal(), java.time.Instant.now()));
    }

    private Order lock(String orderId) {
        return orders.findWithLockingById(orderId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Order not found"));
    }
}
