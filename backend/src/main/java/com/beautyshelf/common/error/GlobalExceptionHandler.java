package com.beautyshelf.common.error;

import com.beautyshelf.common.api.ApiError;
import com.beautyshelf.common.api.ApiResponse;
import com.beautyshelf.auth.DuplicateEmailException;
import com.beautyshelf.auth.DuplicateNicknameException;
import com.beautyshelf.auth.SignupConflictException;
import com.beautyshelf.auth.email.EmailVerificationException;
import com.beautyshelf.auth.ratelimit.AuthRateLimitException;
import com.beautyshelf.notification.NotificationNotFoundException;
import com.beautyshelf.category.InactiveCategoryException;
import com.beautyshelf.product.ProductNotFoundException;
import com.beautyshelf.productimage.ProductImageSearchException;
import com.beautyshelf.productimage.ProductImageUrlValidationException;
import com.beautyshelf.product.ProductUnitNotFoundException;
import com.beautyshelf.security.AccountStatusException;
import com.beautyshelf.withdrawal.RejoinCooldownActiveException;
import com.beautyshelf.withdrawal.RejoinCooldownResponse;
import com.beautyshelf.withdrawal.WithdrawalConfirmationMismatchException;
import com.beautyshelf.withdrawal.WithdrawalPasswordMismatchException;
import com.beautyshelf.withdrawal.AdminWithdrawalNotAllowedException;
import com.beautyshelf.withdrawal.KakaoUnlinkException;
import com.beautyshelf.ocr.ProductOcrException;
import jakarta.persistence.OptimisticLockException;
import java.util.List;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpHeaders;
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

    @ExceptionHandler({OptimisticLockingFailureException.class, OptimisticLockException.class})
    public ResponseEntity<ApiResponse<Void>> handleConcurrentUpdate(Exception exception) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
            .body(ApiResponse.error(ApiError.of("CONCURRENT_UPDATE", "정보가 변경되었습니다. 다시 시도해주세요.")));
    }

    @ExceptionHandler(AuthRateLimitException.class)
    public ResponseEntity<ApiResponse<Void>> handleAuthRateLimit(AuthRateLimitException exception) {
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
            .header(HttpHeaders.RETRY_AFTER, Long.toString(exception.getRetryAfterSeconds()))
            .body(ApiResponse.error(ApiError.of("AUTH_RATE_LIMIT_EXCEEDED", exception.getMessage())));
    }

    @ExceptionHandler(AdminApiException.class)
    public ResponseEntity<ApiResponse<Void>> handleAdminApi(AdminApiException exception) {
        return ResponseEntity.status(exception.getStatus())
            .body(ApiResponse.error(ApiError.of(exception.getCode(), exception.getMessage())));
    }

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

    @ExceptionHandler(InactiveCategoryException.class)
    public ResponseEntity<ApiResponse<Void>> handleInactiveCategory(InactiveCategoryException exception) {
        return ResponseEntity.badRequest()
            .body(ApiResponse.error(ApiError.of("INACTIVE_CATEGORY", exception.getMessage())));
    }

    @ExceptionHandler(DuplicateEmailException.class)
    public ResponseEntity<ApiResponse<Void>> handleDuplicateEmail(DuplicateEmailException exception) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
            .body(ApiResponse.error(ApiError.of("DUPLICATE_EMAIL", exception.getMessage())));
    }

    @ExceptionHandler(DuplicateNicknameException.class)
    public ResponseEntity<ApiResponse<Void>> handleDuplicateNickname(DuplicateNicknameException exception) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
            .body(ApiResponse.error(ApiError.of("DUPLICATE_NICKNAME", exception.getMessage())));
    }

    @ExceptionHandler(SignupConflictException.class)
    public ResponseEntity<ApiResponse<Void>> handleSignupConflict(SignupConflictException exception) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
            .body(ApiResponse.error(ApiError.of("SIGNUP_CONFLICT", exception.getMessage())));
    }

    @ExceptionHandler(RejoinCooldownActiveException.class)
    public ResponseEntity<ApiResponse<RejoinCooldownResponse>> handleRejoinCooldown(RejoinCooldownActiveException exception) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(ApiResponse.error(
            new RejoinCooldownResponse(exception.getAvailableAt()),
            ApiError.of("REJOIN_COOLDOWN_ACTIVE", exception.getMessage())
        ));
    }

    @ExceptionHandler(WithdrawalConfirmationMismatchException.class)
    public ResponseEntity<ApiResponse<Void>> handleWithdrawalConfirmation(WithdrawalConfirmationMismatchException exception) {
        return ResponseEntity.badRequest().body(ApiResponse.error(ApiError.of("WITHDRAWAL_CONFIRMATION_MISMATCH", exception.getMessage())));
    }

    @ExceptionHandler(WithdrawalPasswordMismatchException.class)
    public ResponseEntity<ApiResponse<Void>> handleWithdrawalPassword(WithdrawalPasswordMismatchException exception) {
        return ResponseEntity.badRequest().body(ApiResponse.error(ApiError.of("PASSWORD_MISMATCH", exception.getMessage())));
    }

    @ExceptionHandler(AdminWithdrawalNotAllowedException.class)
    public ResponseEntity<ApiResponse<Void>> handleAdminWithdrawal(AdminWithdrawalNotAllowedException exception) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(ApiResponse.error(ApiError.of("ADMIN_WITHDRAWAL_NOT_ALLOWED", exception.getMessage())));
    }

    @ExceptionHandler(KakaoUnlinkException.class)
    public ResponseEntity<ApiResponse<Void>> handleKakaoUnlink(KakaoUnlinkException exception) {
        return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
            .body(ApiResponse.error(ApiError.of("KAKAO_UNLINK_FAILED", exception.getMessage())));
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

    @ExceptionHandler(AccountStatusException.class)
    public ResponseEntity<ApiResponse<Void>> handleAccountStatus(AccountStatusException exception) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
            .body(ApiResponse.error(ApiError.of(exception.getCode(), exception.getMessage())));
    }

    @ExceptionHandler(ProductImageUrlValidationException.class)
    public ResponseEntity<ApiResponse<Void>> handleProductImageUrlValidation(ProductImageUrlValidationException exception) {
        return ResponseEntity.badRequest()
            .body(ApiResponse.error(ApiError.of(exception.getCode(), exception.getMessage())));
    }
    @ExceptionHandler(ProductImageSearchException.class)
    public ResponseEntity<ApiResponse<Void>> handleProductImageSearch(ProductImageSearchException exception) {
        return ResponseEntity.status(exception.getStatus())
            .body(ApiResponse.error(ApiError.of(exception.getCode(), exception.getMessage())));
    }

    @ExceptionHandler(ProductOcrException.class)
    public ResponseEntity<ApiResponse<Void>> handleProductOcr(ProductOcrException exception) {
        return ResponseEntity.status(exception.getStatus())
            .body(ApiResponse.error(ApiError.of(exception.getCode(), exception.getMessage())));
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
