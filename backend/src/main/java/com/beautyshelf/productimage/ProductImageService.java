package com.beautyshelf.productimage;

import com.beautyshelf.product.AcquisitionEventRepository;
import com.beautyshelf.product.Product;
import com.beautyshelf.product.ProductDetailResponse;
import com.beautyshelf.product.ProductImageSourceType;
import com.beautyshelf.product.ProductNotFoundException;
import com.beautyshelf.product.ProductRepository;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
public class ProductImageService {

    private final ProductImageProvider productImageProvider;
    private final ProductRepository productRepository;
    private final AcquisitionEventRepository acquisitionEventRepository;
    private final ProductImageUrlVerifier imageUrlVerifier;

    public ProductImageService(
        ProductImageProvider productImageProvider,
        ProductRepository productRepository,
        AcquisitionEventRepository acquisitionEventRepository,
        ProductImageUrlVerifier imageUrlVerifier
    ) {
        this.productImageProvider = productImageProvider;
        this.productRepository = productRepository;
        this.acquisitionEventRepository = acquisitionEventRepository;
        this.imageUrlVerifier = imageUrlVerifier;
    }

    @Transactional(readOnly = true)
    public List<ProductImageCandidateResponse> findCandidates(
        Long userId,
        String brand,
        String productName,
        String shadeName
    ) {
        ProductImageSearchQuery query = new ProductImageSearchQuery(brand, productName, shadeName);
        List<ProductImageCandidateResponse> providerCandidates = productImageProvider.findCandidates(query);
        ProductImageCandidateResponse reusableCandidate = findReusableCandidate(userId, query);
        if (reusableCandidate == null) {
            return providerCandidates;
        }

        LinkedHashMap<String, ProductImageCandidateResponse> candidatesByUrl = new java.util.LinkedHashMap<>();
        candidatesByUrl.put(reusableCandidate.imageUrl(), reusableCandidate);
        for (ProductImageCandidateResponse candidate : providerCandidates) {
            candidatesByUrl.putIfAbsent(candidate.imageUrl(), candidate);
            if (candidatesByUrl.size() == 3) {
                break;
            }
        }
        return candidatesByUrl.values().stream().limit(3).toList();
    }

    private ProductImageCandidateResponse findReusableCandidate(Long userId, ProductImageSearchQuery query) {
        for (Product product : productRepository.findTop50ByUserIdAndImageUrlIsNotNullOrderByUpdatedAtDesc(userId)) {
            if (!query.normalizedBrand().equals(normalizeIdentity(product.getBrand()))
                || !query.normalizedProductName().equals(normalizeIdentity(product.getProductName()))
                || !imageUrlVerifier.isAccessibleImage(product.getImageUrl())) {
                continue;
            }
            return new ProductImageCandidateResponse(
                "기존 선택 이미지",
                product.getImageUrl(),
                product.getImageSourceUrl(),
                product.getImageProductId(),
                "기존 선택 이미지",
                Integer.MAX_VALUE
            );
        }
        return null;
    }

    private String normalizeIdentity(String value) {
        return StringUtils.hasText(value)
            ? value.trim().replaceAll("\\s+", "").toLowerCase(Locale.ROOT)
            : "";
    }

    public ProductImageUrlValidationResponse validateDirectUrl(ProductImageUrlRequest request) {
        validateImageUrl(request.imageUrl());
        return new ProductImageUrlValidationResponse(true);
    }

    @Transactional
    public ProductDetailResponse selectCandidate(Long userId, Long productId, ProductImageSelectRequest request) {
        Product product = getOwnedProduct(userId, productId);
        product.updateImage(
            request.imageUrl().trim(),
            ProductImageSourceType.KAKAO,
            blankToNull(request.sourceUrl()),
            blankToNull(request.productId())
        );

        return ProductDetailResponse.from(product, isRepurchaseProduct(product));
    }

    @Transactional
    public ProductDetailResponse registerDirectUrl(Long userId, Long productId, ProductImageUrlRequest request) {
        Product product = getOwnedProduct(userId, productId);
        validateImageUrl(request.imageUrl());
        product.updateImage(
            request.imageUrl().trim(),
            ProductImageSourceType.DIRECT,
            blankToNull(request.sourceUrl()),
            null
        );

        return ProductDetailResponse.from(product, isRepurchaseProduct(product));
    }

    private void validateImageUrl(String imageUrl) {
        ProductImageUrlVerificationResult result = imageUrlVerifier.verify(imageUrl);
        if (!result.isValid()) {
            throw ProductImageUrlValidationException.from(result);
        }
    }

    private Product getOwnedProduct(Long userId, Long productId) {
        return productRepository.findByIdAndUserId(productId, userId)
            .orElseThrow(ProductNotFoundException::new);
    }

    private boolean isRepurchaseProduct(Product product) {
        return acquisitionEventRepository.countNonEmptyRepurchaseEventsByProductId(product.getId()) > 0;
    }

    private String blankToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }
}
