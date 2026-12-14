package com.quickcommerce.catalog;

import com.quickcommerce.common.ApiException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.HttpStatus;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@Validated
@RequestMapping("/api/v1")
public class ProductController {
    private final ProductRepository products;

    public ProductController(ProductRepository products) {
        this.products = products;
    }

    @GetMapping("/products")
    public List<Product> list() {
        return products.findByActiveTrueOrderByNameAsc();
    }

    @GetMapping("/categories")
    public List<String> categories() {
        return products.findByActiveTrueOrderByNameAsc().stream()
                .map(Product::getCategory).distinct().sorted().toList();
    }

    @GetMapping("/search")
    public List<Product> search(@RequestParam @NotBlank String q) {
        return products.search(q.trim());
    }

    @GetMapping("/products/{id}")
    public Product get(@PathVariable String id) {
        return products.findById(id).filter(Product::isActive)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Product not found"));
    }

    @PostMapping("/admin/products")
    @ResponseStatus(HttpStatus.CREATED)
    public Product create(@Valid @RequestBody ProductRequests.Upsert request) {
        return products.save(new Product(request.name().trim(), request.category().trim(),
                request.description(), request.price(), request.active()));
    }

    @PutMapping("/admin/products/{id}")
    public Product update(@PathVariable String id, @Valid @RequestBody ProductRequests.Upsert request) {
        Product product = products.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Product not found"));
        product.update(request.name().trim(), request.category().trim(), request.description(),
                request.price(), request.active());
        return products.save(product);
    }
}
