package com.beautyshelf.product;

import java.util.Locale;
import java.util.Map;

/** Keeps only explicitly verified product-brand aliases together. */
public final class ProductBrandCanonicalizer {

    private static final Map<String, String> VERIFIED_ALIASES = Map.of(
        "hera", "hera",
        "헤라", "hera"
    );

    private ProductBrandCanonicalizer() {
    }

    public static String canonicalize(String value) {
        String normalized = value == null ? "" : value.trim().toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
        return VERIFIED_ALIASES.getOrDefault(normalized, normalized);
    }
}
