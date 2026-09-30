package com.beautyshelf.ocr;

import com.beautyshelf.common.error.AdminApiException;
import org.springframework.http.HttpStatus;

public class ProductOcrException extends AdminApiException {
    public ProductOcrException(HttpStatus status, String code, String message) {
        super(status, code, message);
    }
}
