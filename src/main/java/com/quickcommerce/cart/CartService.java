package com.quickcommerce.cart;

import com.quickcommerce.catalog.Product;
import com.quickcommerce.catalog.ProductRepository;
import com.quickcommerce.common.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class CartService {
    private static final int MAX_QUANTITY_PER_PRODUCT = 500;
    private static final int MAX_DISTINCT_PRODUCTS = 500;

    private final CartItemRepository items;
    private final ProductRepository products;

    public CartService(CartItemRepository items, ProductRepository products) {
        this.items = items;
        this.products = products;
    }

    @Transactional(readOnly = true)
    public List<CartLine> get(String customerId) {
        return items.findByCustomerIdOrderByUpdatedAtDesc(customerId).stream()
                .map(item -> {
                    Product product = products.findById(item.getProductId())
                            .filter(Product::isActive)
                            .orElseThrow(() -> new ApiException(HttpStatus.CONFLICT,
                                    "Cart contains a product that is no longer available: " + item.getProductId()));
                    return new CartLine(product.getId(), product.getName(), product.getPrice(), item.getQuantity());
                }).toList();
    }

    @Transactional
    public CartLine put(String customerId, String productId, int quantity) {
        if (quantity < 1 || quantity > MAX_QUANTITY_PER_PRODUCT) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Quantity must be between 1 and " + MAX_QUANTITY_PER_PRODUCT);
        }
        Product product = products.findById(productId).filter(Product::isActive)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Product not found"));
        var existing = items.findByCustomerIdAndProductId(customerId, productId);
        if (existing.isEmpty() && items.findByCustomerIdOrderByUpdatedAtDesc(customerId).size() >= MAX_DISTINCT_PRODUCTS) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Cart cannot contain more than 500 products");
        }
        CartItem item = existing.orElseGet(() -> new CartItem(customerId, productId, quantity));
        item.setQuantity(quantity);
        items.save(item);
        return new CartLine(product.getId(), product.getName(), product.getPrice(), item.getQuantity());
    }

    @Transactional
    public void remove(String customerId, String productId) {
        items.deleteByCustomerIdAndProductId(customerId, productId);
    }

    @Transactional
    public void clear(String customerId) {
        items.deleteByCustomerId(customerId);
    }

    public record CartLine(String productId, String name, java.math.BigDecimal unitPrice, int quantity) {
    }
}
