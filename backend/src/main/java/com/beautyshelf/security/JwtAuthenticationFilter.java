package com.beautyshelf.security;

import com.beautyshelf.common.api.ApiError;
import com.beautyshelf.common.api.ApiResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Set;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final Set<String> PUBLIC_PATHS = Set.of(
        "/api/health",
        "/api/categories",
        "/api/auth/signup",
        "/api/auth/check-nickname",
        "/api/auth/login",
        "/api/auth/email-verification/send",
        "/api/auth/email-verification/verify",
        "/api/auth/find-id",
        "/api/auth/find-id/code/send",
        "/api/auth/find-id/code/verify",
        "/api/auth/password-reset/request",
        "/api/auth/password-reset/code/send",
        "/api/auth/password-reset/code/verify",
        "/api/auth/password-reset/confirm",
        "/api/auth/kakao/login",
        "/api/auth/kakao/callback",
        "/api/auth/kakao/account-link/code/send",
        "/api/auth/kakao/account-link/code/verify",
        "/api/auth/kakao/account-link/complete",
        "/api/chatbot/kakao/skill",
        "/api/chatbot/kakao/channel-url"
    );

    private final JwtTokenProvider jwtTokenProvider;
    private final CustomUserDetailsService userDetailsService;
    private final ObjectMapper objectMapper;

    public JwtAuthenticationFilter(
        JwtTokenProvider jwtTokenProvider,
        CustomUserDetailsService userDetailsService,
        ObjectMapper objectMapper
    ) {
        this.jwtTokenProvider = jwtTokenProvider;
        this.userDetailsService = userDetailsService;
        this.objectMapper = objectMapper;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getServletPath();
        return PUBLIC_PATHS.contains(path)
            || path.equals("/swagger-ui.html")
            || path.startsWith("/swagger-ui/")
            || path.startsWith("/v3/api-docs/");
    }

    @Override
    protected void doFilterInternal(
        HttpServletRequest request,
        HttpServletResponse response,
        FilterChain filterChain
    ) throws ServletException, IOException {
        String token = resolveToken(request);

        if (token == null) {
            filterChain.doFilter(request, response);
            return;
        }

        try {
            JwtTokenProvider.TokenIdentity identity = jwtTokenProvider.getIdentity(token);
            UserDetails userDetails = userDetailsService.loadUserByUsername(identity.email());
            if (!(userDetails instanceof AuthenticatedUser user)
                || !user.userId().equals(identity.userId())
                || user.authVersion() != identity.authVersion()) {
                throw new IllegalArgumentException("JWT is no longer valid.");
            }
            UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(
                userDetails,
                null,
                userDetails.getAuthorities()
            );
            authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
            SecurityContextHolder.getContext().setAuthentication(authentication);
            filterChain.doFilter(request, response);
        } catch (AccountStatusException exception) {
            SecurityContextHolder.clearContext();
            writeError(response, HttpStatus.FORBIDDEN, exception.getCode(), exception.getMessage());
        } catch (JwtException | IllegalArgumentException | AuthenticationException exception) {
            SecurityContextHolder.clearContext();
            writeError(response, HttpStatus.UNAUTHORIZED, "INVALID_TOKEN", "Invalid or expired JWT.");
        }
    }

    private String resolveToken(HttpServletRequest request) {
        String authorization = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (authorization == null || !authorization.startsWith("Bearer ")) {
            return null;
        }

        return authorization.substring(7);
    }

    private void writeError(
        HttpServletResponse response,
        HttpStatus status,
        String code,
        String message
    ) throws IOException {
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        objectMapper.writeValue(response.getWriter(), ApiResponse.error(ApiError.of(code, message)));
    }
}
