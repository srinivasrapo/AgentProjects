package com.quickcommerce.ordering;

import com.quickcommerce.cart.CartService;
import com.quickcommerce.catalog.Product;
import com.quickcommerce.catalog.ProductRepository;
import com.quickcommerce.common.ApiException;
import com.quickcommerce.events.OutboxEventRepository;
import com.quickcommerce.inventory.Inventory;
import com.quickcommerce.inventory.InventoryRepository;
import com.quickcommerce.inventory.InventoryReservation;
import com.quickcommerce.inventory.InventoryReservationRepository;
import com.quickcommerce.marketing.Coupon;
import com.quickcommerce.marketing.CouponRepository;
import com.quickcommerce.marketing.CouponService;
import com.quickcommerce.marketing.CouponUsageRepository;
import com.quickcommerce.payment.PaymentRepository;
import com.quickcommerce.payment.Payment;
import com.quickcommerce.payment.PaymentWorkflowService;
import com.quickcommerce.payment.Refund;
import com.quickcommerce.payment.RefundRepository;
import com.quickcommerce.payment.RefundService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
class OrderServiceIntegrationTest {
    @Autowired private ProductRepository products;
    @Autowired private InventoryRepository inventory;
    @Autowired private InventoryReservationRepository reservations;
    @Autowired private CartService cart;
    @Autowired private OrderService orders;
    @Autowired private OrderRepository orderRepository;
    @Autowired private PaymentRepository payments;
    @Autowired private PaymentWorkflowService paymentWorkflow;
    @Autowired private OrderWorkflowService orderWorkflow;
    @Autowired private CouponRepository coupons;
    @Autowired private CouponUsageRepository couponUsages;
    @Autowired private CouponService couponService;
    @Autowired private RefundRepository refunds;
    @Autowired private RefundService refundService;
    @Autowired private OutboxEventRepository outboxEvents;

    @BeforeEach
    void cleanMutableData() {
        reservations.deleteAll();
        outboxEvents.deleteAll();
        refunds.deleteAll();
        payments.deleteAll();
        orderRepository.deleteAll();
        couponUsages.deleteAll();
        coupons.deleteAll();
        cart.clear("customer");
    }

    @Test
    void checkoutIsIdempotentAndCancellationRestoresReservedStock() {
        Product product = new Product("Test apples", "Fruit", "Test item", new BigDecimal("3.75"));
        products.save(product);
        Inventory stock = inventory.save(new Inventory(product.getId(), "WH-1", 3));
        cart.put("customer", product.getId(), 2);

        OrderRequests.OrderResponse first = orders.checkout("customer", "checkout-key-1",
                new OrderRequests.Checkout("12 Market Street, Bengaluru", "COD", null));
        OrderRequests.OrderResponse retry = orders.checkout("customer", "checkout-key-1",
                new OrderRequests.Checkout("ignored on idempotent retry", "COD", null));

        assertThat(retry.id()).isEqualTo(first.id());
        assertThat(orderRepository.count()).isEqualTo(1);
        assertThat(outboxEvents.countByPublishedAtIsNull()).isEqualTo(1);
        assertThat(inventory.findById(stock.getId()).orElseThrow().getAvailableQty()).isEqualTo(1);
        assertThat(inventory.findById(stock.getId()).orElseThrow().getReservedQty()).isEqualTo(2);

        orders.cancel("customer", first.id());

        Inventory restored = inventory.findById(stock.getId()).orElseThrow();
        assertThat(restored.getAvailableQty()).isEqualTo(3);
        assertThat(restored.getReservedQty()).isZero();
        assertThat(orderRepository.findById(first.id()).orElseThrow().getStatus()).isEqualTo(OrderStatus.CANCELLED);
    }

    @Test
    void insufficientInventoryRollsBackTheWholeCheckoutAndKeepsCart() {
        Product product = products.save(new Product("Limited item", "Pantry", "Only one", new BigDecimal("8.00")));
        inventory.save(new Inventory(product.getId(), "WH-1", 1));
        cart.put("customer", product.getId(), 2);

        assertThatThrownBy(() -> orders.checkout("customer", "checkout-key-2",
                new OrderRequests.Checkout("12 Market Street, Bengaluru", "COD", null)))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("Insufficient inventory");

        assertThat(orderRepository.count()).isZero();
        assertThat(reservations.count()).isZero();
        assertThat(outboxEvents.count()).isZero();
        assertThat(cart.get("customer")).hasSize(1);
        assertThat(inventory.findByProductIdOrderByWarehouseId(product.getId()).get(0).getAvailableQty()).isEqualTo(1);
    }

    @Test
    void couponCannotBeRedeemedTwiceByTheSameCustomer() {
        Instant now = Instant.now();
        coupons.save(new Coupon("WELCOME", Coupon.Type.PERCENT, new BigDecimal("20"),
                100, now.minus(1, ChronoUnit.MINUTES), now.plus(1, ChronoUnit.DAYS)));

        BigDecimal discount = couponService.redeem("welcome", "customer", "order-1", new BigDecimal("100.00"));

        assertThat(discount).isEqualByComparingTo("20.00");
        assertThatThrownBy(() -> couponService.redeem("WELCOME", "customer", "order-2", new BigDecimal("100.00")))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("already been used");
    }

    @Test
    void onlinePaymentCallbackIsIdempotentAndDeliveryConsumesReservedStock() {
        Product product = products.save(new Product("Paid order item", "Pantry", "Test item", new BigDecimal("12.00")));
        Inventory stock = inventory.save(new Inventory(product.getId(), "WH-1", 2));
        cart.put("customer", product.getId(), 2);

        OrderRequests.OrderResponse placed = orders.checkout("customer", "checkout-online-1",
                new OrderRequests.Checkout("12 Market Street, Bengaluru", "ONLINE", null));
        Payment payment = payments.findByOrderId(placed.id()).orElseThrow();

        paymentWorkflow.process(payment.getId(), "gateway-tx-1", "SUCCESS");
        paymentWorkflow.process(payment.getId(), "gateway-tx-1", "SUCCESS");

        assertThat(orderRepository.findById(placed.id()).orElseThrow().getStatus()).isEqualTo(OrderStatus.CONFIRMED);
        assertThat(payments.findById(payment.getId()).orElseThrow().getStatus()).isEqualTo(Payment.Status.SUCCEEDED);
        assertThat(outboxEvents.count()).isEqualTo(3);
        assertThat(inventory.findById(stock.getId()).orElseThrow().getReservedQty()).isEqualTo(2);

        orderWorkflow.transition(placed.id(), OrderStatus.PICKING);
        orderWorkflow.transition(placed.id(), OrderStatus.PACKING);
        orderWorkflow.transition(placed.id(), OrderStatus.OUT_FOR_DELIVERY);
        orderWorkflow.transition(placed.id(), OrderStatus.DELIVERED);

        Inventory sold = inventory.findById(stock.getId()).orElseThrow();
        assertThat(sold.getReservedQty()).isZero();
        assertThat(sold.getSoldQty()).isEqualTo(2);
    }

    @Test
    void latePaymentAfterCancellationCreatesRefundAndCanBeSettledIdempotently() {
        Product product = products.save(new Product("Cancelled order item", "Pantry", "Test item", new BigDecimal("9.00")));
        inventory.save(new Inventory(product.getId(), "WH-1", 1));
        cart.put("customer", product.getId(), 1);
        OrderRequests.OrderResponse placed = orders.checkout("customer", "checkout-online-cancel",
                new OrderRequests.Checkout("12 Market Street, Bengaluru", "ONLINE", null));
        Payment payment = payments.findByOrderId(placed.id()).orElseThrow();

        orders.cancel("customer", placed.id());
        Payment lateSuccess = paymentWorkflow.process(payment.getId(), "gateway-tx-late", "SUCCESS");
        Refund refund = refunds.findByPaymentId(payment.getId()).orElseThrow();

        assertThat(lateSuccess.getStatus()).isEqualTo(Payment.Status.REFUND_REQUIRED);
        assertThat(refund.getStatus()).isEqualTo(Refund.Status.REQUESTED);
        assertThat(refund.getAmount()).isEqualByComparingTo("9.00");

        refundService.complete(refund.getId());
        refundService.complete(refund.getId());

        assertThat(payments.findById(payment.getId()).orElseThrow().getStatus()).isEqualTo(Payment.Status.REFUNDED);
        assertThat(refunds.findByPaymentId(payment.getId()).orElseThrow().getStatus()).isEqualTo(Refund.Status.COMPLETED);
    }
}
