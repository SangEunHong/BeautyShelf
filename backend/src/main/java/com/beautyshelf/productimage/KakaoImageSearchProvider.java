package com.beautyshelf.productimage;

import java.net.URI;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

@Component
public class KakaoImageSearchProvider implements ProductImageProvider {

    private static final int CANDIDATE_LIMIT = 3;
    private static final int MINIMUM_IMAGE_SIZE = 120;

    private final KakaoImageSearchClient kakaoImageSearchClient;

    public KakaoImageSearchProvider(KakaoImageSearchClient kakaoImageSearchClient) {
        this.kakaoImageSearchClient = kakaoImageSearchClient;
    }

    @Override
    public List<ProductImageCandidateResponse> findCandidates(ProductImageSearchQuery query) {
        String searchText = query.toKakaoImageSearchText();
        if (!StringUtils.hasText(searchText)) {
            return List.of();
        }

        Set<String> seenImageUrls = new LinkedHashSet<>();
        return kakaoImageSearchClient.search(searchText)
            .stream()
            .filter(this::hasUsableDimensions)
            .map(document -> toCandidate(document, query))
            .filter(candidate -> candidate != null && seenImageUrls.add(candidate.imageUrl()))
            .limit(CANDIDATE_LIMIT)
            .toList();
    }

    private ProductImageCandidateResponse toCandidate(KakaoImageSearchDocument document, ProductImageSearchQuery query) {
        String imageUrl = selectImageUrl(document);
        if (imageUrl == null) {
            return null;
        }

        String title = StringUtils.hasText(document.displaySiteName())
            ? document.displaySiteName().trim()
            : query.displayName();
        return new ProductImageCandidateResponse(
            title,
            imageUrl,
            blankToNull(document.docUrl()),
            null,
            blankToNull(document.displaySiteName()),
            qualityScore(document)
        );
    }

    private boolean hasUsableDimensions(KakaoImageSearchDocument document) {
        return document.width() != null
            && document.height() != null
            && document.width() >= MINIMUM_IMAGE_SIZE
            && document.height() >= MINIMUM_IMAGE_SIZE;
    }

    private String selectImageUrl(KakaoImageSearchDocument document) {
        if (isHttpsUrl(document.imageUrl())) {
            return document.imageUrl().trim();
        }
        if (isHttpsUrl(document.thumbnailUrl())) {
            return document.thumbnailUrl().trim();
        }
        if (isHttpUrl(document.imageUrl())) {
            return document.imageUrl().trim();
        }
        if (isHttpUrl(document.thumbnailUrl())) {
            return document.thumbnailUrl().trim();
        }
        return null;
    }

    private boolean isHttpsUrl(String value) {
        return hasScheme(value, "https");
    }

    private boolean isHttpUrl(String value) {
        return hasScheme(value, "http");
    }

    private boolean hasScheme(String value, String scheme) {
        if (!StringUtils.hasText(value)) {
            return false;
        }
        try {
            URI uri = URI.create(value.trim());
            return scheme.equalsIgnoreCase(uri.getScheme()) && StringUtils.hasText(uri.getHost());
        } catch (IllegalArgumentException exception) {
            return false;
        }
    }

    private int qualityScore(KakaoImageSearchDocument document) {
        int shortestEdge = Math.min(document.width(), document.height());
        return Math.min(100, 60 + shortestEdge / 10);
    }

    private String blankToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }
}