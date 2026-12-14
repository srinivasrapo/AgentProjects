package com.quickcommerce.identity;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

import java.util.List;
import java.util.Optional;

public interface CustomerAddressRepository extends JpaRepository<CustomerAddress, String> {
    List<CustomerAddress> findByCustomerIdOrderByCreatedAtDesc(String customerId);
    Optional<CustomerAddress> findByIdAndCustomerId(String id, String customerId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    List<CustomerAddress> findWithLockingByCustomerId(String customerId);
}
