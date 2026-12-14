package com.quickcommerce.cart;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@Validated
@RequestMapping("/api/v1/cart")
public class CartController {
    private final CartService cart;

    public CartController(CartService cart) {
        this.cart = cart;
    }

    @GetMapping
    public List<CartService.CartLine> get(Authentication authentication) {
        return cart.get(authentication.getName());
    }

    @PutMapping("/items")
    public CartService.CartLine put(Authentication authentication, @Valid @RequestBody PutItem request) {
        return cart.put(authentication.getName(), request.productId(), request.quantity());
    }

    @DeleteMapping("/items/{productId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remove(Authentication authentication, @PathVariable String productId) {
        cart.remove(authentication.getName(), productId);
    }

    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void clear(Authentication authentication) {
        cart.clear(authentication.getName());
    }

    public record PutItem(@NotBlank String productId, @Min(1) @Max(500) int quantity) {
    }
}
