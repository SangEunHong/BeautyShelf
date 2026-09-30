package com.beautyshelf.auth;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.beautyshelf.security.AuthenticatedUser;
import com.beautyshelf.security.CustomUserDetailsService;
import com.beautyshelf.security.JwtAccessDeniedHandler;
import com.beautyshelf.security.JwtAuthenticationEntryPoint;
import com.beautyshelf.security.JwtAuthenticationFilter;
import com.beautyshelf.security.JwtTokenProvider;
import com.beautyshelf.security.SecurityConfig;
import com.beautyshelf.user.UserRole;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@WebMvcTest(controllers = AdminSecurityTestController.class)
@Import({
    SecurityConfig.class,
    JwtAuthenticationFilter.class,
    JwtAuthenticationEntryPoint.class,
    JwtAccessDeniedHandler.class
})
class SecurityConfigTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private JwtTokenProvider jwtTokenProvider;

    @MockBean
    private CustomUserDetailsService customUserDetailsService;

    @Test
    void unauthenticatedAdminRequestReturnsUnauthorized() throws Exception {
        mockMvc.perform(get("/api/admin/test"))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
    }

    @Test
    void activeUserAdminRequestReturnsForbiddenJson() throws Exception {
        AuthenticatedUser principal = new AuthenticatedUser(
            1L,
            "user@example.com",
            "encoded",
            UserRole.USER
        );

        mockMvc.perform(get("/api/admin/test").with(user(principal)))
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.error.code").value("ACCESS_DENIED"))
            .andExpect(jsonPath("$.error.message").value("접근 권한이 없습니다."));
    }

    @Test
    void activeAdminCanAccessAdminRoute() throws Exception {
        AuthenticatedUser principal = new AuthenticatedUser(
            1L,
            "admin@example.com",
            "encoded",
            UserRole.ADMIN
        );

        mockMvc.perform(get("/api/admin/test").with(user(principal)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("ok"));
    }

    @Test
    void accountLinkTokenCannotAccessProductRoute() throws Exception {
        when(jwtTokenProvider.getIdentity("opaque-link-attempt-not-a-jwt"))
            .thenThrow(new IllegalArgumentException("not a JWT"));
        mockMvc.perform(get("/api/products/test").header(AUTHORIZATION, "Bearer opaque-link-attempt-not-a-jwt"))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.error.code").value("INVALID_TOKEN"));
    }

}

@RestController
class AdminSecurityTestController {

    @GetMapping("/api/admin/test")
    AdminSecurityTestResponse adminTest() {
        return new AdminSecurityTestResponse("ok");
    }

    @GetMapping("/api/products/test")
    AdminSecurityTestResponse productTest() {
        return new AdminSecurityTestResponse("ok");
    }
}

record AdminSecurityTestResponse(String status) {
}
