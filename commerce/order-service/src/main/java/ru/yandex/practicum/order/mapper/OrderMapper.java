package ru.yandex.practicum.order.mapper;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import ru.yandex.practicum.order.dto.CreateOrderRequest;
import ru.yandex.practicum.order.dto.OrderDto;
import ru.yandex.practicum.order.dto.OrderItemDto;
import ru.yandex.practicum.order.entity.Order;
import ru.yandex.practicum.order.entity.OrderItem;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class OrderMapper {
    public static Order create(CreateOrderRequest request) {
        Order order = new Order(request.customerName(), request.customerEmail());
        request.items().forEach(item ->
                order.addItem(item.productId(), item.productName(), item.quantity(), item.price()));
        return order;
    }

    public static OrderDto toDto(Order order) {
        return new OrderDto(order.getId(), order.getCustomerName(), order.getCustomerEmail(),
                order.getStatus(), order.getTotalPrice(), order.getStatusDetails(), order.getCreatedAt(),
                order.getItems().stream().map(OrderMapper::toDto).toList());
    }

    private static OrderItemDto toDto(OrderItem item) {
        return new OrderItemDto(item.getId(), item.getProductId(), item.getProductName(),
                item.getQuantity(), item.getPrice());
    }
}
