package com.beautyshelf.productimage;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import java.net.URI;
import org.springframework.util.StringUtils;

public class HttpSourceUrlValidator implements ConstraintValidator<HttpSourceUrl, String> {
    @Override
    public boolean isValid(String value, ConstraintValidatorContext context) {
        // Both image services already normalize an omitted/blank source to null.
        if (!StringUtils.hasText(value)) {
            return true;
        }
        try {
            URI uri = URI.create(value.trim());
            return uri.isAbsolute()
                && ("http".equalsIgnoreCase(uri.getScheme()) || "https".equalsIgnoreCase(uri.getScheme()))
                && StringUtils.hasText(uri.getHost());
        } catch (IllegalArgumentException exception) {
            return false;
        }
    }
}
