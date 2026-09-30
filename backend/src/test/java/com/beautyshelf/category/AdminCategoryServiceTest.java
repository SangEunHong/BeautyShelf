package com.beautyshelf.category;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.beautyshelf.audit.AdminAuditLogService;
import com.beautyshelf.common.api.IdCountProjection;
import com.beautyshelf.common.error.AdminApiException;
import com.beautyshelf.product.ProductRepository;
import com.beautyshelf.user.User;
import com.beautyshelf.user.UserRepository;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.annotation.Transactional;

class AdminCategoryServiceTest {

    private final CategoryRepository categoryRepository = mock(CategoryRepository.class);
    private final ProductRepository productRepository = mock(ProductRepository.class);
    private final AdminCategoryService service = new AdminCategoryService(categoryRepository, productRepository);

    @Test
    void adminTreeIncludesInactiveCategoriesWithDirectProductCounts() {
        Category root = category(1L, null, "기초", 1, true);
        Category activeChild = category(2L, 1L, "토너", 1, true);
        Category inactiveChild = category(3L, 1L, "크림", 2, false);
        IdCountProjection rootCount = idCount(1L, 1L);
        IdCountProjection activeChildCount = idCount(2L, 4L);
        IdCountProjection inactiveChildCount = idCount(3L, 2L);
        when(categoryRepository.findAllByOrderByDisplayOrderAscIdAsc())
            .thenReturn(List.of(root, activeChild, inactiveChild));
        when(productRepository.countByCategoryIds(List.of(1L, 2L, 3L)))
            .thenReturn(List.of(rootCount, activeChildCount, inactiveChildCount));

        List<AdminCategoryResponse> result = service.getCategories();

        assertThat(result).singleElement().satisfies(parent -> {
            assertThat(parent.productCount()).isEqualTo(1L);
            assertThat(parent.children()).extracting(AdminCategoryResponse::name)
                .containsExactly("토너", "크림");
            assertThat(parent.children().get(1).active()).isFalse();
            assertThat(parent.children().get(1).productCount()).isEqualTo(2L);
        });
    }

    @Test
    void createsRootAndChildButRejectsThirdLevelOrInactiveParent() {
        Category root = category(1L, null, "기초", 1, true);
        Category child = category(2L, 1L, "토너", 1, true);
        Category inactiveRoot = category(3L, null, "비활성", 2, false);
        when(categoryRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(root));
        when(categoryRepository.findByIdForUpdate(2L)).thenReturn(Optional.of(child));
        when(categoryRepository.findByIdForUpdate(3L)).thenReturn(Optional.of(inactiveRoot));
        when(categoryRepository.saveAndFlush(any(Category.class))).thenAnswer(invocation -> {
            Category saved = invocation.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", 10L);
            return saved;
        });

        AdminCategoryResponse created = service.createCategory(
            new AdminCategoryCreateRequest(1L, "  에센스  ", 3)
        );

        assertThat(created.name()).isEqualTo("에센스");
        assertThat(created.parentId()).isEqualTo(1L);
        assertThat(created.active()).isTrue();
        assertThatThrownBy(() -> service.createCategory(
            new AdminCategoryCreateRequest(2L, "3단계", 1)
        )).isInstanceOfSatisfying(AdminApiException.class, error ->
            assertThat(error.getCode()).isEqualTo("CATEGORY_DEPTH_EXCEEDED")
        );
        assertThatThrownBy(() -> service.createCategory(
            new AdminCategoryCreateRequest(3L, "자식", 1)
        )).isInstanceOfSatisfying(AdminApiException.class, error ->
            assertThat(error.getCode()).isEqualTo("CATEGORY_PARENT_INACTIVE")
        );
    }

    @Test
    void duplicateNamesAreRejectedWithinRootOrSiblingScope() {
        Category root = category(1L, null, "기초", 1, true);
        when(categoryRepository.existsByParentIdIsNullAndNameIgnoreCase("기초")).thenReturn(true);
        when(categoryRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(root));
        when(categoryRepository.existsByParentIdAndNameIgnoreCase(1L, "토너")).thenReturn(true);

        assertThatThrownBy(() -> service.createCategory(
            new AdminCategoryCreateRequest(null, " 기초 ", 1)
        )).isInstanceOfSatisfying(AdminApiException.class, error ->
            assertThat(error.getCode()).isEqualTo("CATEGORY_NAME_DUPLICATED")
        );
        assertThatThrownBy(() -> service.createCategory(
            new AdminCategoryCreateRequest(1L, "토너", 1)
        )).isInstanceOfSatisfying(AdminApiException.class, error ->
            assertThat(error.getCode()).isEqualTo("CATEGORY_NAME_DUPLICATED")
        );
    }

    @Test
    void deactivatingParentAlsoDeactivatesChildrenAndReactivationDoesNotRestoreThem() {
        Category root = category(1L, null, "기초", 1, true);
        Category child = category(2L, 1L, "토너", 1, true);
        when(categoryRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(root));
        when(categoryRepository.findAllByParentIdOrderByDisplayOrderAscIdAsc(1L))
            .thenReturn(List.of(child));
        when(productRepository.countByCategoryIds(List.of(2L))).thenReturn(List.of());

        service.updateCategory(1L, new AdminCategoryUpdateRequest(null, null, false));

        assertThat(root.isActive()).isFalse();
        assertThat(child.isActive()).isFalse();

        service.updateCategory(1L, new AdminCategoryUpdateRequest(null, null, true));

        assertThat(root.isActive()).isTrue();
        assertThat(child.isActive()).isFalse();
    }

    @Test
    void childCannotBeActivatedBelowInactiveParent() {
        Category parent = category(1L, null, "기초", 1, false);
        Category child = category(2L, 1L, "토너", 1, false);
        when(categoryRepository.findByIdForUpdate(2L)).thenReturn(Optional.of(child));
        when(categoryRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(parent));

        assertThatThrownBy(() -> service.updateCategory(
            2L,
            new AdminCategoryUpdateRequest(null, null, true)
        )).isInstanceOfSatisfying(AdminApiException.class, error ->
            assertThat(error.getCode()).isEqualTo("CATEGORY_PARENT_INACTIVE")
        );
    }

    @Test
    void reorderUpdatesOnlyOneSiblingScopeAtomically() {
        Category first = category(2L, 1L, "토너", 1, true);
        Category second = category(3L, 1L, "크림", 2, true);
        when(categoryRepository.findAllByIdForUpdate(Set.of(2L, 3L))).thenReturn(List.of(first, second));

        List<AdminCategoryResponse> result = service.updateOrder(99L, new AdminCategoryOrderRequest(
            1L,
            List.of(new AdminCategoryOrderItem(2L, 2), new AdminCategoryOrderItem(3L, 1))
        ));

        assertThat(first.getDisplayOrder()).isEqualTo(2);
        assertThat(second.getDisplayOrder()).isEqualTo(1);
        assertThat(result).extracting(AdminCategoryResponse::id).containsExactly(2L, 3L);
    }

    @Test
    void reorderAuditDescribesMovedCategoryAndRecordsOnlyOneEntry() {
        UserRepository users = mock(UserRepository.class);
        AdminAuditLogService audits = mock(AdminAuditLogService.class);
        AdminCategoryService auditedService = new AdminCategoryService(categoryRepository, productRepository, users, audits);
        Category parent = category(1L, null, "기초", 1, true);
        Category cream = category(3L, 1L, "크림", 1, true);
        Category toner = category(2L, 1L, "토너", 2, true);
        User admin = User.createAdmin("admin@example.com", "password", "관리자");
        when(categoryRepository.findAllByIdForUpdate(Set.of(2L, 3L))).thenReturn(List.of(cream, toner));
        when(categoryRepository.findById(1L)).thenReturn(Optional.of(parent));
        when(users.findById(99L)).thenReturn(Optional.of(admin));

        auditedService.updateOrder(99L, new AdminCategoryOrderRequest(1L, List.of(
            new AdminCategoryOrderItem(2L, 1), new AdminCategoryOrderItem(3L, 2)
        )));

        ArgumentCaptor<String> target = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> detail = ArgumentCaptor.forClass(String.class);
        verify(audits).record(any(), any(), any(), any(), target.capture(), detail.capture());
        verify(audits, org.mockito.Mockito.times(1)).record(any(), any(), any(), any(), any(), any());
        assertThat(target.getValue()).isEqualTo("토너");
        assertThat(detail.getValue()).isEqualTo("소분류 '토너'의 순서를 2 → 1로 변경했습니다. (대분류: 기초)");
    }

    @Test
    void reorderBusinessMethodHasWriteTransactionBoundaryForPessimisticLock() throws Exception {
        assertThat(AdminCategoryService.class
            .getMethod("updateOrder", Long.class, AdminCategoryOrderRequest.class)
            .isAnnotationPresent(Transactional.class)).isTrue();
    }

    @Test
    void reorderRejectsMixedParentsBeforeChangingAnyOrder() {
        Category first = category(2L, 1L, "토너", 1, true);
        Category foreign = category(3L, 9L, "립", 2, true);
        when(categoryRepository.findAllByIdForUpdate(Set.of(2L, 3L))).thenReturn(List.of(first, foreign));

        assertThatThrownBy(() -> service.updateOrder(new AdminCategoryOrderRequest(
            1L,
            List.of(new AdminCategoryOrderItem(2L, 2), new AdminCategoryOrderItem(3L, 1))
        ))).isInstanceOfSatisfying(AdminApiException.class, error ->
            assertThat(error.getCode()).isEqualTo("CATEGORY_ORDER_SCOPE_MISMATCH")
        );
        assertThat(first.getDisplayOrder()).isEqualTo(1);
        assertThat(foreign.getDisplayOrder()).isEqualTo(2);
    }

    @Test
    void deleteRejectsParentUsedAndProtectedCategoriesButDeletesUnusedLeaf() {
        Category parent = category(1L, null, "기초", 1, true);
        Category usedLeaf = category(2L, 1L, "토너", 1, true);
        Category unusedLeaf = category(3L, 1L, "크림", 2, false);
        Category protectedRoot = category(4L, null, "미분류", 99, true);

        when(categoryRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(parent));
        when(categoryRepository.existsByParentId(1L)).thenReturn(true);
        when(categoryRepository.findByIdForUpdate(2L)).thenReturn(Optional.of(usedLeaf));
        when(productRepository.existsByCategoryId(2L)).thenReturn(true);
        when(categoryRepository.findByIdForUpdate(3L)).thenReturn(Optional.of(unusedLeaf));
        when(categoryRepository.findByIdForUpdate(4L)).thenReturn(Optional.of(protectedRoot));

        assertThatThrownBy(() -> service.deleteCategory(1L))
            .isInstanceOfSatisfying(AdminApiException.class, error ->
                assertThat(error.getCode()).isEqualTo("CATEGORY_HAS_CHILDREN")
            );
        assertThatThrownBy(() -> service.deleteCategory(2L))
            .isInstanceOfSatisfying(AdminApiException.class, error ->
                assertThat(error.getCode()).isEqualTo("CATEGORY_IN_USE")
            );
        assertThatThrownBy(() -> service.deleteCategory(4L))
            .isInstanceOfSatisfying(AdminApiException.class, error ->
                assertThat(error.getCode()).isEqualTo("CATEGORY_PROTECTED")
            );

        service.deleteCategory(3L);

        verify(categoryRepository).delete(unusedLeaf);
        verify(categoryRepository).flush();
        verify(productRepository, never()).delete(any());
    }

    private Category category(Long id, Long parentId, String name, int displayOrder, boolean active) {
        Category category = new Category(parentId, name, displayOrder);
        ReflectionTestUtils.setField(category, "id", id);
        ReflectionTestUtils.setField(category, "active", active);
        ReflectionTestUtils.setField(category, "createdAt", LocalDateTime.of(2026, 7, 1, 10, 0));
        ReflectionTestUtils.setField(category, "updatedAt", LocalDateTime.of(2026, 7, 1, 10, 0));
        return category;
    }

    private IdCountProjection idCount(Long id, long count) {
        IdCountProjection projection = mock(IdCountProjection.class);
        when(projection.getId()).thenReturn(id);
        when(projection.getCount()).thenReturn(count);
        return projection;
    }
}
