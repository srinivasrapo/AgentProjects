package com.quickcommerce.ordering;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@RestController
@Validated
@RequestMapping("/api/v1")
public class OrderController {
    private final OrderService orders;
    private final OrderWorkflowService workflow;

    public OrderController(OrderService orders, OrderWorkflowService workflow) {
        this.orders = orders;
        this.workflow = workflow;
    }

    @PostMapping("/checkout")
    @ResponseStatus(HttpStatus.CREATED)
    public OrderRequests.OrderResponse checkout(Authentication authentication,
            @RequestHeader("Idempotency-Key") @NotBlank @Size(max = 100) String idempotencyKey,
            @Valid @RequestBody OrderRequests.Checkout request) {
        return orders.checkout(authentication.getName(), idempotencyKey, request);
    }

    @GetMapping("/orders")
    public org.springframework.data.domain.Page<OrderRequests.OrderResponse> history(
            Authentication authentication,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return orders.history(authentication.getName(), page, size);
    }

    @GetMapping("/orders/{orderId}")
    public OrderRequests.OrderResponse get(Authentication authentication, @PathVariable String orderId) {
        return orders.get(authentication.getName(), orderId);
    }

    @PostMapping("/orders/{orderId}/cancel")
    public OrderRequests.OrderResponse cancel(Authentication authentication, @PathVariable String orderId) {
        return orders.cancel(authentication.getName(), orderId);
    }

    @PutMapping("/admin/orders/{orderId}/status")
    public OrderRequests.OrderResponse transition(@PathVariable String orderId, @Valid @RequestBody StatusUpdate request) {
        OrderStatus status;
        try {
            status = OrderStatus.valueOf(request.status().trim().toUpperCase());
        } catch (IllegalArgumentException exception) {
            throw new com.quickcommerce.common.ApiException(HttpStatus.BAD_REQUEST, "Unknown order status");
        }
        workflow.transition(orderId, status);
        return orders.getForAdmin(orderId);
    }

    public record StatusUpdate(@NotBlank String status) {
    }
}
