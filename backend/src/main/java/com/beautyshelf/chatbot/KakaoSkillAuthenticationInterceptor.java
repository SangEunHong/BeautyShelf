package com.beautyshelf.chatbot;

import com.beautyshelf.common.api.ApiError;
import com.beautyshelf.common.api.ApiResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Collections;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.servlet.HandlerInterceptor;

@Component
public class KakaoSkillAuthenticationInterceptor implements HandlerInterceptor {

    public static final String HEADER_NAME = "X-BeautyShelf-Skill-Key";
    private static final int MIN_SECRET_BYTES = 32;

    private final String configuredSecret;
    private final ObjectMapper objectMapper;

    public KakaoSkillAuthenticationInterceptor(
        @Value("${app.kakao.chatbot.skill-secret:}") String configuredSecret,
        ObjectMapper objectMapper
    ) {
        this.configuredSecret = configuredSecret;
        this.objectMapper = objectMapper;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws IOException {
        if (!HttpMethod.POST.matches(request.getMethod())) {
            return true;
        }

        List<String> suppliedValues = Collections.list(request.getHeaders(HEADER_NAME));
        if (suppliedValues.size() == 1 && matches(suppliedValues.get(0))) {
            return true;
        }

        response.setStatus(HttpServletResponse.SC_FORBIDDEN);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        objectMapper.writeValue(response.getOutputStream(),
            ApiResponse.error(ApiError.of("INVALID_CHATBOT_REQUEST", "Invalid chatbot request.")));
        return false;
    }

    private boolean matches(String suppliedSecret) {
        if (!StringUtils.hasText(configuredSecret) || !StringUtils.hasText(suppliedSecret)) {
            return false;
        }
        byte[] expected = configuredSecret.getBytes(StandardCharsets.UTF_8);
        if (expected.length < MIN_SECRET_BYTES) {
            return false;
        }
        return MessageDigest.isEqual(expected, suppliedSecret.getBytes(StandardCharsets.UTF_8));
    }
}
