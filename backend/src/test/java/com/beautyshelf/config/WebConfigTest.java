package com.beautyshelf.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class WebConfigTest {

    @Test
    void normalizesTrailingSlashesAndRemovesDuplicates() {
        assertThat(WebConfig.parseAllowedOrigins(
            "https://beautyshelf.example/, https://preview.example, https://beautyshelf.example"
        )).containsExactly(
            "https://beautyshelf.example",
            "https://preview.example"
        );
    }

    @Test
    void rejectsWildcardOrigins() {
        assertThatThrownBy(() -> WebConfig.parseAllowedOrigins("*"))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("wildcard");
    }

    @Test
    void rejectsAnEmptyOriginList() {
        assertThatThrownBy(() -> WebConfig.parseAllowedOrigins(" , "))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("at least one origin");
    }

    @Test
    void rejectsOriginsContainingPaths() {
        assertThatThrownBy(() -> WebConfig.parseAllowedOrigins("https://beautyshelf.example/app"))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("HTTP(S) origins");
    }
}
