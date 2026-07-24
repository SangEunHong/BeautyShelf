package com.beautyshelf.category;

import java.time.LocalDateTime;
import java.util.List;

public record AdminCategoryResponse(
    Long id,
    Long parentId,
    String name,
    int displayOrder,
    boolean active,
    long productCount,
    List<AdminCategoryResponse> children,
    LocalDateTime createdAt,
    LocalDateTime updatedAt
) {

    static AdminCategoryResponse of(Category category, long productCount, List<AdminCategoryResponse> children) {
        return new AdminCategoryResponse(
            category.getId(),
            category.getParentId(),
            category.getName(),
            category.getDisplayOrder(),
            category.isActive(),
            productCount,
            children,
            category.getCreatedAt(),
            category.getUpdatedAt()
        );
    }
}
