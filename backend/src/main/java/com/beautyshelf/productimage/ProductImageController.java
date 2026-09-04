package com.beautyshelf.productimage;

import com.beautyshelf.common.api.ApiResponse;
import com.beautyshelf.product.ProductDetailResponse;
import com.beautyshelf.security.AuthenticatedUser;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class ProductImageController {

    private final ProductImageService productImageService;

    public ProductImageController(ProductImageService productImageService) {
        this.productImageService = productImageService;
    }

    @GetMapping("/product-images/candidates")
    public ApiResponse<List<ProductImageCandidateResponse>> findCandidates(
        @AuthenticationPrincipal AuthenticatedUser principal,
        @RequestParam(required = false) String brand,
        @RequestParam String productName,
        @RequestParam(required = false) String shadeName
    ) {
        return ApiResponse.ok(productImageService.findCandidates(principal.userId(), brand, productName, shadeName));
    }

    @PostMapping("/product-images/validate-url")
    public ApiResponse<ProductImageUrlValidationResponse> validateDirectUrl(
        @Valid @RequestBody ProductImageUrlRequest request
    ) {
        return ApiResponse.ok(productImageService.validateDirectUrl(request));
    }

    @PostMapping("/products/{productId}/image/select")
    public ApiResponse<ProductDetailResponse> selectCandidate(
        @AuthenticationPrincipal AuthenticatedUser principal,
        @PathVariable Long productId,
        @Valid @RequestBody ProductImageSelectRequest request
    ) {
        return ApiResponse.ok(productImageService.selectCandidate(principal.userId(), productId, request));
    }

    @PostMapping("/products/{productId}/image/url")
    public ApiResponse<ProductDetailResponse> registerDirectUrl(
        @AuthenticationPrincipal AuthenticatedUser principal,
        @PathVariable Long productId,
        @Valid @RequestBody ProductImageUrlRequest request
    ) {
        return ApiResponse.ok(productImageService.registerDirectUrl(principal.userId(), productId, request));
    }
}
