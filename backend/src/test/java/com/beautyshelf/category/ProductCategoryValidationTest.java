package com.beautyshelf.category;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.beautyshelf.product.Product;
import com.beautyshelf.product.AcquisitionEventRepository;
import com.beautyshelf.product.ProductCreateRequest;
import com.beautyshelf.product.ProductDetailResponse;
import com.beautyshelf.product.ProductRepository;
import com.beautyshelf.product.ProductService;
import com.beautyshelf.product.ProductStatusLogRepository;
import com.beautyshelf.product.ProductType;
import com.beautyshelf.product.ProductUnitRepository;
import com.beautyshelf.product.ProductUnitRequest;
import com.beautyshelf.product.ProductUpdateRequest;
import com.beautyshelf.product.UsageStatus;
import com.beautyshelf.user.LoginType;
import com.beautyshelf.user.User;
import com.beautyshelf.user.UserRepository;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class ProductCategoryValidationTest {

    private final ProductRepository productRepository = mock(ProductRepository.class);
    private final ProductUnitRepository productUnitRepository = mock(ProductUnitRepository.class);
    private final AcquisitionEventRepository acquisitionEventRepository = mock(AcquisitionEventRepository.class);
    private final ProductStatusLogRepository productStatusLogRepository = mock(ProductStatusLogRepository.class);
    private final UserRepository userRepository = mock(UserRepository.class);
    private final CategoryRepository categoryRepository = mock(CategoryRepository.class);
    private final ProductService productService = new ProductService(
        productRepository,
        productUnitRepository,
        acquisitionEventRepository,
        productStatusLogRepository,
        userRepository,
        categoryRepository
    );

    @Test
    void createProductRejectsInactiveCategory() {
        User user = new User("user@example.com", "encoded", "User", LoginType.LOCAL);
        Category inactiveCategory = category(10L, "Inactive", false);
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(categoryRepository.findById(10L)).thenReturn(Optional.of(inactiveCategory));

        assertThatThrownBy(() -> productService.createProduct(1L, createRequest(10L)))
            .isInstanceOf(InactiveCategoryException.class)
            .hasMessage("비활성화된 카테고리는 선택할 수 없습니다.");
        verify(productRepository, never()).save(org.mockito.ArgumentMatchers.any(Product.class));
    }

    @Test
    void updateProductRejectsInactiveCategory() {
        Product product = mock(Product.class);
        when(product.getUnits()).thenReturn(new ArrayList<>());
        when(product.getCategory()).thenReturn(category(9L, "Current", true));
        when(productRepository.findByIdAndUserId(20L, 1L)).thenReturn(Optional.of(product));
        when(categoryRepository.findById(10L)).thenReturn(Optional.of(category(10L, "Inactive", false)));

        ProductUpdateRequest request = new ProductUpdateRequest(
            ProductType.NORMAL,
            "Brand",
            "Product",
            null,
            10L,
            null,
            null,
            null,
            null
        );

        assertThatThrownBy(() -> productService.updateProduct(1L, 20L, request))
            .isInstanceOf(InactiveCategoryException.class);
        verify(product, never()).update(
            org.mockito.ArgumentMatchers.any(),
            org.mockito.ArgumentMatchers.any(),
            org.mockito.ArgumentMatchers.any(),
            org.mockito.ArgumentMatchers.any(),
            org.mockito.ArgumentMatchers.any(),
            org.mockito.ArgumentMatchers.any(),
            org.mockito.ArgumentMatchers.any(),
            org.mockito.ArgumentMatchers.any(),
            org.mockito.ArgumentMatchers.any()
        );
    }

    @Test
    void updateProductAllowsRetainingExistingInactiveCategory() {
        Category inactiveCategory = category(10L, "Legacy category", false);
        Product product = mock(Product.class);
        when(product.getUnits()).thenReturn(new ArrayList<>());
        when(product.getCategory()).thenReturn(inactiveCategory);
        when(productRepository.findByIdAndUserId(20L, 1L)).thenReturn(Optional.of(product));
        when(categoryRepository.findById(10L)).thenReturn(Optional.of(inactiveCategory));

        ProductUpdateRequest request = new ProductUpdateRequest(
            ProductType.NORMAL,
            "Brand",
            "Product",
            null,
            10L,
            null,
            null,
            null,
            null
        );

        ProductDetailResponse response = productService.updateProduct(1L, 20L, request);

        assertThat(response.categoryId()).isEqualTo(10L);
        assertThat(response.categoryName()).isEqualTo("Legacy category");
    }

    @Test
    void existingProductStillReturnsInactiveCategoryName() {
        Category inactiveCategory = category(10L, "Legacy category", false);
        Product product = mock(Product.class);
        when(product.getUnits()).thenReturn(new ArrayList<>());
        when(product.getCategory()).thenReturn(inactiveCategory);
        when(productRepository.findByIdAndUserId(20L, 1L)).thenReturn(Optional.of(product));

        ProductDetailResponse response = productService.getProduct(1L, 20L);

        assertThat(response.categoryId()).isEqualTo(10L);
        assertThat(response.categoryName()).isEqualTo("Legacy category");
    }

    private ProductCreateRequest createRequest(Long categoryId) {
        return new ProductCreateRequest(
            ProductType.NORMAL,
            "Brand",
            "Product",
            null,
            categoryId,
            1,
            null,
            null,
            null,
            null,
            List.of(new ProductUnitRequest(
                LocalDate.now().plusMonths(1),
                UsageStatus.UNOPENED,
                null,
                null,
                null
            ))
        );
    }

    private Category category(Long id, String name, boolean active) {
        Category category = new Category();
        ReflectionTestUtils.setField(category, "id", id);
        ReflectionTestUtils.setField(category, "name", name);
        ReflectionTestUtils.setField(category, "active", active);
        return category;
    }
}
