package com.quickcommerce.config;

import com.quickcommerce.catalog.Product;
import com.quickcommerce.catalog.ProductRepository;
import com.quickcommerce.inventory.Inventory;
import com.quickcommerce.inventory.InventoryRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.math.BigDecimal;
import java.util.List;

@Configuration
public class DemoDataSeeder {

    @Bean
    CommandLineRunner seedDemoData(ProductRepository products, InventoryRepository inventory) {
        return args -> {
            if (products.count() != 0) {
                return;
            }
            List<Product> sample = List.of(
                    new Product("Farm Fresh Milk 1L", "Dairy", "Pasteurized toned milk", new BigDecimal("68.00")),
                    new Product("Whole Wheat Bread", "Bakery", "Freshly baked whole wheat loaf", new BigDecimal("45.00")),
                    new Product("Bananas 6 pcs", "Fruits", "Naturally ripened bananas", new BigDecimal("42.00")),
                    new Product("Toor Dal 1kg", "Pantry", "Premium split pigeon peas", new BigDecimal("169.00")),
                    new Product("Dishwashing Liquid 500ml", "Household", "Lemon dishwashing liquid", new BigDecimal("99.00"))
            );
            products.saveAll(sample);
            for (Product product : sample) {
                inventory.save(new Inventory(product.getId(), "WH-BENGALURU-01", 100));
            }
        };
    }
}
