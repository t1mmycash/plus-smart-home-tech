package ru.yandex.practicum.product.mapper;

import org.junit.jupiter.api.Test;
import ru.yandex.practicum.product.dto.CreateProductRequest;
import ru.yandex.practicum.product.dto.UpdateProductRequest;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

class CatalogMapperTest {
    @Test
    void deactivationKeepsOmittedFields() {
        var request = new CreateProductRequest("Lamp", "LED", BigDecimal.TEN, null, "/lamp.png");
        var product = CatalogMapper.create(request, null);
        assertTrue(product.isActive());
        CatalogMapper.patch(product, new UpdateProductRequest(null, null, null, null, null, false));
        assertFalse(product.isActive());
        assertEquals(request.name(), product.getName());
        assertEquals(request.description(), product.getDescription());
        assertEquals(request.imageUrl(), product.getImageUrl());
        assertEquals(request.price(), product.getPrice());
    }
}
