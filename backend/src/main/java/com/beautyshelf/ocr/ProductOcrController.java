package com.beautyshelf.ocr;

import com.beautyshelf.common.api.ApiResponse;
import com.beautyshelf.security.AuthenticatedUser;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/product-ocr")
public class ProductOcrController {
    private final ProductOcrService service;

    public ProductOcrController(ProductOcrService service) {
        this.service = service;
    }

    @PostMapping("/analyze")
    public ApiResponse<ProductOcrRawResponse> analyze(
        @AuthenticationPrincipal AuthenticatedUser principal,
        @RequestPart("image") MultipartFile image
    ) {
        return ApiResponse.ok(service.analyze(principal.userId(), image));
    }
}
