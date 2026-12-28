package ru.yandex.practicum.inventory.entity;

import org.junit.jupiter.api.Test;
import ru.yandex.practicum.inventory.exception.InsufficientStockException;

import static org.junit.jupiter.api.Assertions.*;

class InventoryTest {
    @Test
    void rejectedChangesLeaveExistingReservationIntact() {
        Inventory stock = new Inventory(1L, 10);
        stock.reserve(8);
        assertThrows(IllegalArgumentException.class, () -> stock.updateQuantity(7));
        assertThrows(InsufficientStockException.class, () -> stock.reserve(3));
        assertEquals(2, stock.getAvailableQuantity());
        stock.reserve(2);
        assertEquals(0, stock.getAvailableQuantity());
    }
}
