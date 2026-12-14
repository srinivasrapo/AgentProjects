package com.quickcommerce.marketing;

import com.quickcommerce.common.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;

@Service
public class CouponService {
    private final CouponRepository coupons;
    private final CouponUsageRepository usages;

    public CouponService(CouponRepository coupons, CouponUsageRepository usages) {
        this.coupons = coupons;
        this.usages = usages;
    }

    @Transactional
    public BigDecimal redeem(String rawCode, String customerId, String orderId, BigDecimal subtotal) {
        if (rawCode == null || rawCode.isBlank()) {
            return BigDecimal.ZERO.setScale(2);
        }
        String code = rawCode.trim().toUpperCase();
        Coupon coupon = coupons.findWithLockingByCode(code)
                .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "Coupon is invalid"));
        if (!coupon.isEligible(Instant.now())) {
            throw new ApiException(HttpStatus.CONFLICT, "Coupon is expired or has reached its redemption limit");
        }
        if (usages.existsByCouponCodeAndCustomerId(code, customerId)) {
            throw new ApiException(HttpStatus.CONFLICT, "Coupon has already been used by this customer");
        }
        BigDecimal discount = coupon.discount(subtotal);
        coupon.redeem();
        usages.save(new CouponUsage(code, customerId, orderId));
        coupons.save(coupon);
        return discount;
    }
}
