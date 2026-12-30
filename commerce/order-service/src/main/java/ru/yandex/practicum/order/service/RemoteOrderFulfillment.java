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
import ru.yandex.practicum.order.exception.NotFoundException;
import ru.yandex.practicum.order.exception.OrderConflictException;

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
                reserveItem(order, item);
            }
            order.confirm();
            return order;
        } catch (RuntimeException e) {
            release(order);
            throw e;
        }
    }

    private void reserveItem(Order order, OrderItemRequest item) {
        Long id = item.productId();
        try {
            ProductClient.Product product = products.getProduct(id);
            if (product == null || !id.equals(product.id()) || product.price() == null || product.name() == null) {
                throw new IllegalStateException("Некорректный ответ каталога для товара " + id);
            }
            if (!product.active()) {
                throw new OrderConflictException("Товар " + id + " неактивен");
            }
            var result = inventory.reserve(new StockRequest(id, item.quantity()));
            if (result == null || !result.success()) {
                throw new OrderConflictException("Не удалось зарезервировать товар " + id);
            }
            order.addItem(id, product.name(), item.quantity(), product.price());
        } catch (FeignException.NotFound e) {
            throw new NotFoundException("Товар " + id + " не найден в каталоге или на складе");
        } catch (FeignException.Conflict e) {
            throw new OrderConflictException("Не удалось зарезервировать товар " + id);
        }
    }

    @Override
    public void release(Order order) {
        // В заказ добавляются только позиции, резерв которых подтверждён складом.
        for (OrderItem item : order.getItems().reversed()) {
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
