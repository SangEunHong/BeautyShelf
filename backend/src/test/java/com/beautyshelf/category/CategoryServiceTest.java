package com.beautyshelf.category;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.test.util.ReflectionTestUtils;

public class CategoryServiceTest {

    private final CategoryRepository categoryRepository = Mockito.mock(CategoryRepository.class);
    private final CategoryService categoryService = new CategoryService(categoryRepository);

    @Test
    public void getCategoryTreeReturnsParentWithChildren() {
        Category skincare = category(1L, null, "기초", 1);
        Category toner = category(2L, 1L, "토너", 1);
        Category cream = category(3L, 1L, "크림", 2);

        when(categoryRepository.findAllByActiveTrueOrderByDisplayOrderAscNameAsc())
            .thenReturn(List.of(skincare, toner, cream));

        List<CategoryResponse> result = categoryService.getCategoryTree();

        assertThat(result).hasSize(1);
        assertThat(result.get(0).name()).isEqualTo("기초");
        assertThat(result.get(0).children()).extracting(CategoryResponse::name)
            .containsExactly("토너", "크림");
    }

    @Test
    public void getCategoryTreeExcludesChildrenWhoseInactiveParentIsNotReturned() {
        Category orphanedChild = category(2L, 1L, "Child", 1);
        when(categoryRepository.findAllByActiveTrueOrderByDisplayOrderAscNameAsc())
            .thenReturn(List.of(orphanedChild));

        List<CategoryResponse> result = categoryService.getCategoryTree();

        assertThat(result).isEmpty();
    }

    private Category category(Long id, Long parentId, String name, int displayOrder) {
        Category category = new Category();
        ReflectionTestUtils.setField(category, "id", id);
        ReflectionTestUtils.setField(category, "parentId", parentId);
        ReflectionTestUtils.setField(category, "name", name);
        ReflectionTestUtils.setField(category, "displayOrder", displayOrder);
        ReflectionTestUtils.setField(category, "active", true);
        return category;
    }
}
