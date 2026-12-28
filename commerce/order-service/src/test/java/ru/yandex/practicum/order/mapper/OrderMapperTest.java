package ru.yandex.practicum.order.mapper;

import org.junit.jupiter.api.Test;
import ru.yandex.practicum.order.dto.CreateOrderRequest;
import ru.yandex.practicum.order.dto.OrderItemRequest;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class OrderMapperTest {
    @Test
    void usesEachSnapshotPriceAndQuantity() {
        var request = new CreateOrderRequest("Ivan", "ivan@example.org", List.of(
                new OrderItemRequest(1L, "Lamp", 3, new BigDecimal("19.99")),
                new OrderItemRequest(2L, "Switch", 2, new BigDecimal("0.12"))));
        var order = OrderMapper.toDto(OrderMapper.create(request));
        assertEquals(new BigDecimal("60.21"), order.totalPrice());
        assertEquals("CREATED", order.status());
        assertEquals("Lamp", order.items().getFirst().productName());
    }
}
