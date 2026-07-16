package com.beautyshelf.statistics;

import com.beautyshelf.product.Product;
import com.beautyshelf.product.ProductRepository;
import com.beautyshelf.product.ProductStatusLogRepository;
import com.beautyshelf.product.ProductUnit;
import com.beautyshelf.product.ProductUnitRepository;
import com.beautyshelf.product.UsageStatus;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
public class StatisticsService {

    private final ProductRepository productRepository;
    private final ProductUnitRepository productUnitRepository;
    private final ProductStatusLogRepository productStatusLogRepository;

    public StatisticsService(
        ProductRepository productRepository,
        ProductUnitRepository productUnitRepository,
        ProductStatusLogRepository productStatusLogRepository
    ) {
        this.productRepository = productRepository;
        this.productUnitRepository = productUnitRepository;
        this.productStatusLogRepository = productStatusLogRepository;
    }

    @Transactional(readOnly = true)
    public List<BrandStatisticsResponse> getBrandStatistics(Long userId) {
        return productRepository.findByUserIdOrderByCreatedAtDesc(userId)
            .stream()
            .collect(Collectors.groupingBy(product -> StringUtils.hasText(product.getBrand())
                ? product.getBrand()
                : "No brand"))
            .entrySet()
            .stream()
            .map(entry -> new BrandStatisticsResponse(
                entry.getKey(),
                entry.getValue().size(),
                unitCount(entry.getValue())
            ))
            .sorted(Comparator.comparing(BrandStatisticsResponse::unitCount).reversed())
            .toList();
    }

    @Transactional(readOnly = true)
    public List<CategoryStatisticsResponse> getCategoryStatistics(Long userId) {
        return productRepository.findByUserIdOrderByCreatedAtDesc(userId)
            .stream()
            .collect(Collectors.groupingBy(product -> product.getCategory().getId()))
            .values()
            .stream()
            .map(products -> {
                Product firstProduct = products.get(0);
                return new CategoryStatisticsResponse(
                    firstProduct.getCategory().getId(),
                    firstProduct.getCategory().getName(),
                    products.size(),
                    unitCount(products)
                );
            })
            .sorted(Comparator.comparing(CategoryStatisticsResponse::unitCount).reversed())
            .toList();
    }

    @Transactional(readOnly = true)
    public StatusStatisticsResponse getFinishedStatistics(Long userId) {
        return new StatusStatisticsResponse(UsageStatus.FINISHED, countUnitsByStatus(userId, UsageStatus.FINISHED));
    }

    @Transactional(readOnly = true)
    public StatusStatisticsResponse getDiscardedStatistics(Long userId) {
        return new StatusStatisticsResponse(UsageStatus.DISCARDED, countUnitsByStatus(userId, UsageStatus.DISCARDED));
    }

    @Transactional(readOnly = true)
    public RepurchaseStatisticsResponse getRepurchaseStatistics(Long userId) {
        List<RepurchaseProductResponse> products = productRepository.findByUserIdOrderByCreatedAtDesc(userId)
            .stream()
            .map(this::toRepurchaseProductResponse)
            .filter(response -> response.registeredDateCount() >= 2)
            .toList();

        return new RepurchaseStatisticsResponse(products.size(), products);
    }

    @Transactional(readOnly = true)
    public List<StatusChangedProductUnitResponse> getFinishedProducts(Long userId) {
        return getStatusChangedProducts(userId, UsageStatus.FINISHED);
    }

    @Transactional(readOnly = true)
    public List<StatusChangedProductUnitResponse> getDiscardedProducts(Long userId) {
        return getStatusChangedProducts(userId, UsageStatus.DISCARDED);
    }

    private RepurchaseProductResponse toRepurchaseProductResponse(Product product) {
        long registeredDateCount = product.getUnits()
            .stream()
            .map(ProductUnit::getRegisteredDate)
            .collect(Collectors.toSet())
            .size();

        return new RepurchaseProductResponse(
            product.getId(),
            product.getBrand(),
            product.getProductName(),
            product.getUnits().size(),
            registeredDateCount
        );
    }

    private long unitCount(List<Product> products) {
        return products.stream()
            .mapToLong(product -> product.getUnits().size())
            .sum();
    }

    private long countUnitsByStatus(Long userId, UsageStatus usageStatus) {
        return productRepository.findByUserIdOrderByCreatedAtDesc(userId)
            .stream()
            .flatMap(product -> product.getUnits().stream())
            .filter(unit -> unit.getUsageStatus() == usageStatus)
            .count();
    }

    private List<StatusChangedProductUnitResponse> getStatusChangedProducts(Long userId, UsageStatus usageStatus) {
        return productUnitRepository.findByUserIdAndUsageStatusOrderByUpdatedAtDesc(userId, usageStatus)
            .stream()
            .map(unit -> StatusChangedProductUnitResponse.from(
                unit,
                findLatestStatusChangedDate(unit, usageStatus),
                null
            ))
            .sorted(Comparator.comparing(
                StatusChangedProductUnitResponse::statusChangedDate,
                Comparator.nullsLast(Comparator.reverseOrder())
            ))
            .toList();
    }

    private java.time.LocalDateTime findLatestStatusChangedDate(ProductUnit unit, UsageStatus usageStatus) {
        return productStatusLogRepository.findChangedDatesByProductUnitIdAndToStatus(
                unit.getId(),
                usageStatus,
                PageRequest.of(0, 1)
            )
            .stream()
            .findFirst()
            .orElse(null);
    }
}
