package com.beautyshelf.productimage;

import java.util.List;
import java.nio.charset.StandardCharsets;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;

@Component
public class NaverShoppingApiClient implements NaverShoppingClient {

    private final RestClient restClient;
    private final String clientId;
    private final String clientSecret;

    public NaverShoppingApiClient(
        RestClient.Builder restClientBuilder,
        @Value("${app.naver.shopping.base-url}") String baseUrl,
        @Value("${app.naver.shopping.client-id}") String clientId,
        @Value("${app.naver.shopping.client-secret}") String clientSecret
    ) {
        this.restClient = restClientBuilder.baseUrl(baseUrl).build();
        this.clientId = clientId;
        this.clientSecret = clientSecret;
    }

    @Override
    public List<NaverShoppingItem> search(String query, int display) {
        if (!StringUtils.hasText(clientId) || !StringUtils.hasText(clientSecret) || !StringUtils.hasText(query)) {
            return List.of();
        }

        NaverShoppingSearchResponse response = restClient.get()
            .uri(uriBuilder -> uriBuilder
                .path("/v1/search/shop.json")
                .queryParam("query", query)
                .queryParam("display", display)
                .queryParam("sort", "sim")
                .build())
            .header("X-Naver-Client-Id", clientId)
            .header("X-Naver-Client-Secret", clientSecret)
            .header(HttpHeaders.ACCEPT, "application/json")
            .retrieve()
            .body(NaverShoppingSearchResponse.class);

        if (response == null || response.items() == null) {
            return List.of();
        }

        return response.items()
            .stream()
            .map(this::fixEncoding)
            .toList();
    }

    private record NaverShoppingSearchResponse(List<NaverShoppingItem> items) {
    }

    private NaverShoppingItem fixEncoding(NaverShoppingItem item) {
        return new NaverShoppingItem(
            fixMojibake(item.title()),
            item.link(),
            item.image(),
            item.productId(),
            fixMojibake(item.mallName())
        );
    }

    private String fixMojibake(String value) {
        if (value == null || value.chars().noneMatch(codePoint -> codePoint >= 0x80 && codePoint <= 0xFF)) {
            return value;
        }

        return new String(value.getBytes(StandardCharsets.ISO_8859_1), StandardCharsets.UTF_8);
    }
}
