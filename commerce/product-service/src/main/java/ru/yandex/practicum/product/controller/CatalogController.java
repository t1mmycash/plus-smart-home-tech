package ru.yandex.practicum.product.controller;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import ru.yandex.practicum.product.dto.*;
import ru.yandex.practicum.product.service.CatalogService;

import java.util.List;

@Validated
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class CatalogController {
    private final CatalogService service;

    @GetMapping("/categories")
    public List<CategoryDto> getCategories() {
        return service.getCategories();
    }

    @GetMapping("/categories/{id}")
    public CategoryDto getCategory(@PathVariable @Positive Long id) {
        return service.getCategory(id);
    }

    @PostMapping("/categories")
    @ResponseStatus(HttpStatus.CREATED)
    public CategoryDto createCategory(@Valid @RequestBody CreateCategoryRequest request) {
        return service.createCategory(request);
    }

    @GetMapping("/products")
    public List<ProductDto> getProducts() {
        return service.getProducts();
    }

    @GetMapping("/products/{id}")
    public ProductDto getProduct(@PathVariable @Positive Long id) {
        return service.getProduct(id);
    }

    @GetMapping("/products/category/{categoryId}")
    public List<ProductDto> byCategory(@PathVariable @Positive Long categoryId) {
        return service.byCategory(categoryId);
    }

    @GetMapping("/products/search")
    public List<ProductDto> search(@RequestParam String query) {
        return service.search(query);
    }

    @PostMapping("/products")
    @ResponseStatus(HttpStatus.CREATED)
    public ProductDto createProduct(@Valid @RequestBody CreateProductRequest request) {
        return service.createProduct(request);
    }

    @PatchMapping("/products/{id}")
    public ProductDto updateProduct(@PathVariable @Positive Long id, @Valid @RequestBody UpdateProductRequest request) {
        return service.updateProduct(id, request);
    }
}
