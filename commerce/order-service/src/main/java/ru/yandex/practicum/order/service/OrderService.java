package ru.yandex.practicum.order.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.yandex.practicum.order.dto.CreateOrderRequest;
import ru.yandex.practicum.order.dto.OrderDto;
import ru.yandex.practicum.order.exception.NotFoundException;
import ru.yandex.practicum.order.mapper.OrderMapper;
import ru.yandex.practicum.order.repository.OrderRepository;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class OrderService {
    private final OrderRepository repository;

    @Transactional
    public OrderDto create(CreateOrderRequest request) {
        return OrderMapper.toDto(repository.save(OrderMapper.create(request)));
    }

    public OrderDto get(Long id) {
        return repository.findById(id).map(OrderMapper::toDto)
                .orElseThrow(() -> new NotFoundException("Заказ " + id + " не найден"));
    }

    public List<OrderDto> getAll() {
        return repository.findAll().stream().map(OrderMapper::toDto).toList();
    }

    public List<OrderDto> byEmail(String email) {
        return repository.findByCustomerEmailIgnoreCase(email).stream().map(OrderMapper::toDto).toList();
    }
}
