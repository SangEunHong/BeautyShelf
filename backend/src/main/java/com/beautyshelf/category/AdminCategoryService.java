package com.beautyshelf.category;

import com.beautyshelf.common.api.IdCountProjection;
import com.beautyshelf.common.error.AdminApiException;
import com.beautyshelf.audit.AdminAuditLogService;
import com.beautyshelf.product.ProductRepository;
import com.beautyshelf.user.UserRepository;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.Comparator;
import java.util.stream.Collectors;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
public class AdminCategoryService {

    private static final String FALLBACK_CATEGORY_NAME = Category.INTERNAL_FALLBACK_NAME;

    private final CategoryRepository categoryRepository;
    private final ProductRepository productRepository;
    private final UserRepository userRepository;
    private final AdminAuditLogService auditLogService;

    @Autowired
    public AdminCategoryService(CategoryRepository categoryRepository, ProductRepository productRepository,
                                UserRepository userRepository, AdminAuditLogService auditLogService) {
        this.categoryRepository = categoryRepository;
        this.productRepository = productRepository;
        this.userRepository = userRepository;
        this.auditLogService = auditLogService;
    }

    public AdminCategoryService(CategoryRepository categoryRepository, ProductRepository productRepository) {
        this.categoryRepository = categoryRepository;
        this.productRepository = productRepository;
        this.userRepository = null;
        this.auditLogService = null;
    }

    @Transactional(readOnly = true)
    public List<AdminCategoryResponse> getCategories() {
        List<Category> categories = categoryRepository.findAllByOrderByDisplayOrderAscIdAsc().stream()
            .filter(category -> !FALLBACK_CATEGORY_NAME.equals(category.getName()))
            .toList();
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
        return createCategory(null, request);
    }

    @Transactional
    public AdminCategoryResponse createCategory(Long authenticatedAdminId, AdminCategoryCreateRequest request) {
        String name = normalizeName(request.name());
        if (FALLBACK_CATEGORY_NAME.equals(name)) {
            throw new AdminApiException(
                HttpStatus.BAD_REQUEST,
                "CATEGORY_INTERNAL_ONLY",
                "미분류 카테고리는 시스템 내부 전용입니다."
            );
        }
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
        record(authenticatedAdminId, "카테고리 추가", saved.getName(), "카테고리 생성");
        return AdminCategoryResponse.of(saved, 0L, List.of());
    }

    @Transactional
    public AdminCategoryResponse updateCategory(Long categoryId, AdminCategoryUpdateRequest request) {
        return updateCategory(null, categoryId, request);
    }

    @Transactional
    public AdminCategoryResponse updateCategory(Long authenticatedAdminId, Long categoryId, AdminCategoryUpdateRequest request) {
        if (request == null || (request.name() == null && request.displayOrder() == null && request.active() == null)) {
            throw new AdminApiException(
                HttpStatus.BAD_REQUEST,
                "EMPTY_CATEGORY_UPDATE",
                "변경할 카테고리 정보를 입력해 주세요."
            );
        }

        Category category = categoryRepository.findByIdForUpdate(categoryId)
            .orElseThrow(this::categoryNotFound);
        String previousName = category.getName();
        boolean previousActive = category.isActive();
        int previousOrder = category.getDisplayOrder();
        boolean protectedCategory = isProtectedCategory(category);

        if (request.name() != null) {
            String name = normalizeName(request.name());
            if (FALLBACK_CATEGORY_NAME.equals(name) && !protectedCategory) {
                throw new AdminApiException(
                    HttpStatus.BAD_REQUEST,
                    "CATEGORY_INTERNAL_ONLY",
                    "미분류 카테고리는 시스템 내부 전용입니다."
                );
            }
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

        if (!previousName.equals(category.getName()) || previousActive != category.isActive()
            || previousOrder != category.getDisplayOrder()) {
            record(authenticatedAdminId, "카테고리 수정", category.getName(),
                "변경: 이름 " + previousName + " → " + category.getName()
                    + ", 노출 " + previousActive + " → " + category.isActive()
                    + ", 순서 " + previousOrder + " → " + category.getDisplayOrder());
        }
        return responseWithChildren(category);
    }

    @Transactional
    public List<AdminCategoryResponse> updateOrder(AdminCategoryOrderRequest request) {
        return updateOrder(null, request);
    }

    @Transactional
    public List<AdminCategoryResponse> updateOrder(Long authenticatedAdminId, AdminCategoryOrderRequest request) {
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
        Map<Long, Integer> previousOrders = categories.stream()
            .collect(Collectors.toMap(Category::getId, Category::getDisplayOrder));
        Category movedCategory = findMovedCategory(categories, request.items());
        int previousOrder = movedCategory == null
            ? 0
            : previousOrders.get(movedCategory.getId());
        int newOrder = movedCategory == null
            ? previousOrder
            : request.items().stream()
                .filter(item -> item.id().equals(movedCategory.getId()))
                .map(AdminCategoryOrderItem::displayOrder)
                .findFirst()
                .orElse(previousOrder);
        for (AdminCategoryOrderItem item : request.items()) {
            categoryById.get(item.id()).updateDisplayOrder(item.displayOrder());
        }

        List<AdminCategoryResponse> response = request.items().stream()
            .map(item -> responseWithChildren(categoryById.get(item.id())))
            .toList();
        if (movedCategory != null && previousOrder != newOrder) {
            String level = movedCategory.getParentId() == null ? "대분류" : "소분류";
            String parentDetail = movedCategory.getParentId() == null
                ? ""
                : categoryRepository.findById(movedCategory.getParentId())
                    .map(parent -> " (대분류: " + parent.getName() + ")")
                    .orElse("");
            record(authenticatedAdminId, "카테고리 순서 변경", movedCategory.getName(),
                level + " '" + movedCategory.getName() + "'의 순서를 "
                    + previousOrder + " → " + newOrder + "로 변경했습니다." + parentDetail);
        }
        return response;
    }

    private Category findMovedCategory(List<Category> categories, List<AdminCategoryOrderItem> requestedItems) {
        Map<Long, Integer> requestedOrders = requestedItems.stream()
            .collect(Collectors.toMap(AdminCategoryOrderItem::id, AdminCategoryOrderItem::displayOrder));
        List<Category> changed = categories.stream()
            .filter(category -> !Objects.equals(category.getDisplayOrder(), requestedOrders.get(category.getId())))
            .toList();
        if (changed.isEmpty()) {
            return null;
        }
        // A single move shifts siblings in the opposite direction. For an upward
        // move, the moved item takes the smallest new order among shifted items;
        // for a downward move it takes the largest one.
        Optional<Category> movedUp = changed.stream()
            .filter(category -> requestedOrders.get(category.getId()) < category.getDisplayOrder())
            .min(Comparator.comparingInt(category -> requestedOrders.get(category.getId())));
        return movedUp.orElseGet(() -> changed.stream()
                .max(Comparator.comparingInt(category -> requestedOrders.get(category.getId())))
                .orElse(changed.get(0)));
    }

    @Transactional
    public void deleteCategory(Long categoryId) {
        deleteCategory(null, categoryId);
    }

    @Transactional
    public void deleteCategory(Long authenticatedAdminId, Long categoryId) {
        Category category = categoryRepository.findByIdForUpdate(categoryId)
            .orElseThrow(this::categoryNotFound);
        String categoryName = category.getName();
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
            record(authenticatedAdminId, "카테고리 삭제", categoryName, "카테고리 삭제");
        } catch (DataIntegrityViolationException exception) {
            throw categoryInUse();
        }
    }

    private void record(Long authenticatedAdminId, String action, String target, String detail) {
        if (authenticatedAdminId == null || userRepository == null || auditLogService == null) {
            return;
        }
        userRepository.findById(authenticatedAdminId).ifPresent(admin -> auditLogService.record(
            admin.getNickname(), admin.getEmail(), "CATEGORY", action, target, detail
        ));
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
