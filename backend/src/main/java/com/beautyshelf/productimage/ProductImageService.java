package com.beautyshelf.productimage;

import com.beautyshelf.product.Product;
import com.beautyshelf.product.ProductDetailResponse;
import com.beautyshelf.product.ProductImageSourceType;
import com.beautyshelf.product.ProductNotFoundException;
import com.beautyshelf.product.ProductRepository;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
public class ProductImageService {

    private final ProductImageProvider productImageProvider;
    private final ProductRepository productRepository;

    public ProductImageService(ProductImageProvider productImageProvider, ProductRepository productRepository) {
        this.productImageProvider = productImageProvider;
        this.productRepository = productRepository;
    }

    @Transactional(readOnly = true)
    public List<ProductImageCandidateResponse> findCandidates(String brand, String productName, String shadeName) {
        return productImageProvider.findCandidates(new ProductImageSearchQuery(brand, productName, shadeName));
    }

    @Transactional
    public ProductDetailResponse selectCandidate(Long userId, Long productId, ProductImageSelectRequest request) {
        Product product = getOwnedProduct(userId, productId);
        product.updateImage(
            request.imageUrl().trim(),
            ProductImageSourceType.NAVER,
            blankToNull(request.sourceUrl()),
            blankToNull(request.productId())
        );

        return ProductDetailResponse.from(product);
    }

    @Transactional
    public ProductDetailResponse registerDirectUrl(Long userId, Long productId, ProductImageUrlRequest request) {
        Product product = getOwnedProduct(userId, productId);
        product.updateImage(
            request.imageUrl().trim(),
            ProductImageSourceType.DIRECT,
            blankToNull(request.sourceUrl()),
            null
        );

        return ProductDetailResponse.from(product);
    }

    private Product getOwnedProduct(Long userId, Long productId) {
        return productRepository.findByIdAndUserId(productId, userId)
            .orElseThrow(ProductNotFoundException::new);
    }

    private String blankToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }
}
