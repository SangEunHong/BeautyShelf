package com.beautyshelf.category;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CategoryService {

    private final CategoryRepository categoryRepository;

    public CategoryService(CategoryRepository categoryRepository) {
        this.categoryRepository = categoryRepository;
    }

    @Transactional(readOnly = true)
    public List<CategoryResponse> getCategoryTree() {
        List<Category> categories = categoryRepository.findAllByActiveTrueOrderByDisplayOrderAscNameAsc().stream()
            .filter(category -> !Category.INTERNAL_FALLBACK_NAME.equals(category.getName()))
            .toList();
        Map<Long, List<Category>> childrenByParentId = new LinkedHashMap<>();

        for (Category category : categories) {
            if (category.getParentId() != null) {
                childrenByParentId
                    .computeIfAbsent(category.getParentId(), ignored -> new ArrayList<>())
                    .add(category);
            }
        }

        return categories.stream()
            .filter(category -> category.getParentId() == null)
            .sorted(categoryComparator())
            .map(parent -> toResponse(parent, childrenByParentId))
            .toList();
    }

    private CategoryResponse toResponse(Category category, Map<Long, List<Category>> childrenByParentId) {
        List<CategoryResponse> children = childrenByParentId
            .getOrDefault(category.getId(), List.of())
            .stream()
            .sorted(categoryComparator())
            .map(CategoryResponse::leaf)
            .toList();

        return new CategoryResponse(
            category.getId(),
            category.getParentId(),
            category.getName(),
            category.getDisplayOrder(),
            children
        );
    }

    private Comparator<Category> categoryComparator() {
        return Comparator.comparingInt(Category::getDisplayOrder)
            .thenComparing(Category::getName);
    }
}
