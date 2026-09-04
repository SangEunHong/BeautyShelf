package com.beautyshelf.productimage;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.Duration;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

@Component
public class KakaoImageSearchApiClient implements KakaoImageSearchClient {

    private static final Logger log = LoggerFactory.getLogger(KakaoImageSearchApiClient.class);
    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(5);
    private static final Duration READ_TIMEOUT = Duration.ofSeconds(8);
    private static final int SIZE = 50;

    private final RestClient restClient;
    private final String restApiKey;

    @Autowired
    public KakaoImageSearchApiClient(
        @Value("${app.kakao.image-search-base-url:https://dapi.kakao.com}") String baseUrl,
        @Value("${app.kakao.rest-api-key:}") String restApiKey
    ) {
        this(createRestClient(baseUrl), restApiKey);
    }

    KakaoImageSearchApiClient(RestClient restClient, String restApiKey) {
        this.restClient = restClient;
        this.restApiKey = restApiKey;
    }

    private static RestClient createRestClient(String baseUrl) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(CONNECT_TIMEOUT);
        requestFactory.setReadTimeout(READ_TIMEOUT);
        return RestClient.builder()
            .baseUrl(baseUrl)
            .requestFactory(requestFactory)
            .build();
    }

    @Override
    public KakaoImageSearchPage search(String query, int page) {
        if (!StringUtils.hasText(query)) {
            return new KakaoImageSearchPage(List.of(), true);
        }
        if (page < 1 || page > 2) {
            throw new IllegalArgumentException("Kakao image search page must be 1 or 2.");
        }
        if (!StringUtils.hasText(restApiKey)) {
            throw ProductImageSearchException.configurationMissing();
        }

        try {
            KakaoImageSearchResponse searchResponse = restClient.get()
                .uri(uriBuilder -> uriBuilder
                    .path("/v2/search/image")
                    .queryParam("query", query)
                    .queryParam("sort", "accuracy")
                    .queryParam("page", page)
                    .queryParam("size", SIZE)
                    .build())
                .header("Authorization", "KakaoAK " + restApiKey)
                .retrieve()
                .onStatus(HttpStatusCode::isError, (request, response) -> {
                    int status = response.getStatusCode().value();
                    if (status == 429 || response.getStatusCode().is5xxServerError()) {
                        throw ProductImageSearchException.unavailable(null);
                    }
                    throw ProductImageSearchException.failed(null);
                })
                .body(KakaoImageSearchResponse.class);

            if (searchResponse == null) {
                return new KakaoImageSearchPage(List.of(), true);
            }
            boolean end = searchResponse.meta() == null || Boolean.TRUE.equals(searchResponse.meta().isEnd());
            return new KakaoImageSearchPage(searchResponse.documents(), end);
        } catch (ProductImageSearchException exception) {
            log.warn("Kakao image search returned an unavailable or error response");
            throw exception;
        } catch (ResourceAccessException exception) {
            log.warn("Kakao image search timed out or could not connect");
            throw ProductImageSearchException.unavailable(exception);
        } catch (RestClientResponseException exception) {
            log.warn("Kakao image search returned HTTP {}", exception.getStatusCode().value());
            throw ProductImageSearchException.failed(exception);
        } catch (RuntimeException exception) {
            log.warn("Kakao image search response could not be processed");
            throw ProductImageSearchException.failed(exception);
        }
    }

    private record KakaoImageSearchResponse(
        KakaoImageSearchMeta meta,
        List<KakaoImageSearchDocument> documents
    ) {
    }

    private record KakaoImageSearchMeta(@JsonProperty("is_end") Boolean isEnd) {
    }
}
