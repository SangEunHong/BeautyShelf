package com.beautyshelf.productimage;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.springframework.util.StringUtils;

public record ProductImageSearchQuery(
    String brand,
    String productName,
    String shadeName
) {

    public String toKakaoImageSearchText() {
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
        if (!terms.isEmpty()) {
            terms.add("화장품");
        }

        return String.join(" ", terms);
    }

    public String displayName() {
        String product = normalizeWhitespace(productName);
        return StringUtils.hasText(product) ? product : normalizeWhitespace(brand);
    }

    private String normalizeWhitespace(String value) {
        return StringUtils.hasText(value) ? value.trim().replaceAll("\\s+", " ") : "";
    }

    private boolean containsIgnoringWhitespace(String value, String target) {
        return value.replaceAll("\\s+", "").toLowerCase(Locale.ROOT)
            .contains(target.replaceAll("\\s+", "").toLowerCase(Locale.ROOT));
    }
}
