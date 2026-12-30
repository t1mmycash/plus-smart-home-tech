package ru.yandex.practicum.inventory.entity;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import ru.yandex.practicum.inventory.exception.InsufficientStockException;

@Entity
@Table(name = "inventory")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Inventory {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, updatable = false)
    private Long productId;

    @Column(nullable = false)
    private int quantity;

    @Column(nullable = false)
    private int reservedQuantity;

    @Version
    private Long version;

    public Inventory(Long productId, int quantity) {
        this.productId = productId;
        updateQuantity(quantity);
    }

    public int getAvailableQuantity() {
        return quantity - reservedQuantity;
    }

    public void updateQuantity(int quantity) {
        if (quantity < reservedQuantity) {
            throw new IllegalArgumentException("Общее количество не может быть меньше уже зарезервированного");
        }
        this.quantity = quantity;
    }

    public void release(int amount) {
        if (amount <= 0 || amount > reservedQuantity) {
            throw new IllegalArgumentException("Нельзя снять резерв на " + amount
                    + " единиц товара " + productId + ". Зарезервировано " + reservedQuantity);
        }
        reservedQuantity -= amount;
    }

    public void reserve(int amount) {
        if (amount <= 0) {
            throw new IllegalArgumentException("Количество для резервирования должно быть положительным");
        }
        if (amount > getAvailableQuantity()) {
            throw new InsufficientStockException("Недостаточно товара " + productId
                    + ". Доступно " + getAvailableQuantity() + ", запрошено " + amount);
        }
        reservedQuantity += amount;
    }
}
