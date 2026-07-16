package com.beautyshelf.common.error;

import com.beautyshelf.common.api.ApiError;
import com.beautyshelf.common.api.ApiResponse;
import com.beautyshelf.auth.DuplicateEmailException;
import com.beautyshelf.auth.email.EmailVerificationException;
import com.beautyshelf.notification.NotificationNotFoundException;
import com.beautyshelf.product.ProductNotFoundException;
import com.beautyshelf.product.ProductUnitNotFoundException;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.BadCredentialsException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiResponse<Void>> handleValidation(MethodArgumentNotValidException exception) {
        List<String> details = exception.getBindingResult()
            .getFieldErrors()
            .stream()
            .map(error -> error.getField() + ": " + error.getDefaultMessage())
            .toList();

        return ResponseEntity.badRequest()
            .body(ApiResponse.error(ApiError.of("VALIDATION_ERROR", "Invalid request.", details)));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiResponse<Void>> handleNotReadable(HttpMessageNotReadableException exception) {
        return ResponseEntity.badRequest()
            .body(ApiResponse.error(ApiError.of("INVALID_JSON", "Invalid request body.")));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ApiResponse<Void>> handleIllegalArgument(IllegalArgumentException exception) {
        return ResponseEntity.badRequest()
            .body(ApiResponse.error(ApiError.of("BAD_REQUEST", exception.getMessage())));
    }

    @ExceptionHandler(DuplicateEmailException.class)
    public ResponseEntity<ApiResponse<Void>> handleDuplicateEmail(DuplicateEmailException exception) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
            .body(ApiResponse.error(ApiError.of("DUPLICATE_EMAIL", exception.getMessage())));
    }

    @ExceptionHandler(EmailVerificationException.class)
    public ResponseEntity<ApiResponse<Void>> handleEmailVerification(EmailVerificationException exception) {
        return ResponseEntity.badRequest()
            .body(ApiResponse.error(ApiError.of(exception.getCode(), exception.getMessage())));
    }

    @ExceptionHandler(BadCredentialsException.class)
    public ResponseEntity<ApiResponse<Void>> handleBadCredentials(BadCredentialsException exception) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
            .body(ApiResponse.error(ApiError.of("INVALID_CREDENTIALS", "Invalid email or password.")));
    }

    @ExceptionHandler(ProductNotFoundException.class)
    public ResponseEntity<ApiResponse<Void>> handleProductNotFound(ProductNotFoundException exception) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
            .body(ApiResponse.error(ApiError.of("PRODUCT_NOT_FOUND", exception.getMessage())));
    }

    @ExceptionHandler(ProductUnitNotFoundException.class)
    public ResponseEntity<ApiResponse<Void>> handleProductUnitNotFound(ProductUnitNotFoundException exception) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
            .body(ApiResponse.error(ApiError.of("PRODUCT_UNIT_NOT_FOUND", exception.getMessage())));
    }

    @ExceptionHandler(NotificationNotFoundException.class)
    public ResponseEntity<ApiResponse<Void>> handleNotificationNotFound(NotificationNotFoundException exception) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
            .body(ApiResponse.error(ApiError.of("NOTIFICATION_NOT_FOUND", exception.getMessage())));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiResponse<Void>> handleException(Exception exception) {
        log.error("Unhandled exception", exception);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
            .body(ApiResponse.error(ApiError.of("INTERNAL_SERVER_ERROR", "Unexpected server error.")));
    }
}
