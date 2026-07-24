package com.beautyshelf.config;

import java.net.URI;
import java.util.Arrays;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.StringUtils;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class WebConfig implements WebMvcConfigurer {

    private final String[] allowedOrigins;

    public WebConfig(@Value("${app.cors.allowed-origins}") String allowedOrigins) {
        this.allowedOrigins = parseAllowedOrigins(allowedOrigins);
    }

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/api/**")
            .allowedOrigins(allowedOrigins)
            .allowedMethods("GET", "POST", "PATCH", "PUT", "DELETE", "OPTIONS")
            .allowedHeaders("*");
    }

    static String[] parseAllowedOrigins(String configuredOrigins) {
        if (!StringUtils.hasText(configuredOrigins)) {
            throw new IllegalArgumentException("FRONTEND_ORIGIN must contain at least one origin.");
        }

        String[] normalizedOrigins = Arrays.stream(configuredOrigins.split(","))
            .map(String::trim)
            .filter(StringUtils::hasText)
            .map(WebConfig::normalizeOrigin)
            .distinct()
            .toArray(String[]::new);
        if (normalizedOrigins.length == 0) {
            throw new IllegalArgumentException("FRONTEND_ORIGIN must contain at least one origin.");
        }

        return normalizedOrigins;
    }

    private static String normalizeOrigin(String configuredOrigin) {
        if ("*".equals(configuredOrigin)) {
            throw new IllegalArgumentException("FRONTEND_ORIGIN must not contain a wildcard origin.");
        }

        URI origin;
        try {
            origin = URI.create(configuredOrigin);
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException("FRONTEND_ORIGIN contains an invalid origin.", exception);
        }

        boolean validScheme = "http".equalsIgnoreCase(origin.getScheme())
            || "https".equalsIgnoreCase(origin.getScheme());
        boolean validPath = origin.getPath() == null
            || origin.getPath().isEmpty()
            || "/".equals(origin.getPath());
        if (!validScheme
            || !StringUtils.hasText(origin.getHost())
            || !validPath
            || origin.getQuery() != null
            || origin.getFragment() != null
            || origin.getUserInfo() != null) {
            throw new IllegalArgumentException("FRONTEND_ORIGIN must contain only HTTP(S) origins.");
        }

        return origin.getScheme().toLowerCase() + "://" + origin.getRawAuthority();
    }
}
