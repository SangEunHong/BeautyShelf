package com.beautyshelf.productimage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.beautyshelf.product.AcquisitionEventRepository;
import com.beautyshelf.product.Product;
import com.beautyshelf.product.ProductRepository;
import java.util.Optional;
import org.junit.jupiter.api.Test;

public class ProductImageServiceTest {

    @Test
    public void validatesAReachableDirectImageUrl() {
        ProductImageUrlVerifier verifier = verifier(ProductImageUrlVerificationResult.VALID);
        ProductImageService service = service(mock(ProductRepository.class), verifier);

        assertThat(service.validateDirectUrl(new ProductImageUrlRequest("https://images.example/product", null)).valid())
            .isTrue();
    }

    @Test
    public void rejectsAnHtmlProductPageWithAUsefulMessage() {
        ProductImageService service = service(mock(ProductRepository.class), verifier(ProductImageUrlVerificationResult.NOT_IMAGE));

        assertThatThrownBy(() -> service.validateDirectUrl(
            new ProductImageUrlRequest("https://shop.example/products/1", null)
        ))
            .isInstanceOf(ProductImageUrlValidationException.class)
            .hasMessageContaining("상품 상세 페이지가 아닌 이미지 자체 주소");
    }

    @Test
    public void doesNotSaveAnInvalidDirectImageUrl() {
        ProductRepository repository = mock(ProductRepository.class);
        Product product = mock(Product.class);
        when(repository.findByIdAndUserId(20L, 10L)).thenReturn(Optional.of(product));
        ProductImageService service = service(repository, verifier(ProductImageUrlVerificationResult.BLOCKED_ADDRESS));

        assertThatThrownBy(() -> service.registerDirectUrl(
            10L,
            20L,
            new ProductImageUrlRequest("http://127.0.0.1/image.jpg", null)
        )).isInstanceOf(ProductImageUrlValidationException.class);
        verify(product, never()).updateImage(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any());
    }

    @Test
    public void reusesTheCurrentUsersMatchingAccessibleImageAsTheFirstCandidate() {
        ProductRepository repository = mock(ProductRepository.class);
        Product matching = mock(Product.class);
        when(matching.getBrand()).thenReturn(" Rom&nd ");
        when(matching.getProductName()).thenReturn("Juicy   Tint");
        when(matching.getImageUrl()).thenReturn("https://saved.example/product.jpg");
        when(matching.getImageSourceUrl()).thenReturn("https://shop.example/product/1");
        when(repository.findTop50ByUserIdAndImageUrlIsNotNullOrderByUpdatedAtDesc(10L)).thenReturn(java.util.List.of(matching));

        ProductImageProvider provider = mock(ProductImageProvider.class);
        when(provider.findCandidates(org.mockito.ArgumentMatchers.any())).thenReturn(java.util.List.of(
            new ProductImageCandidateResponse("판매처", "https://new.example/1.jpg", null, null, "판매처", 100),
            new ProductImageCandidateResponse("판매처", "https://new.example/2.jpg", null, null, "판매처", 90),
            new ProductImageCandidateResponse("판매처", "https://new.example/3.jpg", null, null, "판매처", 80)
        ));
        ProductImageService service = new ProductImageService(
            provider,
            repository,
            mock(AcquisitionEventRepository.class),
            verifier(ProductImageUrlVerificationResult.VALID)
        );

        assertThat(service.findCandidates(10L, "rom&nd", "Juicy Tint", null))
            .extracting(ProductImageCandidateResponse::imageUrl)
            .containsExactly(
                "https://saved.example/product.jpg",
                "https://new.example/1.jpg",
                "https://new.example/2.jpg"
            );
    }
    private ProductImageService service(ProductRepository repository, ProductImageUrlVerifier verifier) {
        return new ProductImageService(
            mock(ProductImageProvider.class),
            repository,
            mock(AcquisitionEventRepository.class),
            verifier
        );
    }

    private ProductImageUrlVerifier verifier(ProductImageUrlVerificationResult result) {
        return new ProductImageUrlVerifier() {
            @Override
            public boolean isAccessibleImage(String imageUrl) {
                return result.isValid();
            }

            @Override
            public ProductImageUrlVerificationResult verify(String imageUrl) {
                return result;
            }
        };
    }
}
