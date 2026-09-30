package com.beautyshelf.ocr;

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

@WebMvcTest(AdminOcrMonitoringController.class)
@Import({ SecurityConfig.class, JwtAuthenticationFilter.class, JwtAuthenticationEntryPoint.class, JwtAccessDeniedHandler.class })
class AdminOcrMonitoringControllerSecurityTest {
    @Autowired private MockMvc mockMvc;
    @MockBean private AdminOcrMonitoringService service;
    @MockBean private JwtTokenProvider jwtTokenProvider;
    @MockBean private CustomUserDetailsService customUserDetailsService;

    @Test
    void userRoleCannotAccessMonitoring() throws Exception {
        mockMvc.perform(get("/api/admin/ocr-monitoring/summary").with(user(principal(UserRole.USER))))
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.error.code").value("ACCESS_DENIED"));
    }

    @Test
    void adminRoleCanAccessMonitoring() throws Exception {
        mockMvc.perform(get("/api/admin/ocr-monitoring/summary").with(user(principal(UserRole.ADMIN))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.success").value(true));
    }

    private AuthenticatedUser principal(UserRole role) {
        return new AuthenticatedUser(1L, role.name().toLowerCase() + "@example.com", "encoded", role);
    }
}
