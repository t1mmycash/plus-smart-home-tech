package ru.yandex.practicum.order.client;

import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;
import ru.yandex.practicum.order.exception.DependencyUnavailableException;

@Component
public class ProductFallbackFactory implements FallbackFactory<ProductClient> {
    @Override
    public ProductClient create(Throwable cause) {
        return id -> {
            throw DependencyUnavailableException.from("Каталог недоступен. Названия и цены требуют проверки.", cause);
        };
    }
}
