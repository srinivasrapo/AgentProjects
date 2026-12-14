package com.quickcommerce.inventory;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.HttpStatus;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@Validated
@RequestMapping("/api/v1")
public class InventoryController {
    private final InventoryService inventory;

    public InventoryController(InventoryService inventory) {
        this.inventory = inventory;
    }

    @GetMapping("/products/{productId}/inventory")
    public List<Inventory> byProduct(@PathVariable String productId) {
        return inventory.getByProduct(productId);
    }

    @PostMapping("/admin/inventory/adjustments")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void adjust(@Valid @RequestBody Adjustment request) {
        inventory.adjust(request.productId(), request.warehouseId(), request.change());
    }

    public record Adjustment(@NotBlank String productId, @NotBlank String warehouseId, @NotNull Integer change) {
    }
}
