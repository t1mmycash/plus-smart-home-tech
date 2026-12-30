package ru.yandex.practicum.order.service;

import feign.FeignException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import ru.yandex.practicum.order.client.InventoryClient;
import ru.yandex.practicum.order.client.InventoryClient.StockRequest;
import ru.yandex.practicum.order.client.ProductClient;
import ru.yandex.practicum.order.dto.CreateOrderRequest;
import ru.yandex.practicum.order.dto.OrderItemRequest;
import ru.yandex.practicum.order.entity.Order;
import ru.yandex.practicum.order.entity.OrderItem;
import ru.yandex.practicum.order.exception.DependencyUnavailableException;
import ru.yandex.practicum.order.exception.NotFoundException;
import ru.yandex.practicum.order.exception.OrderConflictException;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class RemoteOrderFulfillment implements OrderFulfillment {
    private final ProductClient products;
    private final InventoryClient inventory;

    @Override
    public Order prepare(CreateOrderRequest request) {
        Order order = new Order(request.customerName(), request.customerEmail());
        try {
            for (OrderItemRequest item : request.items()) {
                addProduct(order, item);
            }
            reserveAll(order);
            order.confirm();
        } catch (DependencyUnavailableException e) {
            log.warn("Заказ ожидает подтверждения: {}", e.getMessage());
            order.awaitConfirmation(e.getMessage());
            // Без каталога не доверяем цене клиента и не резервируем товар.
            for (int i = order.getItems().size(); i < request.items().size(); i++) {
                OrderItemRequest item = request.items().get(i);
                order.addItem(item.productId(), "Товар №" + item.productId(), item.quantity(), BigDecimal.ZERO);
            }
        }
        return order;
    }

    private void addProduct(Order order, OrderItemRequest item) {
        Long id = item.productId();
        try {
            var product = products.getProduct(id);
            if (product == null || !id.equals(product.id()) || product.price() == null || product.name() == null) {
                throw new IllegalStateException("Некорректный ответ каталога для товара " + id);
            }
            if (!product.active()) {
                throw new OrderConflictException("Товар " + id + " неактивен");
            }
            order.addItem(id, product.name(), item.quantity(), product.price());
        } catch (FeignException.NotFound e) {
            throw new NotFoundException("Товар " + id + " не найден в каталоге");
        }
    }

    private void reserveAll(Order order) {
        List<OrderItem> reserved = new ArrayList<>();
        try {
            for (OrderItem item : order.getItems()) {
                var response = inventory.reserve(new StockRequest(item.getProductId(), item.getQuantity()));
                if (response == null || !response.success()) {
                    throw new OrderConflictException("Не удалось зарезервировать товар " + item.getProductId());
                }
                reserved.add(item);
            }
        } catch (RuntimeException e) {
            releaseItems(reserved);
            if (e instanceof FeignException.NotFound) {
                throw new NotFoundException("Товар не найден на складе");
            }
            if (e instanceof FeignException.Conflict) {
                throw new OrderConflictException("Не удалось зарезервировать товар на складе");
            }
            throw e;
        }
    }

    @Override
    public void release(Order order) {
        if (order.isConfirmed()) {
            releaseItems(order.getItems());
        }
    }

    private void releaseItems(List<OrderItem> items) {
        for (OrderItem item : items.reversed()) {
            var request = new StockRequest(item.getProductId(), item.getQuantity());
            try {
                var result = inventory.release(request);
                if (result == null || !result.success()) {
                    log.error("Склад не подтвердил снятие резерва {}", request);
                }
            } catch (RuntimeException e) {
                log.error("Не удалось снять резерв {}", request, e);
            }
        }
    }
}
