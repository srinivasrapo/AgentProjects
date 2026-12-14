package com.quickcommerce.ordering;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class ReservationExpiryJob {
    private final OrderService orders;

    public ReservationExpiryJob(OrderService orders) {
        this.orders = orders;
    }

    @Scheduled(fixedDelayString = "${app.inventory.expiry-scan-ms:60000}")
    public void expireUnpaidOrders() {
        orders.expirePendingOrders();
    }
}
