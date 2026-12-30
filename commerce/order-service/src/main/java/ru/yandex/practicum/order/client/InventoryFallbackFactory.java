package ru.yandex.practicum.order.client;

import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;
import ru.yandex.practicum.order.exception.DependencyUnavailableException;

@Component
public class InventoryFallbackFactory implements FallbackFactory<InventoryClient> {
    @Override
    public InventoryClient create(Throwable cause) {
        return new InventoryClient() {
            @Override
            public Result reserve(StockRequest request) {
                throw DependencyUnavailableException.from("Склад недоступен. Резерв не подтверждён.", cause);
            }

            @Override
            public Result release(StockRequest request) {
                throw DependencyUnavailableException.from("Склад недоступен. Снятие резерва не подтверждено.", cause);
            }
        };
    }
}
