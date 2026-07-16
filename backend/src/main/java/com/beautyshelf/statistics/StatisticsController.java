package com.beautyshelf.statistics;

import com.beautyshelf.common.api.ApiResponse;
import com.beautyshelf.security.AuthenticatedUser;
import java.util.List;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/statistics")
public class StatisticsController {

    private final StatisticsService statisticsService;

    public StatisticsController(StatisticsService statisticsService) {
        this.statisticsService = statisticsService;
    }

    @GetMapping("/brands")
    public ApiResponse<List<BrandStatisticsResponse>> getBrandStatistics(
        @AuthenticationPrincipal AuthenticatedUser principal
    ) {
        return ApiResponse.ok(statisticsService.getBrandStatistics(principal.userId()));
    }

    @GetMapping("/categories")
    public ApiResponse<List<CategoryStatisticsResponse>> getCategoryStatistics(
        @AuthenticationPrincipal AuthenticatedUser principal
    ) {
        return ApiResponse.ok(statisticsService.getCategoryStatistics(principal.userId()));
    }

    @GetMapping("/finished")
    public ApiResponse<StatusStatisticsResponse> getFinishedStatistics(
        @AuthenticationPrincipal AuthenticatedUser principal
    ) {
        return ApiResponse.ok(statisticsService.getFinishedStatistics(principal.userId()));
    }

    @GetMapping("/discarded")
    public ApiResponse<StatusStatisticsResponse> getDiscardedStatistics(
        @AuthenticationPrincipal AuthenticatedUser principal
    ) {
        return ApiResponse.ok(statisticsService.getDiscardedStatistics(principal.userId()));
    }

    @GetMapping("/repurchases")
    public ApiResponse<RepurchaseStatisticsResponse> getRepurchaseStatistics(
        @AuthenticationPrincipal AuthenticatedUser principal
    ) {
        return ApiResponse.ok(statisticsService.getRepurchaseStatistics(principal.userId()));
    }

    @GetMapping("/finished/products")
    public ApiResponse<List<StatusChangedProductUnitResponse>> getFinishedProducts(
        @AuthenticationPrincipal AuthenticatedUser principal
    ) {
        return ApiResponse.ok(statisticsService.getFinishedProducts(principal.userId()));
    }

    @GetMapping("/discarded/products")
    public ApiResponse<List<StatusChangedProductUnitResponse>> getDiscardedProducts(
        @AuthenticationPrincipal AuthenticatedUser principal
    ) {
        return ApiResponse.ok(statisticsService.getDiscardedProducts(principal.userId()));
    }
}
