package com.quickcommerce.inventory;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface InventoryRepository extends JpaRepository<Inventory, String> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from Inventory i where i.productId = :productId and i.availableQty > 0 order by i.availableQty desc")
    List<Inventory> lockAvailableByProduct(@Param("productId") String productId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Inventory> findWithLockingById(String id);

    List<Inventory> findByProductIdOrderByWarehouseId(String productId);
    boolean existsByProductIdAndWarehouseId(String productId, String warehouseId);
}
