package com.beautyshelf.product;

import com.beautyshelf.category.Category;
import com.beautyshelf.category.CategoryRepository;
import com.beautyshelf.category.InactiveCategoryException;
import com.beautyshelf.user.User;
import com.beautyshelf.user.UserRepository;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.time.LocalDate;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
public class ProductService {

    private final ProductRepository productRepository;
    private final ProductUnitRepository productUnitRepository;
    private final AcquisitionEventRepository acquisitionEventRepository;
    private final ProductStatusLogRepository productStatusLogRepository;
    private final UserRepository userRepository;
    private final CategoryRepository categoryRepository;

    public ProductService(
        ProductRepository productRepository,
        ProductUnitRepository productUnitRepository,
        AcquisitionEventRepository acquisitionEventRepository,
        ProductStatusLogRepository productStatusLogRepository,
        UserRepository userRepository,
        CategoryRepository categoryRepository
    ) {
        this.productRepository = productRepository;
        this.productUnitRepository = productUnitRepository;
        this.acquisitionEventRepository = acquisitionEventRepository;
        this.productStatusLogRepository = productStatusLogRepository;
        this.userRepository = userRepository;
        this.categoryRepository = categoryRepository;
    }

    @Transactional
    public ProductDetailResponse createProduct(Long userId, ProductCreateRequest request) {
        return createProduct(userId, request, false);
    }

    @Transactional
    public ProductDetailResponse createProductForInternalFallback(Long userId, ProductCreateRequest request) {
        return createProduct(userId, request, true);
    }

    @Transactional(readOnly = true)
    public List<ProductDuplicateCandidateResponse> getDuplicateCandidates(
        Long userId,
        ProductDuplicateCandidateRequest request
    ) {
        String normalizedProductName = normalizeDuplicateText(request.productName());
        if (normalizedProductName.isBlank()) {
            return List.of();
        }

        String prefix = normalizedProductName.split(" ", 2)[0];
        return productRepository.findByUserIdAndProductNameStartingWithIgnoreCaseOrderByCreatedAtDesc(userId, prefix)
            .stream()
            .filter(product -> isDuplicateCandidate(product, request, normalizedProductName))
            .sorted(Comparator
                .comparing((Product product) -> !ProductBrandCanonicalizer.canonicalize(product.getBrand())
                    .equals(ProductBrandCanonicalizer.canonicalize(request.brand())))
                .thenComparing(Product::getCreatedAt, Comparator.reverseOrder()))
            .limit(3)
            .map(ProductDuplicateCandidateResponse::from)
            .toList();
    }

    private boolean isDuplicateCandidate(Product product, ProductDuplicateCandidateRequest request, String normalizedProductName) {
        if (!ProductBrandCanonicalizer.canonicalize(product.getBrand())
            .equals(ProductBrandCanonicalizer.canonicalize(request.brand()))) {
            return false;
        }
        if (!normalizeDuplicateText(product.getProductName()).equals(normalizedProductName)) {
            return false;
        }
        return normalizeDuplicateText(product.getShadeName()).equals(normalizeDuplicateText(request.shadeName()));
    }

    private String normalizeDuplicateText(String value) {
        return value == null ? "" : value.trim().toLowerCase(java.util.Locale.ROOT).replaceAll("\\s+", " ");
    }

    private ProductDetailResponse createProduct(Long userId, ProductCreateRequest request, boolean allowInternalFallback) {
        validateCreateRequest(request);

        User user = userRepository.findById(userId)
            .orElseThrow(() -> new IllegalArgumentException("User not found."));
        Category category = allowInternalFallback
            ? getInternalFallbackCategory(request.categoryId())
            : getActiveCategory(request.categoryId());

        Product product = new Product(
            user,
            category,
            request.productType(),
            blankToNull(request.brand()),
            request.productName().trim(),
            blankToNull(request.shadeName()),
            request.periodAfterOpeningMonths(),
            request.defaultPrice(),
            blankToNull(request.defaultStorageLocation()),
            blankToNull(request.memo())
        );

        Product savedProduct = productRepository.save(product);
        AcquisitionEvent initialEvent = acquisitionEventRepository.save(
            AcquisitionEvent.initial(savedProduct)
        );
        savedProduct.addAcquisitionEvent(initialEvent);

        for (ProductUnitRequest unitRequest : request.units()) {
            ProductUnit unit = new ProductUnit(
                unitRequest.expirationDate(),
                unitRequest.usageStatus(),
                unitRequest.openedDate(),
                firstNonBlank(unitRequest.storageLocation(), request.defaultStorageLocation()),
                blankToNull(unitRequest.memo())
            );
            unit.assignAcquisitionEvent(initialEvent);
            savedProduct.addUnit(unit);
        }

        return toDetailResponse(productRepository.save(savedProduct));
    }

    @Transactional(readOnly = true)
    public List<ProductListResponse> getProducts(
        Long userId,
        String status,
        ProductType type,
        Long categoryId,
        Integer expiringWithinDays
    ) {
        List<Product> products = productRepository.findByUserIdOrderByCreatedAtDesc(userId)
            .stream()
            .filter(product -> matchesDefaultVisibility(product, status, type, categoryId, expiringWithinDays))
            .filter(product -> matchesType(product, type))
            .filter(product -> matchesCategory(product, categoryId))
            .filter(product -> matchesStatus(product, status))
            .filter(product -> matchesExpiringWithinDays(product, expiringWithinDays))
            .toList();
        if (products.isEmpty()) {
            return List.of();
        }
        Set<Long> repurchaseProductIds = new HashSet<>(acquisitionEventRepository
            .findRepurchaseProductIdsByUserIdAndProductIds(userId, products.stream().map(Product::getId).toList()));
        return products.stream()
            .map(product -> ProductListResponse.from(product, repurchaseProductIds.contains(product.getId())))
            .toList();
    }

    @Transactional(readOnly = true)
    public ProductDetailResponse getProduct(Long userId, Long productId) {
        return toDetailResponse(getOwnedProduct(userId, productId));
    }

    @Transactional
    public ProductDetailResponse updateProduct(Long userId, Long productId, ProductUpdateRequest request) {
        validateProductFields(request.productType(), request.brand(), request.productName(), request.categoryId());

        Product product = getOwnedProduct(userId, productId);
        Category category = getCategoryForUpdate(product, request.categoryId());

        product.update(
            category,
            request.productType(),
            blankToNull(request.brand()),
            request.productName().trim(),
            blankToNull(request.shadeName()),
            request.periodAfterOpeningMonths(),
            request.defaultPrice(),
            blankToNull(request.defaultStorageLocation()),
            blankToNull(request.memo())
        );

        return toDetailResponse(product);
    }

    @Transactional
    public void deleteProduct(Long userId, Long productId) {
        Product product = getOwnedProduct(userId, productId);
        for (ProductUnit unit : new ArrayList<>(product.getUnits())) {
            product.removeUnit(unit);
        }
        productUnitRepository.flush();
        productRepository.delete(product);
    }

    @Transactional
    public ProductUnitResponse addProductUnit(Long userId, Long productId, ProductUnitRequest request) {
        Product product = getOwnedProductForUpdate(userId, productId);
        AcquisitionEvent event = createAdditionalEvent(product, false);
        ProductUnit unit = new ProductUnit(
            request.expirationDate(),
            request.usageStatus(),
            request.openedDate(),
            firstNonBlank(request.storageLocation(), product.getDefaultStorageLocation()),
            blankToNull(request.memo())
        );
        unit.assignProduct(product);
        unit.assignAcquisitionEvent(event);
        ProductUnit savedUnit = productUnitRepository.saveAndFlush(unit);

        return ProductUnitResponse.from(savedUnit);
    }

    @Transactional
    public List<ProductUnitResponse> addProductUnits(Long userId, Long productId, ProductUnitBulkCreateRequest request) {
        Product product = getOwnedProductForUpdate(userId, productId);
        AcquisitionEvent event = createAdditionalEvent(product, Boolean.TRUE.equals(request.countsAsRepurchase()));
        List<ProductUnit> units = new ArrayList<>();

        for (int index = 0; index < request.quantity(); index++) {
            ProductUnit unit = new ProductUnit(
                request.expirationDate(),
                request.usageStatus(),
                request.openedDate(),
                firstNonBlank(request.storageLocation(), product.getDefaultStorageLocation()),
                blankToNull(request.memo())
            );
            unit.assignProduct(product);
            unit.assignAcquisitionEvent(event);
            units.add(unit);
        }

        return productUnitRepository.saveAll(units)
            .stream()
            .map(ProductUnitResponse::from)
            .toList();
    }

    @Transactional(readOnly = true)
    public List<ProductUnitResponse> getProductUnits(Long userId, Long productId) {
        getOwnedProduct(userId, productId);

        return productUnitRepository.findByProductIdAndProductUserIdOrderByIdAsc(productId, userId)
            .stream()
            .map(ProductUnitResponse::from)
            .toList();
    }

    @Transactional
    public ProductUnitResponse updateProductUnit(Long userId, Long unitId, ProductUnitUpdateRequest request) {
        ProductUnit unit = getOwnedProductUnit(userId, unitId);
        UsageStatus previousStatus = unit.getUsageStatus();
        unit.update(
            request.expirationDate(),
            request.usageStatus(),
            blankToNull(request.storageLocation()),
            blankToNull(request.memo())
        );
        saveStatusLogIfChanged(unit, previousStatus, unit.getUsageStatus());
        clearFeaturedUnitWhenInactive(unit);

        return ProductUnitResponse.from(unit);
    }

    @Transactional
    public ProductUnitResponse updateProductUnitUsageDeadline(
        Long userId,
        Long unitId,
        UsageDeadlinePolicy policy
    ) {
        ProductUnit unit = getOwnedProductUnit(userId, unitId);
        ProductExpirationInfo expirationInfo = ProductExpirationCalculator.calculate(unit);
        if (expirationInfo.openedExpirationDate() == null || unit.getExpirationDate() == null) {
            throw new IllegalStateException("Both expiration dates are required to select a usage deadline basis.");
        }

        if (policy == UsageDeadlinePolicy.EXPIRATION_DATE) {
            unit.useUntilExpiration();
        } else {
            unit.useRecommendedDate();
        }
        return ProductUnitResponse.from(unit);
    }

    @Transactional
    public ProductUnitResponse openProductUnit(Long userId, Long unitId) {
        ProductUnit unit = getOwnedProductUnit(userId, unitId);
        UsageStatus previousStatus = unit.open(LocalDate.now());
        saveStatusLogIfChanged(unit, previousStatus, unit.getUsageStatus());

        return ProductUnitResponse.from(unit);
    }

    @Transactional
    public ProductUnitResponse finishProductUnit(Long userId, Long unitId) {
        ProductUnit unit = getOwnedProductUnit(userId, unitId);
        UsageStatus previousStatus = unit.finish();
        saveStatusLogIfChanged(unit, previousStatus, unit.getUsageStatus());
        clearFeaturedUnitWhenInactive(unit);

        return ProductUnitResponse.from(unit);
    }

    @Transactional
    public ProductUnitResponse discardProductUnit(Long userId, Long unitId) {
        ProductUnit unit = getOwnedProductUnit(userId, unitId);
        UsageStatus previousStatus = unit.discard();
        saveStatusLogIfChanged(unit, previousStatus, unit.getUsageStatus());
        clearFeaturedUnitWhenInactive(unit);

        return ProductUnitResponse.from(unit);
    }

    @Transactional
    public void deleteProductUnit(Long userId, Long unitId) {
        ProductUnit unit = getOwnedProductUnit(userId, unitId);
        AcquisitionEvent event = unit.getAcquisitionEvent();
        Product product = unit.getProduct();
        product.clearFeaturedUnitIfMatches(unit.getId());
        product.removeUnit(unit);
        productUnitRepository.flush();

        if (productUnitRepository.countByAcquisitionEventId(event.getId()) == 0) {
            acquisitionEventRepository.delete(event);
        }
    }

    @Transactional
    public ProductDetailResponse selectFeaturedProductUnit(Long userId, Long productId, Long unitId) {
        Product product = getOwnedProductForUpdate(userId, productId);
        ProductUnit unit = product.getUnits().stream()
            .filter(candidate -> candidate.getId().equals(unitId))
            .findFirst()
            .orElseThrow(ProductUnitNotFoundException::new);
        if (unit.getUsageStatus() != UsageStatus.UNOPENED && unit.getUsageStatus() != UsageStatus.IN_USE) {
            throw new IllegalArgumentException("Only currently held product units can be featured.");
        }
        if (unit.getExpirationDate().isBefore(LocalDate.now())) {
            throw new IllegalArgumentException("Expired product units cannot be featured.");
        }

        product.selectFeaturedUnit(unit);
        return toDetailResponse(product);
    }

    private Product getOwnedProduct(Long userId, Long productId) {
        return productRepository.findByIdAndUserId(productId, userId)
            .map(this::sortUnits)
            .orElseThrow(ProductNotFoundException::new);
    }

    private Product getOwnedProductForUpdate(Long userId, Long productId) {
        return productRepository.findByIdAndUserIdForUpdate(productId, userId)
            .map(this::sortUnits)
            .orElseThrow(ProductNotFoundException::new);
    }

    private AcquisitionEvent createAdditionalEvent(Product product, boolean countsAsRepurchase) {
        AcquisitionEvent event = acquisitionEventRepository.save(
            AcquisitionEvent.additional(product, countsAsRepurchase)
        );
        product.addAcquisitionEvent(event);
        return event;
    }

    private ProductDetailResponse toDetailResponse(Product product) {
        return ProductDetailResponse.from(product, isRepurchaseProduct(product.getId()));
    }

    private boolean isRepurchaseProduct(Long productId) {
        return acquisitionEventRepository.countNonEmptyRepurchaseEventsByProductId(productId) > 0;
    }

    private Category getActiveCategory(Long categoryId) {
        Category category = getCategory(categoryId);
        if (!category.isActive()) {
            throw new InactiveCategoryException();
        }
        return category;
    }

    private Category getInternalFallbackCategory(Long categoryId) {
        Category category = getCategory(categoryId);
        if (!Category.INTERNAL_FALLBACK_NAME.equals(category.getName())) {
            throw new InactiveCategoryException();
        }
        return category;
    }

    private Category getCategoryForUpdate(Product product, Long categoryId) {
        Category category = getCategory(categoryId);
        boolean retainingCurrentCategory = product.getCategory().getId().equals(categoryId);
        if (!category.isActive() && !retainingCurrentCategory) {
            throw new InactiveCategoryException();
        }
        return category;
    }

    private Category getCategory(Long categoryId) {
        return categoryRepository.findById(categoryId)
            .orElseThrow(() -> new IllegalArgumentException("Category not found."));
    }

    private ProductUnit getOwnedProductUnit(Long userId, Long unitId) {
        return productUnitRepository.findByIdAndProductUserId(unitId, userId)
            .orElseThrow(ProductUnitNotFoundException::new);
    }

    private void clearFeaturedUnitWhenInactive(ProductUnit unit) {
        if (unit.getUsageStatus() == UsageStatus.FINISHED || unit.getUsageStatus() == UsageStatus.DISCARDED) {
            unit.getProduct().clearFeaturedUnitIfMatches(unit.getId());
        }
    }

    private void saveStatusLogIfChanged(ProductUnit unit, UsageStatus previousStatus, UsageStatus nextStatus) {
        if (previousStatus == nextStatus) {
            return;
        }

        productStatusLogRepository.save(new ProductStatusLog(
            unit,
            unit.getProduct().getUser(),
            previousStatus,
            nextStatus
        ));
    }

    private boolean matchesType(Product product, ProductType type) {
        return type == null || product.getProductType() == type;
    }

    private boolean matchesCategory(Product product, Long categoryId) {
        return categoryId == null || product.getCategory().getId().equals(categoryId);
    }

    private boolean matchesStatus(Product product, String status) {
        if (!StringUtils.hasText(status)) {
            return true;
        }

        if ("EXPIRED".equalsIgnoreCase(status)) {
            return product.getUnits()
                .stream()
                .map(ProductExpirationCalculator::calculate)
                .anyMatch(expiration -> expiration.dateStatus() == DateStatus.EXPIRED);
        }
        if ("EXPIRING".equalsIgnoreCase(status)) {
            return product.getUnits()
                .stream()
                .map(ProductExpirationCalculator::calculate)
                .anyMatch(expiration -> expiration.dateStatus() == DateStatus.EXPIRING);
        }

        UsageStatus usageStatus;
        try {
            usageStatus = UsageStatus.valueOf(status.toUpperCase());
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException("Unsupported status filter.");
        }

        return product.getUnits()
            .stream()
            .anyMatch(unit -> unit.getUsageStatus() == usageStatus);
    }

    private boolean matchesDefaultVisibility(
        Product product,
        String status,
        ProductType type,
        Long categoryId,
        Integer expiringWithinDays
    ) {
        if (StringUtils.hasText(status) || type != null || categoryId != null || expiringWithinDays != null) {
            return true;
        }

        return product.getUnits()
            .stream()
            .anyMatch(unit -> unit.getUsageStatus() != UsageStatus.FINISHED
                && unit.getUsageStatus() != UsageStatus.DISCARDED);
    }

    private boolean matchesExpiringWithinDays(Product product, Integer expiringWithinDays) {
        if (expiringWithinDays == null) {
            return true;
        }
        if (expiringWithinDays < 0) {
            throw new IllegalArgumentException("expiringWithinDays must be greater than or equal to 0.");
        }

        return product.getUnits()
            .stream()
            .map(ProductExpirationCalculator::calculate)
            .anyMatch(expiration -> expiration.dDay() >= 0 && expiration.dDay() <= expiringWithinDays);
    }

    private Product sortUnits(Product product) {
        product.getUnits().sort(Comparator.comparing(ProductUnit::getId));
        return product;
    }

    private void validateCreateRequest(ProductCreateRequest request) {
        validateProductFields(request.productType(), request.brand(), request.productName(), request.categoryId());

        if (request.units() == null || request.units().isEmpty()) {
            throw new IllegalArgumentException("Product units are required.");
        }
        if (request.units().size() != request.quantity()) {
            throw new IllegalArgumentException("Quantity must match units count.");
        }
        for (ProductUnitRequest unit : request.units()) {
            if (unit.expirationDate() == null) {
                throw new IllegalArgumentException("Each product unit requires expirationDate.");
            }
        }
    }

    private void validateProductFields(ProductType productType, String brand, String productName, Long categoryId) {
        if (productType == null) {
            throw new IllegalArgumentException("productType is required.");
        }
        if (!StringUtils.hasText(productName)) {
            throw new IllegalArgumentException("productName is required.");
        }
        if (categoryId == null) {
            throw new IllegalArgumentException("categoryId is required.");
        }
        if ((productType == ProductType.NORMAL || productType == ProductType.EYE_PRODUCT)
            && !StringUtils.hasText(brand)) {
            throw new IllegalArgumentException("brand is required for NORMAL and EYE_PRODUCT.");
        }
    }

    private String firstNonBlank(String value, String fallback) {
        if (StringUtils.hasText(value)) {
            return value.trim();
        }
        return blankToNull(fallback);
    }

    private String blankToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }
}
