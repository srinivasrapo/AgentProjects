package com.quickcommerce.ordering;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface OrderRepository extends JpaRepository<Order, String> {
    Optional<Order> findByCustomerIdAndIdempotencyKey(String customerId, String idempotencyKey);
    Optional<Order> findByIdAndCustomerId(String id, String customerId);
    Page<Order> findByCustomerIdOrderByCreatedAtDesc(String customerId, Pageable pageable);
    List<Order> findTop500ByStatusAndReservationExpiresAtBeforeOrderByReservationExpiresAt(
            OrderStatus status, Instant expiresAt);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Order> findWithLockingById(String id);
}
