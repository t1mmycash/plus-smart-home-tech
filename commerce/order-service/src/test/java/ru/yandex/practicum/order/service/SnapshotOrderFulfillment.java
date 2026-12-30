package ru.yandex.practicum.order.service;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;
import ru.yandex.practicum.order.dto.CreateOrderRequest;
import ru.yandex.practicum.order.entity.Order;
import ru.yandex.practicum.order.mapper.OrderMapper;

// Изолированный тест сохранения снимка из этапа 7 запускается без каталога и склада.
@Component
@Primary
@ConditionalOnProperty(name = "order.test.snapshot-only", havingValue = "true")
class SnapshotOrderFulfillment implements OrderFulfillment {
    @Override
    public Order prepare(CreateOrderRequest request) {
        return OrderMapper.create(request);
    }

    @Override
    public void release(Order order) {
        // В этом тесте нет удалённых резервов.
    }
}
