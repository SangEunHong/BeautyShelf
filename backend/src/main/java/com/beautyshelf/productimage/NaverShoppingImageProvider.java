package com.beautyshelf.productimage;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.util.HtmlUtils;

@Component
public class NaverShoppingImageProvider implements ProductImageProvider {

    private static final int NAVER_DISPLAY_COUNT = 20;
    private static final int CANDIDATE_LIMIT = 5;

    private final NaverShoppingClient naverShoppingClient;

    public NaverShoppingImageProvider(NaverShoppingClient naverShoppingClient) {
        this.naverShoppingClient = naverShoppingClient;
    }

    @Override
    public List<ProductImageCandidateResponse> findCandidates(ProductImageSearchQuery query) {
        String searchText = query.toSearchText();
        if (!StringUtils.hasText(searchText)) {
            return List.of();
        }

        return naverShoppingClient.search(searchText, NAVER_DISPLAY_COUNT)
            .stream()
            .filter(item -> StringUtils.hasText(item.image()))
            .map(item -> toCandidate(item, query))
            .sorted(Comparator.comparing(ProductImageCandidateResponse::score).reversed())
            .limit(CANDIDATE_LIMIT)
            .toList();
    }

    private ProductImageCandidateResponse toCandidate(NaverShoppingItem item, ProductImageSearchQuery query) {
        String title = stripHtml(item.title());

        return new ProductImageCandidateResponse(
            title,
            item.image(),
            item.link(),
            item.productId(),
            item.mallName(),
            score(title, query)
        );
    }

    private int score(String title, ProductImageSearchQuery query) {
        String normalizedTitle = normalize(title);
        int score = 0;

        if (contains(normalizedTitle, query.brand())) {
            score += 40;
        }
        if (contains(normalizedTitle, query.productName())) {
            score += 45;
        }
        if (contains(normalizedTitle, query.shadeName())) {
            score += 15;
        }

        return score;
    }

    private boolean contains(String normalizedTitle, String value) {
        return StringUtils.hasText(value) && normalizedTitle.contains(normalize(value));
    }

    private String normalize(String value) {
        return value == null ? "" : value.toLowerCase(Locale.ROOT).replaceAll("\\s+", "");
    }

    private String stripHtml(String value) {
        return value == null ? "" : HtmlUtils.htmlUnescape(value.replaceAll("<[^>]*>", ""));
    }
}
