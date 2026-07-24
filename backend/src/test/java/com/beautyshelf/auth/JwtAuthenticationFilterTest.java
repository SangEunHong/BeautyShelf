package com.beautyshelf.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.beautyshelf.security.AccountStatusException;
import com.beautyshelf.security.CustomUserDetailsService;
import com.beautyshelf.security.JwtAuthenticationFilter;
import com.beautyshelf.security.JwtTokenProvider;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;

class JwtAuthenticationFilterTest {

    private final JwtTokenProvider jwtTokenProvider = mock(JwtTokenProvider.class);
    private final CustomUserDetailsService userDetailsService = mock(CustomUserDetailsService.class);
    private final ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();
    private final JwtAuthenticationFilter filter = new JwtAuthenticationFilter(
        jwtTokenProvider,
        userDetailsService,
        objectMapper
    );

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void suspendedAccountWithExistingJwtReturnsForbiddenJson() throws Exception {
        MockHttpServletRequest request = protectedRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();
        when(jwtTokenProvider.getSubject("token")).thenReturn("user@example.com");
        when(userDetailsService.loadUserByUsername("user@example.com"))
            .thenThrow(AccountStatusException.suspended());

        filter.doFilter(request, response, new MockFilterChain());

        JsonNode body = objectMapper.readTree(response.getContentAsByteArray());
        assertThat(response.getStatus()).isEqualTo(403);
        assertThat(body.at("/error/code").asText()).isEqualTo("ACCOUNT_SUSPENDED");
        assertThat(body.at("/error/message").asText()).isEqualTo("이용이 제한된 계정입니다.");
    }

    @Test
    void withdrawnAccountWithExistingJwtReturnsForbiddenJson() throws Exception {
        MockHttpServletRequest request = protectedRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();
        when(jwtTokenProvider.getSubject("token")).thenReturn("user@example.com");
        when(userDetailsService.loadUserByUsername("user@example.com"))
            .thenThrow(AccountStatusException.withdrawn());

        filter.doFilter(request, response, new MockFilterChain());

        JsonNode body = objectMapper.readTree(response.getContentAsByteArray());
        assertThat(response.getStatus()).isEqualTo(403);
        assertThat(body.at("/error/code").asText()).isEqualTo("ACCOUNT_WITHDRAWN");
        assertThat(body.at("/error/message").asText()).isEqualTo("탈퇴한 계정입니다.");
    }

    private MockHttpServletRequest protectedRequest() {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/products");
        request.setServletPath("/api/products");
        request.addHeader(HttpHeaders.AUTHORIZATION, "Bearer token");
        return request;
    }
}
