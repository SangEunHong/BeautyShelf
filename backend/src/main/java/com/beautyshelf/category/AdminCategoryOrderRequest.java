package com.beautyshelf.category;

import java.util.List;

public record AdminCategoryOrderRequest(
    Long parentId,
    List<AdminCategoryOrderItem> items
) {
}
