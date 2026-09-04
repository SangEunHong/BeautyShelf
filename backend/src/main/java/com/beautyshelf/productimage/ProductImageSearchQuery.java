package com.beautyshelf.productimage;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.springframework.util.StringUtils;

public record ProductImageSearchQuery(
    String brand,
    String productName,
    String shadeName
) {

    public String toKakaoImageSearchText() {
        List<String> searchTexts = toKakaoImageSearchTexts();
        return searchTexts.isEmpty() ? "" : searchTexts.get(0);
    }

    public List<String> toKakaoImageSearchTexts() {
        String baseText = baseSearchText();
        if (!StringUtils.hasText(baseText)) {
            return List.of();
        }

        Set<String> searchTexts = new LinkedHashSet<>();
        searchTexts.add(baseText);
        searchTexts.add(baseText + " 화장품");
        searchTexts.add(baseText + " 공식");
        return List.copyOf(searchTexts);
    }

    public String displayName() {
        String product = normalizeWhitespace(productName);
        return StringUtils.hasText(product) ? product : normalizeWhitespace(brand);
    }

    public String normalizedBrand() {
        return normalizeIdentity(brand);
    }

    public String normalizedProductName() {
        return normalizeIdentity(productName);
    }

    private String baseSearchText() {
        String normalizedBrand = normalizeWhitespace(brand);
        String normalizedProductName = normalizeWhitespace(productName);
        List<String> terms = new ArrayList<>();

        if (StringUtils.hasText(normalizedProductName)
            && (!StringUtils.hasText(normalizedBrand) || containsIgnoringWhitespace(normalizedProductName, normalizedBrand))) {
            terms.add(normalizedProductName);
        } else {
            if (StringUtils.hasText(normalizedBrand)) {
                terms.add(normalizedBrand);
            }
            if (StringUtils.hasText(normalizedProductName)) {
                terms.add(normalizedProductName);
            }
        }
        return String.join(" ", terms);
    }

    private String normalizeWhitespace(String value) {
        return StringUtils.hasText(value) ? value.trim().replaceAll("\\s+", " ") : "";
    }

    private String normalizeIdentity(String value) {
        return normalizeWhitespace(value).replaceAll("\\s+", "").toLowerCase(Locale.ROOT);
    }

    private boolean containsIgnoringWhitespace(String value, String target) {
        return normalizeIdentity(value).contains(normalizeIdentity(target));
    }
}
