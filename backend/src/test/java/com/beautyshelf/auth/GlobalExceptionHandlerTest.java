package com.beautyshelf.auth;

import static org.assertj.core.api.Assertions.assertThat;

import com.beautyshelf.category.InactiveCategoryException;
import com.beautyshelf.common.api.ApiResponse;
import com.beautyshelf.common.error.AdminApiException;
import com.beautyshelf.common.error.GlobalExceptionHandler;
import com.beautyshelf.security.AccountStatusException;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    void accountStatusExceptionUsesForbiddenApiError() {
        ResponseEntity<ApiResponse<Void>> response = handler.handleAccountStatus(AccountStatusException.suspended());

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().error().code()).isEqualTo("ACCOUNT_SUSPENDED");
        assertThat(response.getBody().error().message()).isEqualTo("이용이 제한된 계정입니다.");
    }

    @Test
    void inactiveCategoryUsesDedicatedBadRequestCode() {
        ResponseEntity<ApiResponse<Void>> response = handler.handleInactiveCategory(new InactiveCategoryException());

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().error().code()).isEqualTo("INACTIVE_CATEGORY");
        assertThat(response.getBody().error().message()).isEqualTo("비활성화된 카테고리는 선택할 수 없습니다.");
    }

    @Test
    void adminBusinessExceptionUsesRequestedStatusAndJsonErrorCode() {
        ResponseEntity<ApiResponse<Void>> response = handler.handleAdminApi(new AdminApiException(
            HttpStatus.CONFLICT,
            "CATEGORY_IN_USE",
            "제품에서 사용 중인 카테고리입니다."
        ));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().error().code()).isEqualTo("CATEGORY_IN_USE");
        assertThat(response.getBody().error().message()).isEqualTo("제품에서 사용 중인 카테고리입니다.");
    }
}
