package com.beautyshelf.product;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ProductBrandCanonicalizerTest {

    @Test
    void heraEnglishAndKoreanRepresentationsShareCanonicalKey() {
        assertThat(ProductBrandCanonicalizer.canonicalize(" HERA "))
            .isEqualTo(ProductBrandCanonicalizer.canonicalize("헤라"));
    }

    @Test
    void unknownBrandsUseNormalizedValueWithoutGuessingAliases() {
        assertThat(ProductBrandCanonicalizer.canonicalize("  CLIO  ")).isEqualTo("clio");
        assertThat(ProductBrandCanonicalizer.canonicalize("클리오")).isEqualTo("클리오");
        assertThat(ProductBrandCanonicalizer.canonicalize("CLIO"))
            .isNotEqualTo(ProductBrandCanonicalizer.canonicalize("클리오"));
    }
}
