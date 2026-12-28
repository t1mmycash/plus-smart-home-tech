package ru.yandex.practicum.product.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.yandex.practicum.product.dto.*;
import ru.yandex.practicum.product.entity.Category;
import ru.yandex.practicum.product.entity.Product;
import ru.yandex.practicum.product.exception.NotFoundException;
import ru.yandex.practicum.product.mapper.CatalogMapper;
import ru.yandex.practicum.product.repository.CategoryRepository;
import ru.yandex.practicum.product.repository.ProductRepository;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CatalogService {
    private final CategoryRepository categories;
    private final ProductRepository products;

    public List<CategoryDto> getCategories() {
        return categories.findAll().stream().map(CatalogMapper::toDto).toList();
    }

    public CategoryDto getCategory(Long id) {
        return CatalogMapper.toDto(requireCategory(id));
    }

    @Transactional
    public CategoryDto createCategory(CreateCategoryRequest request) {
        return CatalogMapper.toDto(categories.save(new Category(request.name(), request.description())));
    }

    public List<ProductDto> getProducts() {
        return products.findAllByActiveTrue().stream().map(CatalogMapper::toDto).toList();
    }

    public ProductDto getProduct(Long id) {
        return CatalogMapper.toDto(requireProduct(id));
    }

    public List<ProductDto> byCategory(Long categoryId) {
        requireCategory(categoryId);
        return products.findAllByCategoryIdAndActiveTrue(categoryId).stream().map(CatalogMapper::toDto).toList();
    }

    public List<ProductDto> search(String query) {
        return products.findAllByActiveTrueAndNameContainingIgnoreCase(query.trim())
                .stream().map(CatalogMapper::toDto).toList();
    }

    @Transactional
    public ProductDto createProduct(CreateProductRequest request) {
        Category category = request.categoryId() == null ? null : requireCategory(request.categoryId());
        return CatalogMapper.toDto(products.save(CatalogMapper.create(request, category)));
    }

    @Transactional
    public ProductDto updateProduct(Long id, UpdateProductRequest request) {
        Product product = requireProduct(id);
        if (request.categoryId() != null) {
            product.setCategory(requireCategory(request.categoryId()));
        }
        CatalogMapper.patch(product, request);
        return CatalogMapper.toDto(product);
    }

    private Category requireCategory(Long id) {
        return categories.findById(id).orElseThrow(() -> new NotFoundException("Категория " + id + " не найдена"));
    }

    private Product requireProduct(Long id) {
        return products.findById(id).orElseThrow(() -> new NotFoundException("Товар " + id + " не найден"));
    }
}
