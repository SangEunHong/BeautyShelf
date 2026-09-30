package com.beautyshelf.product;

import com.beautyshelf.common.api.ApiResponse;
import com.beautyshelf.security.AuthenticatedUser;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class ProductController {

    private final ProductService productService;

    public ProductController(ProductService productService) {
        this.productService = productService;
    }

    @PostMapping("/products")
    public ApiResponse<ProductDetailResponse> createProduct(
        @AuthenticationPrincipal AuthenticatedUser principal,
        @Valid @RequestBody ProductCreateRequest request
    ) {
        return ApiResponse.ok(productService.createProduct(principal.userId(), request));
    }

    @PostMapping("/products/duplicate-candidates")
    public ApiResponse<List<ProductDuplicateCandidateResponse>> getDuplicateCandidates(
        @AuthenticationPrincipal AuthenticatedUser principal,
        @RequestBody ProductDuplicateCandidateRequest request
    ) {
        return ApiResponse.ok(productService.getDuplicateCandidates(principal.userId(), request));
    }

    @GetMapping("/products")
    public ApiResponse<List<ProductListResponse>> getProducts(
        @AuthenticationPrincipal AuthenticatedUser principal,
        @RequestParam(required = false) String status,
        @RequestParam(required = false) ProductType type,
        @RequestParam(required = false) Long categoryId,
        @RequestParam(required = false) Integer expiringWithinDays
    ) {
        return ApiResponse.ok(productService.getProducts(
            principal.userId(),
            status,
            type,
            categoryId,
            expiringWithinDays
        ));
    }

    @GetMapping("/products/{productId}")
    public ApiResponse<ProductDetailResponse> getProduct(
        @AuthenticationPrincipal AuthenticatedUser principal,
        @PathVariable Long productId
    ) {
        return ApiResponse.ok(productService.getProduct(principal.userId(), productId));
    }

    @PatchMapping("/products/{productId}")
    public ApiResponse<ProductDetailResponse> updateProduct(
        @AuthenticationPrincipal AuthenticatedUser principal,
        @PathVariable Long productId,
        @Valid @RequestBody ProductUpdateRequest request
    ) {
        return ApiResponse.ok(productService.updateProduct(principal.userId(), productId, request));
    }

    @PatchMapping("/products/{productId}/featured-unit/{unitId}")
    public ApiResponse<ProductDetailResponse> selectFeaturedProductUnit(
        @AuthenticationPrincipal AuthenticatedUser principal,
        @PathVariable Long productId,
        @PathVariable Long unitId
    ) {
        return ApiResponse.ok(productService.selectFeaturedProductUnit(principal.userId(), productId, unitId));
    }

    @DeleteMapping("/products/{productId}")
    public ApiResponse<Void> deleteProduct(
        @AuthenticationPrincipal AuthenticatedUser principal,
        @PathVariable Long productId
    ) {
        productService.deleteProduct(principal.userId(), productId);
        return ApiResponse.ok(null);
    }

    @PostMapping("/products/{productId}/units")
    public ApiResponse<ProductUnitResponse> addProductUnit(
        @AuthenticationPrincipal AuthenticatedUser principal,
        @PathVariable Long productId,
        @Valid @RequestBody ProductUnitRequest request
    ) {
        return ApiResponse.ok(productService.addProductUnit(principal.userId(), productId, request));
    }

    @PostMapping("/products/{productId}/units/bulk")
    public ApiResponse<List<ProductUnitResponse>> addProductUnits(
        @AuthenticationPrincipal AuthenticatedUser principal,
        @PathVariable Long productId,
        @Valid @RequestBody ProductUnitBulkCreateRequest request
    ) {
        return ApiResponse.ok(productService.addProductUnits(principal.userId(), productId, request));
    }

    @GetMapping("/products/{productId}/units")
    public ApiResponse<List<ProductUnitResponse>> getProductUnits(
        @AuthenticationPrincipal AuthenticatedUser principal,
        @PathVariable Long productId
    ) {
        return ApiResponse.ok(productService.getProductUnits(principal.userId(), productId));
    }

    @PatchMapping("/product-units/{unitId}")
    public ApiResponse<ProductUnitResponse> updateProductUnit(
        @AuthenticationPrincipal AuthenticatedUser principal,
        @PathVariable Long unitId,
        @Valid @RequestBody ProductUnitUpdateRequest request
    ) {
        return ApiResponse.ok(productService.updateProductUnit(principal.userId(), unitId, request));
    }

    @PatchMapping("/product-units/{unitId}/usage-deadline")
    public ApiResponse<ProductUnitResponse> updateProductUnitUsageDeadline(
        @AuthenticationPrincipal AuthenticatedUser principal,
        @PathVariable Long unitId,
        @Valid @RequestBody UsageDeadlinePolicyRequest request
    ) {
        return ApiResponse.ok(productService.updateProductUnitUsageDeadline(principal.userId(), unitId, request.policy()));
    }

    @PatchMapping("/product-units/{unitId}/open")
    public ApiResponse<ProductUnitResponse> openProductUnit(
        @AuthenticationPrincipal AuthenticatedUser principal,
        @PathVariable Long unitId
    ) {
        return ApiResponse.ok(productService.openProductUnit(principal.userId(), unitId));
    }

    @PatchMapping("/product-units/{unitId}/finish")
    public ApiResponse<ProductUnitResponse> finishProductUnit(
        @AuthenticationPrincipal AuthenticatedUser principal,
        @PathVariable Long unitId
    ) {
        return ApiResponse.ok(productService.finishProductUnit(principal.userId(), unitId));
    }

    @PatchMapping("/product-units/{unitId}/discard")
    public ApiResponse<ProductUnitResponse> discardProductUnit(
        @AuthenticationPrincipal AuthenticatedUser principal,
        @PathVariable Long unitId
    ) {
        return ApiResponse.ok(productService.discardProductUnit(principal.userId(), unitId));
    }

    @DeleteMapping("/product-units/{unitId}")
    public ApiResponse<Void> deleteProductUnit(
        @AuthenticationPrincipal AuthenticatedUser principal,
        @PathVariable Long unitId
    ) {
        productService.deleteProductUnit(principal.userId(), unitId);
        return ApiResponse.ok(null);
    }
}
