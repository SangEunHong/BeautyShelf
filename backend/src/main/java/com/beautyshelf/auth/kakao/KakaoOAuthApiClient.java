package com.beautyshelf.auth.kakao;

import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;

@Component
public class KakaoOAuthApiClient implements KakaoOAuthClient {

    private final RestClient authRestClient;
    private final RestClient apiRestClient;
    private final String restApiKey;
    private final String clientSecret;

    public KakaoOAuthApiClient(
        RestClient.Builder restClientBuilder,
        @Value("${app.kakao.auth-base-url}") String authBaseUrl,
        @Value("${app.kakao.api-base-url}") String apiBaseUrl,
        @Value("${app.kakao.rest-api-key}") String restApiKey,
        @Value("${app.kakao.client-secret}") String clientSecret
    ) {
        this.authRestClient = restClientBuilder.baseUrl(authBaseUrl).build();
        this.apiRestClient = restClientBuilder.baseUrl(apiBaseUrl).build();
        this.restApiKey = restApiKey;
        this.clientSecret = clientSecret;
    }

    @Override
    public KakaoTokenResponse requestToken(String code, String redirectUri) {
        if (!StringUtils.hasText(restApiKey)) {
            throw new IllegalStateException("KAKAO_REST_API_KEY is required.");
        }

        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("grant_type", "authorization_code");
        form.add("client_id", restApiKey);
        form.add("redirect_uri", redirectUri);
        form.add("code", code);
        if (StringUtils.hasText(clientSecret)) {
            form.add("client_secret", clientSecret);
        }

        return authRestClient.post()
            .uri("/oauth/token")
            .contentType(MediaType.APPLICATION_FORM_URLENCODED)
            .body(form)
            .retrieve()
            .body(KakaoTokenResponse.class);
    }

    @Override
    @SuppressWarnings("unchecked")
    public KakaoUserInfo requestUserInfo(String accessToken) {
        Map<String, Object> response = apiRestClient.get()
            .uri("/v2/user/me")
            .headers(headers -> headers.setBearerAuth(accessToken))
            .retrieve()
            .body(Map.class);

        if (response == null || response.get("id") == null) {
            throw new IllegalArgumentException("Kakao user information is missing.");
        }

        Map<String, Object> kakaoAccount = (Map<String, Object>) response.getOrDefault("kakao_account", Map.of());
        Map<String, Object> profile = (Map<String, Object>) kakaoAccount.getOrDefault("profile", Map.of());

        String providerUserId = String.valueOf(response.get("id"));
        String email = kakaoAccount.get("email") == null ? null : String.valueOf(kakaoAccount.get("email"));
        String nickname = profile.get("nickname") == null ? "Kakao User" : String.valueOf(profile.get("nickname"));

        return new KakaoUserInfo(
            providerUserId, email, nickname,
            Boolean.TRUE.equals(kakaoAccount.get("is_email_valid")),
            Boolean.TRUE.equals(kakaoAccount.get("is_email_verified"))
        );
    }
}
