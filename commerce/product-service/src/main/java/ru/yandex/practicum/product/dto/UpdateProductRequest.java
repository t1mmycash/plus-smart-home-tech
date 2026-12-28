package ru.yandex.practicum.product.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

public record UpdateProductRequest(

        @Size(max = 255, message = "Название не может быть длиннее 255 символов")
        @Pattern(regexp = "(?s).*\\S.*", message = "Название не должно быть пустым")
        String name,

        @Size(max = 2000, message = "Описание не может быть длиннее 2000 символов")
        String description,

        @DecimalMin(value = "0.01", message = "Цена должна быть больше нуля")
        @Digits(integer = 17, fraction = 2)
        BigDecimal price,

        Long categoryId,

        String imageUrl,

        Boolean active
) {
}