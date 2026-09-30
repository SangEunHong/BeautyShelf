package com.beautyshelf.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.beautyshelf.category.InactiveCategoryException;
import com.beautyshelf.common.api.ApiResponse;
import com.beautyshelf.common.error.AdminApiException;
import com.beautyshelf.common.error.GlobalExceptionHandler;
import com.beautyshelf.security.AccountStatusException;
import com.beautyshelf.user.User;
import jakarta.persistence.OptimisticLockException;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    void optimisticLockFailuresReturnGenericConflictAtEndpoint() throws Exception {
        for (RuntimeException failure : List.of(
            new ObjectOptimisticLockingFailureException(User.class, 1L),
            new OptimisticLockException("internal optimistic lock details")
        )) {
            var mvc = MockMvcBuilders.standaloneSetup(new ConflictController(failure))
                .setControllerAdvice(handler).build();
            String response = mvc.perform(get("/test/concurrent-update"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("CONCURRENT_UPDATE"))
                .andExpect(jsonPath("$.error.message").value("정보가 변경되었습니다. 다시 시도해주세요."))
                .andReturn().getResponse().getContentAsString();
            assertThat(response).doesNotContain("internal optimistic lock details", "com.beautyshelf", "version");
        }
    }

    @RestController
    static class ConflictController {
        private final RuntimeException failure;

        ConflictController(RuntimeException failure) { this.failure = failure; }

        @GetMapping("/test/concurrent-update")
        public void update() { throw failure; }
    }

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
