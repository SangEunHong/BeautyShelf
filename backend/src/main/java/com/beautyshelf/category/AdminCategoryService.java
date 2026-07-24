package com.beautyshelf.category;

import com.beautyshelf.common.api.IdCountProjection;
import com.beautyshelf.common.error.AdminApiException;
import com.beautyshelf.product.ProductRepository;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
public class AdminCategoryService {

    private static final String FALLBACK_CATEGORY_NAME = "기타";

    private final CategoryRepository categoryRepository;
    private final ProductRepository productRepository;

    public AdminCategoryService(CategoryRepository categoryRepository, ProductRepository productRepository) {
        this.categoryRepository = categoryRepository;
        this.productRepository = productRepository;
    }

    @Transactional(readOnly = true)
    public List<AdminCategoryResponse> getCategories() {
        List<Category> categories = categoryRepository.findAllByOrderByDisplayOrderAscIdAsc();
        Map<Long, Long> productCounts = productCounts(categories);
        Map<Long, List<Category>> childrenByParentId = new LinkedHashMap<>();
        for (Category category : categories) {
            if (category.getParentId() != null) {
                childrenByParentId.computeIfAbsent(category.getParentId(), ignored -> new ArrayList<>()).add(category);
            }
        }

        return categories.stream()
            .filter(category -> category.getParentId() == null)
            .map(parent -> toTreeResponse(parent, childrenByParentId, productCounts))
            .toList();
    }

    @Transactional
    public AdminCategoryResponse createCategory(AdminCategoryCreateRequest request) {
        String name = normalizeName(request.name());
        int displayOrder = validateDisplayOrder(request.displayOrder());
        Long parentId = request.parentId();

        if (parentId != null) {
            Category parent = categoryRepository.findByIdForUpdate(parentId)
                .orElseThrow(this::categoryNotFound);
            if (parent.getParentId() != null) {
                throw new AdminApiException(
                    HttpStatus.BAD_REQUEST,
                    "CATEGORY_DEPTH_EXCEEDED",
                    "카테고리는 2단계까지만 생성할 수 있습니다."
                );
            }
            if (!parent.isActive()) {
                throw new AdminApiException(
                    HttpStatus.CONFLICT,
                    "CATEGORY_PARENT_INACTIVE",
                    "비활성 대분류 아래에는 카테고리를 생성할 수 없습니다."
                );
            }
        }
        validateDuplicateName(parentId, name, null);

        Category saved = categoryRepository.saveAndFlush(new Category(parentId, name, displayOrder));
        return AdminCategoryResponse.of(saved, 0L, List.of());
    }

    @Transactional
    public AdminCategoryResponse updateCategory(Long categoryId, AdminCategoryUpdateRequest request) {
        if (request == null || (request.name() == null && request.displayOrder() == null && request.active() == null)) {
            throw new AdminApiException(
                HttpStatus.BAD_REQUEST,
                "EMPTY_CATEGORY_UPDATE",
                "변경할 카테고리 정보를 입력해 주세요."
            );
        }

        Category category = categoryRepository.findByIdForUpdate(categoryId)
            .orElseThrow(this::categoryNotFound);
        boolean protectedCategory = isProtectedCategory(category);

        if (request.name() != null) {
            String name = normalizeName(request.name());
            if (protectedCategory && !category.getName().equals(name)) {
                throw categoryProtected();
            }
            validateDuplicateName(category.getParentId(), name, category.getId());
            category.updateName(name);
        }
        if (request.displayOrder() != null) {
            category.updateDisplayOrder(validateDisplayOrder(request.displayOrder()));
        }
        if (request.active() != null && request.active() != category.isActive()) {
            if (!request.active()) {
                if (protectedCategory) {
                    throw categoryProtected();
                }
                category.deactivate();
                if (category.getParentId() == null) {
                    categoryRepository.findAllByParentIdOrderByDisplayOrderAscIdAsc(category.getId())
                        .forEach(Category::deactivate);
                }
            } else {
                validateActivation(category);
                category.activate();
            }
        }

        return responseWithChildren(category);
    }

    @Transactional
    public List<AdminCategoryResponse> updateOrder(AdminCategoryOrderRequest request) {
        if (request == null || request.items() == null || request.items().isEmpty()) {
            throw invalidCategoryOrder();
        }

        Set<Long> ids = new HashSet<>();
        for (AdminCategoryOrderItem item : request.items()) {
            if (item == null || item.id() == null || item.displayOrder() == null || item.displayOrder() < 0) {
                throw invalidCategoryOrder();
            }
            if (!ids.add(item.id())) {
                throw invalidCategoryOrder();
            }
        }

        List<Category> categories = categoryRepository.findAllByIdForUpdate(ids);
        if (categories.size() != ids.size()) {
            throw categoryNotFound();
        }
        for (Category category : categories) {
            if (!Objects.equals(category.getParentId(), request.parentId())) {
                throw new AdminApiException(
                    HttpStatus.BAD_REQUEST,
                    "CATEGORY_ORDER_SCOPE_MISMATCH",
                    "같은 상위 카테고리에 속한 항목만 함께 정렬할 수 있습니다."
                );
            }
        }

        Map<Long, Category> categoryById = new HashMap<>();
        categories.forEach(category -> categoryById.put(category.getId(), category));
        for (AdminCategoryOrderItem item : request.items()) {
            categoryById.get(item.id()).updateDisplayOrder(item.displayOrder());
        }

        return request.items().stream()
            .map(item -> responseWithChildren(categoryById.get(item.id())))
            .toList();
    }

    @Transactional
    public void deleteCategory(Long categoryId) {
        Category category = categoryRepository.findByIdForUpdate(categoryId)
            .orElseThrow(this::categoryNotFound);
        if (isProtectedCategory(category)) {
            throw categoryProtected();
        }
        if (categoryRepository.existsByParentId(categoryId)) {
            throw new AdminApiException(
                HttpStatus.CONFLICT,
                "CATEGORY_HAS_CHILDREN",
                "하위 카테고리가 있어 삭제할 수 없습니다. 비활성화를 사용해 주세요."
            );
        }
        if (productRepository.existsByCategoryId(categoryId)) {
            throw categoryInUse();
        }

        try {
            categoryRepository.delete(category);
            categoryRepository.flush();
        } catch (DataIntegrityViolationException exception) {
            throw categoryInUse();
        }
    }

    private AdminCategoryResponse responseWithChildren(Category category) {
        long productCount = productRepository.countByCategoryId(category.getId());
        if (category.getParentId() != null) {
            return AdminCategoryResponse.of(category, productCount, List.of());
        }

        List<Category> children = categoryRepository.findAllByParentIdOrderByDisplayOrderAscIdAsc(category.getId());
        Map<Long, Long> counts = productCounts(children);
        List<AdminCategoryResponse> childResponses = children.stream()
            .map(child -> AdminCategoryResponse.of(child, counts.getOrDefault(child.getId(), 0L), List.of()))
            .toList();
        return AdminCategoryResponse.of(category, productCount, childResponses);
    }

    private AdminCategoryResponse toTreeResponse(
        Category category,
        Map<Long, List<Category>> childrenByParentId,
        Map<Long, Long> productCounts
    ) {
        List<AdminCategoryResponse> children = childrenByParentId
            .getOrDefault(category.getId(), List.of())
            .stream()
            .map(child -> AdminCategoryResponse.of(
                child,
                productCounts.getOrDefault(child.getId(), 0L),
                List.of()
            ))
            .toList();
        return AdminCategoryResponse.of(
            category,
            productCounts.getOrDefault(category.getId(), 0L),
            children
        );
    }

    private Map<Long, Long> productCounts(List<Category> categories) {
        if (categories.isEmpty()) {
            return Map.of();
        }
        List<Long> categoryIds = categories.stream().map(Category::getId).toList();
        Map<Long, Long> counts = new HashMap<>();
        for (IdCountProjection projection : productRepository.countByCategoryIds(categoryIds)) {
            counts.put(projection.getId(), projection.getCount());
        }
        return counts;
    }

    private void validateDuplicateName(Long parentId, String name, Long excludedId) {
        boolean duplicated;
        if (parentId == null) {
            duplicated = excludedId == null
                ? categoryRepository.existsByParentIdIsNullAndNameIgnoreCase(name)
                : categoryRepository.existsByParentIdIsNullAndNameIgnoreCaseAndIdNot(name, excludedId);
        } else {
            duplicated = excludedId == null
                ? categoryRepository.existsByParentIdAndNameIgnoreCase(parentId, name)
                : categoryRepository.existsByParentIdAndNameIgnoreCaseAndIdNot(parentId, name, excludedId);
        }
        if (duplicated) {
            throw new AdminApiException(
                HttpStatus.CONFLICT,
                "CATEGORY_NAME_DUPLICATED",
                "같은 단계에 동일한 이름의 카테고리가 있습니다."
            );
        }
    }

    private void validateActivation(Category category) {
        if (category.getParentId() == null) {
            return;
        }
        Category parent = categoryRepository.findByIdForUpdate(category.getParentId())
            .orElseThrow(this::categoryNotFound);
        if (!parent.isActive()) {
            throw new AdminApiException(
                HttpStatus.CONFLICT,
                "CATEGORY_PARENT_INACTIVE",
                "비활성 대분류 아래의 카테고리는 활성화할 수 없습니다."
            );
        }
    }

    private boolean isProtectedCategory(Category category) {
        if (category.getParentId() == null) {
            return FALLBACK_CATEGORY_NAME.equals(category.getName());
        }
        if (!FALLBACK_CATEGORY_NAME.equals(category.getName())) {
            return false;
        }
        return categoryRepository.findById(category.getParentId())
            .filter(parent -> parent.getParentId() == null)
            .map(Category::getName)
            .filter(FALLBACK_CATEGORY_NAME::equals)
            .isPresent();
    }

    private String normalizeName(String value) {
        if (!StringUtils.hasText(value)) {
            throw new AdminApiException(HttpStatus.BAD_REQUEST, "INVALID_CATEGORY_NAME", "카테고리 이름을 입력해 주세요.");
        }
        String name = value.trim();
        if (name.length() > 100) {
            throw new AdminApiException(
                HttpStatus.BAD_REQUEST,
                "INVALID_CATEGORY_NAME",
                "카테고리 이름은 100자 이하여야 합니다."
            );
        }
        return name;
    }

    private int validateDisplayOrder(Integer displayOrder) {
        if (displayOrder == null || displayOrder < 0) {
            throw invalidCategoryOrder();
        }
        return displayOrder;
    }

    private AdminApiException categoryNotFound() {
        return new AdminApiException(HttpStatus.NOT_FOUND, "CATEGORY_NOT_FOUND", "카테고리를 찾을 수 없습니다.");
    }

    private AdminApiException categoryProtected() {
        return new AdminApiException(
            HttpStatus.CONFLICT,
            "CATEGORY_PROTECTED",
            "서비스 기본 카테고리는 이름을 변경하거나 비활성화·삭제할 수 없습니다."
        );
    }

    private AdminApiException categoryInUse() {
        return new AdminApiException(
            HttpStatus.CONFLICT,
            "CATEGORY_IN_USE",
            "제품에서 사용 중인 카테고리는 삭제할 수 없습니다. 비활성화를 사용해 주세요."
        );
    }

    private AdminApiException invalidCategoryOrder() {
        return new AdminApiException(
            HttpStatus.BAD_REQUEST,
            "INVALID_CATEGORY_ORDER",
            "카테고리 순서 정보를 확인해 주세요."
        );
    }
}
