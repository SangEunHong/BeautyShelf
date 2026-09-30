package com.beautyshelf.category;

import com.beautyshelf.common.api.ApiResponse;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import com.beautyshelf.security.AuthenticatedUser;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/categories")
@PreAuthorize("hasRole('ADMIN')")
public class AdminCategoryController {

    private final AdminCategoryService adminCategoryService;

    public AdminCategoryController(AdminCategoryService adminCategoryService) {
        this.adminCategoryService = adminCategoryService;
    }

    @GetMapping
    public ApiResponse<List<AdminCategoryResponse>> getCategories() {
        return ApiResponse.ok(adminCategoryService.getCategories());
    }

    @PostMapping
    public ResponseEntity<ApiResponse<AdminCategoryResponse>> createCategory(
        @AuthenticationPrincipal AuthenticatedUser principal,
        @Valid @RequestBody AdminCategoryCreateRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(ApiResponse.ok(adminCategoryService.createCategory(principal.userId(), request)));
    }

    @PatchMapping("/{categoryId}")
    public ApiResponse<AdminCategoryResponse> updateCategory(
        @AuthenticationPrincipal AuthenticatedUser principal,
        @PathVariable Long categoryId,
        @RequestBody AdminCategoryUpdateRequest request
    ) {
        return ApiResponse.ok(adminCategoryService.updateCategory(principal.userId(), categoryId, request));
    }

    @PatchMapping("/order")
    public ApiResponse<List<AdminCategoryResponse>> updateOrder(
        @AuthenticationPrincipal AuthenticatedUser principal,
        @RequestBody AdminCategoryOrderRequest request
    ) {
        return ApiResponse.ok(adminCategoryService.updateOrder(principal.userId(), request));
    }

    @DeleteMapping("/{categoryId}")
    public ResponseEntity<Void> deleteCategory(@AuthenticationPrincipal AuthenticatedUser principal, @PathVariable Long categoryId) {
        adminCategoryService.deleteCategory(principal.userId(), categoryId);
        return ResponseEntity.noContent().build();
    }
}
