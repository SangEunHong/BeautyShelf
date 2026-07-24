package com.beautyshelf.dashboard;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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

@WebMvcTest(AdminDashboardController.class)
@Import({
    SecurityConfig.class,
    JwtAuthenticationFilter.class,
    JwtAuthenticationEntryPoint.class,
    JwtAccessDeniedHandler.class
})
class AdminDashboardControllerSecurityTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private AdminDashboardService adminDashboardService;

    @MockBean
    private JwtTokenProvider jwtTokenProvider;

    @MockBean
    private CustomUserDetailsService customUserDetailsService;

    @Test
    void unauthenticatedRequestReturnsUnauthorizedJson() throws Exception {
        mockMvc.perform(get("/api/admin/dashboard"))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
    }

    @Test
    void userRoleReturnsAccessDeniedJson() throws Exception {
        mockMvc.perform(get("/api/admin/dashboard").with(user(principal(UserRole.USER))))
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.error.code").value("ACCESS_DENIED"));
    }

    @Test
    void adminRoleCanAccessDashboard() throws Exception {
        mockMvc.perform(get("/api/admin/dashboard").with(user(principal(UserRole.ADMIN))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.success").value(true));
    }

    private AuthenticatedUser principal(UserRole role) {
        return new AuthenticatedUser(1L, role.name().toLowerCase() + "@example.com", "encoded", role);
    }
}
