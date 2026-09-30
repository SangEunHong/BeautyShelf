package com.beautyshelf.product;

import com.beautyshelf.user.User;
import com.beautyshelf.user.UserRole;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
public class AdminProductService {

    private static final int EXPIRING_SOON_DAYS = 30;

    private final ProductRepository productRepository;

    public AdminProductService(ProductRepository productRepository) {
        this.productRepository = productRepository;
    }

    @Transactional(readOnly = true)
    public AdminProductOverviewResponse getProducts(String query, Long categoryId, String usageStatusValue) {
        UsageStatus usageStatus = parseUsageStatus(usageStatusValue);
        String normalizedQuery = normalizeQuery(query);
        List<AdminProductView> allProducts = productRepository.findAllByOrderByCreatedAtDesc().stream()
            .filter(product -> product.getUser().getRole() == UserRole.USER)
            .map(this::toView)
            .toList();

        List<AdminProductResponse> products = allProducts.stream()
            .filter(view -> matchesQuery(view, normalizedQuery))
            .filter(view -> categoryId == null || categoryId.equals(view.response().categoryId()))
            .filter(view -> usageStatus == null || usageStatus == view.response().usageStatus())
            .map(AdminProductView::response)
            .toList();

        long expiredCount = allProducts.stream()
            .filter(view -> view.response().dateStatus() == DateStatus.EXPIRED)
            .count();
        long expiringSoonCount = allProducts.stream()
            .filter(view -> view.response().dateStatus() == DateStatus.EXPIRING)
            .count();

        return new AdminProductOverviewResponse(products, products.size(), expiredCount, expiringSoonCount);
    }

    private AdminProductView toView(Product product) {
        Optional<ProductUnit> displayUnit = findDisplayUnit(product);
        ProductExpirationInfo expiration = displayUnit
            .filter(this::isCurrentlyHeld)
            .map(ProductExpirationCalculator::calculate)
            .orElse(null);
        ProductUnit unit = displayUnit.orElse(null);
        User user = product.getUser();
        LocalDate registeredDate = unit == null ? product.getCreatedAt().toLocalDate() : unit.getRegisteredDate();

        return new AdminProductView(new AdminProductResponse(
            product.getId(),
            product.getProductName(),
            product.getBrand(),
            product.getImageUrl(),
            product.getCategory().getId(),
            product.getCategory().getName(),
            user.getId(),
            user.getNickname(),
            user.getEmail(),
            product.getUnits().size(),
            unit == null ? null : unit.getUsageStatus(),
            expiration == null ? null : expiration.dDay(),
            expiration == null ? null : expiration.dateStatus(),
            registeredDate
        ));
    }

    private Optional<ProductUnit> findDisplayUnit(Product product) {
        Optional<ProductUnit> featuredUnit = product.getUnits().stream()
            .filter(this::isCurrentlyHeld)
            .filter(unit -> product.getFeaturedProductUnitId() != null
                && product.getFeaturedProductUnitId().equals(unit.getId()))
            .findFirst();
        if (featuredUnit.isPresent()) {
            return featuredUnit;
        }

        Optional<ProductUnit> nearestHeldUnit = product.getUnits().stream()
            .filter(this::isCurrentlyHeld)
            .min(Comparator.comparing(unit -> ProductExpirationCalculator.calculate(unit).recommendedUseByDate()));
        if (nearestHeldUnit.isPresent()) {
            return nearestHeldUnit;
        }

        return product.getUnits().stream()
            .max(Comparator.comparing(ProductUnit::getRegisteredDate).thenComparing(ProductUnit::getId));
    }

    private boolean isCurrentlyHeld(ProductUnit unit) {
        return unit.getUsageStatus() == UsageStatus.UNOPENED || unit.getUsageStatus() == UsageStatus.IN_USE;
    }

    private boolean matchesQuery(AdminProductView view, String query) {
        if (query == null) {
            return true;
        }
        AdminProductResponse product = view.response();
        return contains(product.productName(), query)
            || contains(product.brand(), query)
            || contains(product.userNickname(), query)
            || contains(product.userEmail(), query);
    }

    private boolean contains(String value, String query) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(query);
    }

    private String normalizeQuery(String query) {
        return StringUtils.hasText(query) ? query.trim().toLowerCase(Locale.ROOT) : null;
    }

    private UsageStatus parseUsageStatus(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        try {
            return UsageStatus.valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException("Invalid product usage status.");
        }
    }

    private record AdminProductView(AdminProductResponse response) {
    }
}
