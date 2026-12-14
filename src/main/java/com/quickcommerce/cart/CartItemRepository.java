package com.quickcommerce.cart;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CartItemRepository extends JpaRepository<CartItem, String> {
    List<CartItem> findByCustomerIdOrderByUpdatedAtDesc(String customerId);
    Optional<CartItem> findByCustomerIdAndProductId(String customerId, String productId);
    void deleteByCustomerIdAndProductId(String customerId, String productId);
    void deleteByCustomerId(String customerId);
}
