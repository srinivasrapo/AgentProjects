package com.quickcommerce.inventory;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;

public interface InventoryReservationRepository extends JpaRepository<InventoryReservation, String> {
    List<InventoryReservation> findByOrderIdAndStatus(String orderId, InventoryReservation.Status status);
    List<InventoryReservation> findTop500ByStatusAndExpiresAtBeforeOrderByExpiresAt(
            InventoryReservation.Status status, Instant expiresAt);
}
