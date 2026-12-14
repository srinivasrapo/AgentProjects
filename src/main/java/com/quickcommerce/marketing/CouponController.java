package com.quickcommerce.marketing;

import com.quickcommerce.common.ApiException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

@RestController
@RequestMapping("/api/v1")
public class CouponController {
    private final CouponRepository coupons;

    public CouponController(CouponRepository coupons) {
        this.coupons = coupons;
    }

    @GetMapping("/coupons")
    public List<Coupon> activeCoupons() {
        Instant now = Instant.now();
        return coupons.findByActiveTrueOrderByEndsAtAsc().stream()
                .filter(coupon -> coupon.getStartsAt().compareTo(now) <= 0 && coupon.getEndsAt().isAfter(now))
                .toList();
    }

    @PostMapping("/admin/coupons")
    @ResponseStatus(HttpStatus.CREATED)
    public Coupon create(@Valid @RequestBody CreateCoupon request) {
        String code = request.code().trim().toUpperCase();
        if (coupons.existsById(code)) {
            throw new ApiException(HttpStatus.CONFLICT, "Coupon code already exists");
        }
        if (!request.endsAt().isAfter(request.startsAt())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Coupon end time must be after its start time");
        }
        Coupon.Type type;
        try {
            type = Coupon.Type.valueOf(request.type().trim().toUpperCase());
        } catch (IllegalArgumentException exception) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Coupon type must be FIXED or PERCENT");
        }
        if (type == Coupon.Type.PERCENT && request.value().compareTo(new BigDecimal("100")) > 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Percentage coupon cannot exceed 100");
        }
        return coupons.save(new Coupon(code, type, request.value(), request.maxRedemptions(),
                request.startsAt(), request.endsAt()));
    }

    public record CreateCoupon(
            @NotBlank @Size(max = 40) @Pattern(regexp = "[A-Za-z0-9_-]+") String code,
            @NotBlank String type,
            @NotNull @DecimalMin(value = "0.01") @Digits(integer = 6, fraction = 2) BigDecimal value,
            @Min(1) @Max(10000000) int maxRedemptions,
            @NotNull Instant startsAt,
            @NotNull @Future Instant endsAt) {
    }
}
