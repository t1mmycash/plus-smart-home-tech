package ru.yandex.practicum.order.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.yandex.practicum.order.dto.CreateOrderRequest;
import ru.yandex.practicum.order.dto.OrderDto;
import ru.yandex.practicum.order.entity.Order;
import ru.yandex.practicum.order.exception.NotFoundException;
import ru.yandex.practicum.order.mapper.OrderMapper;
import ru.yandex.practicum.order.repository.OrderRepository;

import java.util.List;

@Service
@RequiredArgsConstructor
public class OrderService {
    private final OrderRepository repository;
    private final OrderFulfillment fulfillment;

    public OrderDto create(CreateOrderRequest request) {
        Order order = fulfillment.prepare(request);
        // Транзакция репозитория завершается до возврата из save.
        Order saved;
        try {
            saved = repository.save(order);
        } catch (RuntimeException e) {
            fulfillment.release(order);
            throw e;
        }
        return OrderMapper.toDto(saved);
    }

    @Transactional(readOnly = true)
    public OrderDto get(Long id) {
        return repository.findById(id).map(OrderMapper::toDto)
                .orElseThrow(() -> new NotFoundException("Заказ " + id + " не найден"));
    }

    @Transactional(readOnly = true)
    public List<OrderDto> getAll() {
        return repository.findAll().stream().map(OrderMapper::toDto).toList();
    }

    @Transactional(readOnly = true)
    public List<OrderDto> byEmail(String email) {
        return repository.findByCustomerEmailIgnoreCase(email).stream().map(OrderMapper::toDto).toList();
    }
}
