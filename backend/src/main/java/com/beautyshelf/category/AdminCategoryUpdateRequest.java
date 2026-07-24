package com.beautyshelf.category;

public record AdminCategoryUpdateRequest(
    String name,
    Integer displayOrder,
    Boolean active
) {
}
