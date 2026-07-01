package com.beautyshelf.productimage;

import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.springframework.util.StringUtils;

public record ProductImageSearchQuery(
    String brand,
    String productName,
    String shadeName
) {

    public String toSearchText() {
        return Stream.of(brand, productName, shadeName)
            .filter(StringUtils::hasText)
            .map(String::trim)
            .collect(Collectors.joining(" "));
    }
}
