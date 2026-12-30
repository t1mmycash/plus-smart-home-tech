package ru.yandex.practicum.order.service;

import org.junit.jupiter.api.Test;
import ru.yandex.practicum.order.client.InventoryClient;
import ru.yandex.practicum.order.client.InventoryClient.Result;
import ru.yandex.practicum.order.client.InventoryClient.StockRequest;
import ru.yandex.practicum.order.client.ProductClient;
import ru.yandex.practicum.order.client.ProductClient.Product;
import ru.yandex.practicum.order.dto.CreateOrderRequest;
import ru.yandex.practicum.order.dto.OrderItemRequest;
import ru.yandex.practicum.order.exception.DependencyUnavailableException;
import ru.yandex.practicum.order.exception.OrderConflictException;
import ru.yandex.practicum.order.repository.OrderRepository;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class RemoteOrderFulfillmentTest {
    private final ProductClient products = mock(ProductClient.class);
    private final InventoryClient inventory = mock(InventoryClient.class);
    private final RemoteOrderFulfillment fulfillment = new RemoteOrderFulfillment(products, inventory);
    private final StockRequest first = new StockRequest(1L, 2);
    private final StockRequest second = new StockRequest(2L, 1);
    private final CreateOrderRequest request = new CreateOrderRequest("Ivan", "ivan@example.org", List.of(
            new OrderItemRequest(1L, "Подмена", 2, BigDecimal.ONE),
            new OrderItemRequest(2L, null, 1, null)));

    private void prepareCatalog() {
        when(products.getProduct(1L)).thenReturn(new Product(1L, "Лампа", BigDecimal.TEN, true));
        when(products.getProduct(2L)).thenReturn(new Product(2L, "Реле", BigDecimal.ONE, true));
        when(inventory.reserve(first)).thenReturn(new Result(true));
    }

    @Test
    void confirmsAtCatalogPrices() {
        prepareCatalog();
        when(inventory.reserve(second)).thenReturn(new Result(true));
        var order = fulfillment.prepare(request);
        assertEquals("CONFIRMED", order.getStatus());
        assertEquals("Лампа", order.getItems().getFirst().getProductName());
        assertEquals(BigDecimal.valueOf(21), order.getTotalPrice());
        verify(inventory, never()).release(any());
    }

    @Test
    void inactiveProductDoesNotReachInventory() {
        when(products.getProduct(1L)).thenReturn(new Product(1L, "Лампа", BigDecimal.TEN, false));
        assertThrows(OrderConflictException.class, () -> fulfillment.prepare(request));
        verifyNoInteractions(inventory);
    }

    @Test
    void compensatesOnlySuccessfulReservations() {
        prepareCatalog();
        when(inventory.reserve(second)).thenReturn(new Result(false));
        when(inventory.release(first)).thenReturn(new Result(true));
        assertThrows(OrderConflictException.class, () -> fulfillment.prepare(request));
        verify(inventory).release(first);
        verify(inventory, never()).release(second);
    }

    @Test
    void compensatesAllReservationsIfSavingFails() {
        prepareCatalog();
        when(inventory.reserve(second)).thenReturn(new Result(true));
        when(inventory.release(any())).thenReturn(new Result(true));
        var repository = mock(OrderRepository.class);
        when(repository.save(any())).thenThrow(new IllegalStateException("Database unavailable"));
        var service = new OrderService(repository, fulfillment);
        assertThrows(IllegalStateException.class, () -> service.create(request));
        verify(inventory).release(first);
        verify(inventory).release(second);
    }

    @Test
    void unavailableCatalogKeepsAllPositionsWithoutTrustingClientPrices() {
        when(products.getProduct(1L)).thenThrow(new DependencyUnavailableException("Каталог недоступен", null));

        var order = fulfillment.prepare(request);
        assertEquals("PENDING_CONFIRMATION", order.getStatus());
        assertEquals("Каталог недоступен", order.getStatusDetails());
        assertEquals(2, order.getItems().size());
        assertEquals(2, order.getItems().getFirst().getQuantity());
        assertEquals(BigDecimal.ZERO, order.getTotalPrice());
        verifyNoInteractions(inventory);
    }

    @Test
    void warehouseFailureKeepsCatalogSnapshotAndReleasesOnlyConfirmedReservations() {
        prepareCatalog();
        when(inventory.reserve(second)).thenThrow(new DependencyUnavailableException("Склад недоступен", null));
        when(inventory.release(first)).thenReturn(new Result(true));

        var order = fulfillment.prepare(request);
        assertEquals("PENDING_CONFIRMATION", order.getStatus());
        assertEquals("Склад недоступен", order.getStatusDetails());
        assertEquals(BigDecimal.valueOf(21), order.getTotalPrice());
        assertEquals("Реле", order.getItems().getLast().getProductName());
        fulfillment.release(order);
        verify(inventory).release(first);
        verify(inventory, never()).release(second);
    }
}
