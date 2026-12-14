package com.quickcommerce.payment;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import jakarta.persistence.LockModeType;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface PaymentRepository extends JpaRepository<Payment, String> {
    Optional<Payment> findByOrderId(String orderId);
    Optional<Payment> findByIdAndCustomerId(String id, String customerId);
    List<Payment> findByOrderIdIn(Collection<String> orderIds);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Payment> findWithLockingById(String id);
}
