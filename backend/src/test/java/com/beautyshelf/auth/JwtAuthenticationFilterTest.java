package com.beautyshelf.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verifyNoInteractions;

import com.beautyshelf.security.AccountStatusException;
import com.beautyshelf.security.AuthenticatedUser;
import com.beautyshelf.security.CustomUserDetailsService;
import com.beautyshelf.security.JwtAuthenticationFilter;
import com.beautyshelf.security.JwtTokenProvider;
import com.beautyshelf.user.UserRole;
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
        when(jwtTokenProvider.getIdentity("token"))
            .thenReturn(new JwtTokenProvider.TokenIdentity(1L, "user@example.com", 0L));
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
        when(jwtTokenProvider.getIdentity("token"))
            .thenReturn(new JwtTokenProvider.TokenIdentity(1L, "user@example.com", 0L));
        when(userDetailsService.loadUserByUsername("user@example.com"))
            .thenThrow(AccountStatusException.withdrawn());

        filter.doFilter(request, response, new MockFilterChain());

        JsonNode body = objectMapper.readTree(response.getContentAsByteArray());
        assertThat(response.getStatus()).isEqualTo(403);
        assertThat(body.at("/error/code").asText()).isEqualTo("ACCOUNT_WITHDRAWN");
        assertThat(body.at("/error/message").asText()).isEqualTo("탈퇴한 계정입니다.");
    }

    @Test
    void currentVersionAllowsAuthenticatedRequest() throws Exception {
        when(jwtTokenProvider.getIdentity("token"))
            .thenReturn(new JwtTokenProvider.TokenIdentity(1L, "user@example.com", 2L));
        when(userDetailsService.loadUserByUsername("user@example.com"))
            .thenReturn(new AuthenticatedUser(1L, "user@example.com", "hash", UserRole.USER, 2L));
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(protectedRequest(), response, chain);

        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(chain.getRequest()).isNotNull();
        assertThat(SecurityContextHolder.getContext().getAuthentication().isAuthenticated()).isTrue();
    }

    @Test
    void oldVersionIsRejectedBeforeProtectedRequest() throws Exception {
        when(jwtTokenProvider.getIdentity("token"))
            .thenReturn(new JwtTokenProvider.TokenIdentity(1L, "user@example.com", 1L));
        when(userDetailsService.loadUserByUsername("user@example.com"))
            .thenReturn(new AuthenticatedUser(1L, "user@example.com", "hash", UserRole.USER, 2L));
        assertInvalidToken();
    }

    @Test
    void recreatedAccountWithSameEmailCannotUseOldUserId() throws Exception {
        when(jwtTokenProvider.getIdentity("token"))
            .thenReturn(new JwtTokenProvider.TokenIdentity(1L, "user@example.com", 0L));
        when(userDetailsService.loadUserByUsername("user@example.com"))
            .thenReturn(new AuthenticatedUser(2L, "user@example.com", "hash", UserRole.USER, 0L));
        assertInvalidToken();
    }

    @Test
    void invalidSignatureIsRejectedBeforeUserLookup() throws Exception {
        when(jwtTokenProvider.getIdentity("token"))
            .thenThrow(new IllegalArgumentException("invalid signature"));
        assertInvalidToken();
        verifyNoInteractions(userDetailsService);
    }

    private void assertInvalidToken() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();
        filter.doFilter(protectedRequest(), response, chain);

        assertThat(response.getStatus()).isEqualTo(401);
        assertThat(objectMapper.readTree(response.getContentAsByteArray()).at("/error/code").asText())
            .isEqualTo("INVALID_TOKEN");
        assertThat(chain.getRequest()).isNull();
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }

    private MockHttpServletRequest protectedRequest() {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/products");
        request.setServletPath("/api/products");
        request.addHeader(HttpHeaders.AUTHORIZATION, "Bearer token");
        return request;
    }
}
