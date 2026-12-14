package com.quickcommerce.inventory;

import com.quickcommerce.common.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Service
public class InventoryService {
    private final InventoryRepository inventory;
    private final InventoryReservationRepository reservations;

    public InventoryService(InventoryRepository inventory, InventoryReservationRepository reservations) {
        this.inventory = inventory;
        this.reservations = reservations;
    }

    @Transactional
    public void reserve(String orderId, String productId, int quantity, Instant expiresAt) {
        int remaining = quantity;
        List<Inventory> locations = inventory.lockAvailableByProduct(productId);
        for (Inventory location : locations) {
            int allocated = Math.min(remaining, location.getAvailableQty());
            if (allocated > 0) {
                location.reserve(allocated);
                reservations.save(new InventoryReservation(orderId, location, allocated, expiresAt));
                remaining -= allocated;
            }
            if (remaining == 0) {
                return;
            }
        }
        throw new ApiException(HttpStatus.CONFLICT, "Insufficient inventory for product " + productId);
    }

    @Transactional
    public void release(String orderId) {
        updateReservations(orderId, InventoryReservation.Status.RELEASED, false);
    }

    @Transactional
    public void commit(String orderId) {
        updateReservations(orderId, InventoryReservation.Status.COMMITTED, true);
    }

    @Transactional
    public void adjust(String productId, String warehouseId, int change) {
        if (change == 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Stock adjustment cannot be zero");
        }
        Inventory row;
        if (inventory.existsByProductIdAndWarehouseId(productId, warehouseId)) {
            row = inventory.findByProductIdOrderByWarehouseId(productId).stream()
                    .filter(item -> item.getWarehouseId().equals(warehouseId))
                    .findFirst()
                    .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Inventory record not found"));
            row = inventory.findWithLockingById(row.getId())
                    .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Inventory record not found"));
            try {
                row.addStock(change);
            } catch (IllegalArgumentException exception) {
                throw new ApiException(HttpStatus.CONFLICT, exception.getMessage());
            }
        } else {
            if (change < 0) {
                throw new ApiException(HttpStatus.CONFLICT, "Cannot remove stock from an unknown warehouse record");
            }
            row = new Inventory(productId, warehouseId, change);
        }
        inventory.save(row);
    }

    @Transactional(readOnly = true)
    public List<Inventory> getByProduct(String productId) {
        return inventory.findByProductIdOrderByWarehouseId(productId);
    }

    @Transactional
    public List<String> releaseExpired(Instant now) {
        List<InventoryReservation> expired = reservations.findTop500ByStatusAndExpiresAtBeforeOrderByExpiresAt(
                InventoryReservation.Status.RESERVED, now);
        List<String> orderIds = new ArrayList<>();
        for (InventoryReservation reservation : expired) {
            Inventory row = inventory.findWithLockingById(reservation.getInventoryId())
                    .orElseThrow(() -> new IllegalStateException("Inventory row missing for reservation " + reservation.getId()));
            row.release(reservation.getQuantity());
            reservation.setStatus(InventoryReservation.Status.RELEASED);
            orderIds.add(reservation.getOrderId());
        }
        return orderIds.stream().distinct().toList();
    }

    private void updateReservations(String orderId, InventoryReservation.Status newStatus, boolean sold) {
        for (InventoryReservation reservation : reservations.findByOrderIdAndStatus(
                orderId, InventoryReservation.Status.RESERVED)) {
            Inventory row = inventory.findWithLockingById(reservation.getInventoryId())
                    .orElseThrow(() -> new IllegalStateException("Inventory row missing for reservation " + reservation.getId()));
            if (sold) {
                row.markSold(reservation.getQuantity());
            } else {
                row.release(reservation.getQuantity());
            }
            reservation.setStatus(newStatus);
        }
    }
}
