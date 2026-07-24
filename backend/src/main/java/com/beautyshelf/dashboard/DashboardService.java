package com.beautyshelf.dashboard;

import com.beautyshelf.notification.NotificationService;
import com.beautyshelf.product.AcquisitionEventRepository;
import com.beautyshelf.product.DateStatus;
import com.beautyshelf.product.Product;
import com.beautyshelf.product.ProductExpirationCalculator;
import com.beautyshelf.product.ProductListResponse;
import com.beautyshelf.product.ProductRepository;
import com.beautyshelf.product.ProductType;
import com.beautyshelf.product.ProductUnit;
import com.beautyshelf.product.UsageStatus;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DashboardService {

    private final ProductRepository productRepository;
    private final AcquisitionEventRepository acquisitionEventRepository;
    private final NotificationService notificationService;

    public DashboardService(
        ProductRepository productRepository,
        AcquisitionEventRepository acquisitionEventRepository,
        NotificationService notificationService
    ) {
        this.productRepository = productRepository;
        this.acquisitionEventRepository = acquisitionEventRepository;
        this.notificationService = notificationService;
    }

    @Transactional(readOnly = true)
    public DashboardResponse getDashboard(Long userId) {
        List<Product> products = productRepository.findByUserIdOrderByCreatedAtDesc(userId);
        List<Product> activeProducts = products.stream()
            .filter(this::hasActiveUnit)
            .toList();
        List<ProductUnit> activeUnits = activeProducts.stream()
            .flatMap(product -> product.getUnits().stream())
            .filter(this::isActiveUnit)
            .toList();
        Set<Long> repurchaseProductIds = activeProducts.isEmpty()
            ? Set.of()
            : Set.copyOf(acquisitionEventRepository.findRepurchaseProductIdsByUserIdAndProductIds(
                userId,
                activeProducts.stream().map(Product::getId).toList()
            ));

        return new DashboardResponse(
            activeProducts.size(),
            countUnits(activeUnits, UsageStatus.IN_USE),
            countUnits(activeUnits, UsageStatus.UNOPENED),
            activeProducts.stream().filter(product -> product.getProductType() == ProductType.SAMPLE).count(),
            countDateStatus(activeUnits, DateStatus.EXPIRING),
            countDateStatus(activeUnits, DateStatus.EXPIRED),
            activeProducts.stream().limit(5)
                .map(product -> ProductListResponse.from(product, repurchaseProductIds.contains(product.getId())))
                .toList(),
            activeUnits.stream()
                .sorted(Comparator.comparing(unit -> ProductExpirationCalculator.calculate(unit).recommendedUseByDate()))
                .limit(5)
                .map(unit -> DashboardPriorityProductUnitResponse.from(unit, resolveUnitNo(unit)))
                .toList(),
            notificationService.getRecentNotifications(userId)
        );
    }

    private boolean hasActiveUnit(Product product) {
        return product.getUnits().stream().anyMatch(this::isActiveUnit);
    }

    private boolean isActiveUnit(ProductUnit unit) {
        return unit.getUsageStatus() != UsageStatus.FINISHED
            && unit.getUsageStatus() != UsageStatus.DISCARDED;
    }

    private long countUnits(List<ProductUnit> units, UsageStatus usageStatus) {
        return units.stream()
            .filter(unit -> unit.getUsageStatus() == usageStatus)
            .count();
    }

    private long countDateStatus(List<ProductUnit> units, DateStatus dateStatus) {
        return units.stream()
            .map(ProductExpirationCalculator::calculate)
            .filter(expiration -> expiration.dateStatus() == dateStatus)
            .count();
    }

    private int resolveUnitNo(ProductUnit targetUnit) {
        List<ProductUnit> units = targetUnit.getProduct().getUnits();

        for (int index = 0; index < units.size(); index++) {
            if (Objects.equals(units.get(index).getId(), targetUnit.getId())) {
                return index + 1;
            }
        }

        return 0;
    }
}
