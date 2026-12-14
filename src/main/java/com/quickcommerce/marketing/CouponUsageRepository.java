package com.quickcommerce.marketing;

import org.springframework.data.jpa.repository.JpaRepository;

public interface CouponUsageRepository extends JpaRepository<CouponUsage, String> {
    boolean existsByCouponCodeAndCustomerId(String couponCode, String customerId);
}
