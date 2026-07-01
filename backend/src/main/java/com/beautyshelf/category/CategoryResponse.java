package com.beautyshelf.category;

import java.util.List;

public record CategoryResponse(
    Long id,
    Long parentId,
    String name,
    int displayOrder,
    List<CategoryResponse> children
) {

    public static CategoryResponse leaf(Category category) {
        return new CategoryResponse(
            category.getId(),
            category.getParentId(),
            category.getName(),
            category.getDisplayOrder(),
            List.of()
        );
    }
}
