package com.beautyshelf.withdrawal;

import java.util.Map;
import java.nio.charset.StandardCharsets;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Component
public class KakaoWithdrawalClient {

    private final RestClient restClient;
    private final String adminKey;

    @Autowired
    public KakaoWithdrawalClient(
        RestClient.Builder restClientBuilder,
        @Value("${app.kakao.api-base-url}") String apiBaseUrl,
        @Value("${app.kakao.admin-key:}") String adminKey
    ) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(3000);
        requestFactory.setReadTimeout(5000);
        this.restClient = restClientBuilder.baseUrl(apiBaseUrl).requestFactory(requestFactory).build();
        this.adminKey = adminKey;
    }

    KakaoWithdrawalClient(RestClient restClient, String adminKey) {
        this.restClient = restClient;
        this.adminKey = adminKey;
    }

    public void unlink(String providerUserId) {
        if (!StringUtils.hasText(adminKey) || !StringUtils.hasText(providerUserId)
            || !providerUserId.matches("[0-9]+")) {
            throw new KakaoUnlinkException();
        }

        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("target_id_type", "user_id");
        form.add("target_id", providerUserId);

        try {
            @SuppressWarnings("unchecked")
            Map<String, Object> response = restClient.post()
                .uri("/v1/user/unlink")
                .header("Authorization", "KakaoAK " + adminKey)
                .contentType(new MediaType(MediaType.APPLICATION_FORM_URLENCODED, StandardCharsets.UTF_8))
                .body(form)
                .retrieve()
                .body(Map.class);

            if (response == null || !providerUserId.equals(String.valueOf(response.get("id")))) {
                throw new KakaoUnlinkException();
            }
        } catch (RestClientException exception) {
            throw new KakaoUnlinkException();
        }
    }
}
