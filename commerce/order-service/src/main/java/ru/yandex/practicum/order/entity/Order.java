package ru.yandex.practicum.order.entity;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity(name = "CustomerOrder")
@Table(name = "orders")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Order {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, columnDefinition = "text")
    private String customerName;

    @Column(nullable = false)
    private String customerEmail;

    @Column(nullable = false)
    private String status = "CREATED";

    private String statusDetails;

    @Column(nullable = false, precision = 38, scale = 2)
    private BigDecimal totalPrice = BigDecimal.ZERO;

    @Column(nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    @OneToMany(mappedBy = "order", cascade = CascadeType.PERSIST)
    @OrderBy("id ASC")
    private List<OrderItem> items = new ArrayList<>();

    public Order(String customerName, String customerEmail) {
        this.customerName = customerName;
        this.customerEmail = customerEmail;
    }

    public void awaitConfirmation(String reason) {
        status = "PENDING_CONFIRMATION";
        statusDetails = reason;
    }

    public boolean isConfirmed() {
        return "CONFIRMED".equals(status);
    }

    public void confirm() {
        status = "CONFIRMED";
    }

    public void addItem(Long productId, String productName, int quantity, BigDecimal price) {
        items.add(new OrderItem(this, productId, productName, quantity, price));
        totalPrice = totalPrice.add(price.multiply(BigDecimal.valueOf(quantity)));
    }
}
