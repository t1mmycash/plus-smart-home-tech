package ru.yandex.practicum.inventory.service;

import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.yandex.practicum.inventory.dto.*;
import ru.yandex.practicum.inventory.entity.Inventory;
import ru.yandex.practicum.inventory.exception.NotFoundException;
import ru.yandex.practicum.inventory.repository.InventoryRepository;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class InventoryService {
    private final InventoryRepository repository;

    public List<InventoryDto> getAll() {
        return repository.findAll().stream().map(InventoryService::toDto).toList();
    }

    public InventoryDto get(Long productId) {
        return toDto(find(productId));
    }

    @Transactional
    public InventoryDto create(UpdateInventoryRequest request) {
        Inventory inventory = new Inventory(request.productId(), request.quantity());
        try {
            return toDto(repository.saveAndFlush(inventory));
        } catch (DataIntegrityViolationException e) {
            throw new IllegalArgumentException("Складская запись для товара " + request.productId() + " уже есть", e);
        }
    }

    @Transactional
    public InventoryDto update(UpdateInventoryRequest request) {
        Inventory inventory = find(request.productId());
        inventory.updateQuantity(request.quantity());
        return toDto(inventory);
    }

    @Transactional
    public ReserveResponse reserve(ReserveRequest request) {
        Inventory inventory = find(request.productId());
        inventory.reserve(request.quantity());
        return new ReserveResponse(true, inventory.getAvailableQuantity(), "Товар зарезервирован");
    }

    @Transactional
    public ReserveResponse release(ReserveRequest request) {
        Inventory inventory = find(request.productId());
        inventory.release(request.quantity());
        return new ReserveResponse(true, inventory.getAvailableQuantity(), "Резерв снят");
    }

    private Inventory find(Long productId) {
        return repository.findByProductId(productId)
                .orElseThrow(() -> new NotFoundException("Товар " + productId + " не найден на складе"));
    }

    private static InventoryDto toDto(Inventory inventory) {
        return new InventoryDto(inventory.getId(), inventory.getProductId(), inventory.getQuantity(),
                inventory.getReservedQuantity(), inventory.getAvailableQuantity());
    }
}
