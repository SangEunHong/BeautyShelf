package com.beautyshelf.productimage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;

public class KakaoImageSearchApiClientTest {

    @Test
    public void sendsKakaoAuthorizationHeaderAndRequiredSearchParameters() {
        ClientFixture fixture = clientFixture("kakao-test-key");
        fixture.server.expect(request -> {
            assertThat(request.getHeaders().getFirst(HttpHeaders.AUTHORIZATION)).isEqualTo("KakaoAK kakao-test-key");
            assertThat(request.getURI().getPath()).isEqualTo("/v2/search/image");
            var parameters = UriComponentsBuilder.fromUri(request.getURI()).build().getQueryParams();
            assertThat(URLDecoder.decode(parameters.getFirst("query"), StandardCharsets.UTF_8)).isEqualTo("Rom&nd \uD654\uC7A5\uD488");
            assertThat(parameters.getFirst("sort")).isEqualTo("accuracy");
            assertThat(parameters.getFirst("page")).isEqualTo("1");
            assertThat(parameters.getFirst("size")).isEqualTo("10");
        }).andRespond(withSuccess(
            """
                {"meta": {}, "documents": [{
                  "collection": "news",
                  "thumbnail_url": "https://example.com/thumb.jpg",
                  "image_url": "https://example.com/image.jpg",
                  "width": 640,
                  "height": 480,
                  "display_sitename": "Example Store",
                  "doc_url": "https://example.com/doc",
                  "datetime": "2026-07-29T12:00:00.000+09:00"
                }]}
                """,
            MediaType.APPLICATION_JSON
        ));

        List<KakaoImageSearchDocument> documents = fixture.client.search("Rom&nd 화장품");

        assertThat(documents).singleElement().satisfies(document -> {
            assertThat(document.imageUrl()).isEqualTo("https://example.com/image.jpg");
            assertThat(document.thumbnailUrl()).isEqualTo("https://example.com/thumb.jpg");
            assertThat(document.displaySiteName()).isEqualTo("Example Store");
        });
        fixture.server.verify();
    }

    @Test
    public void failsClearlyWhenTheKakaoRestApiKeyIsMissing() {
        KakaoImageSearchApiClient client = new KakaoImageSearchApiClient(RestClient.builder().build(), "");

        assertThatThrownBy(() -> client.search("화장품"))
            .isInstanceOf(ProductImageSearchException.class)
            .satisfies(exception -> {
                ProductImageSearchException imageException = (ProductImageSearchException) exception;
                assertThat(imageException.getCode()).isEqualTo("IMAGE_SEARCH_CONFIGURATION_MISSING");
                assertThat(imageException.getStatus()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
            });
    }

    @Test
    public void mapsKakaoAuthenticationFailuresToAnExternalServiceError() {
        for (HttpStatus status : List.of(HttpStatus.UNAUTHORIZED, HttpStatus.FORBIDDEN)) {
            ClientFixture fixture = clientFixture("kakao-test-key");
            fixture.server.expect(request -> { }).andRespond(withStatus(status));

            assertThatThrownBy(() -> fixture.client.search("화장품"))
                .isInstanceOf(ProductImageSearchException.class)
                .satisfies(exception -> {
                    ProductImageSearchException imageException = (ProductImageSearchException) exception;
                    assertThat(imageException.getCode()).isEqualTo("IMAGE_SEARCH_FAILED");
                    assertThat(imageException.getStatus()).isEqualTo(HttpStatus.BAD_GATEWAY);
                });
        }
    }

    @Test
    public void mapsKakaoQuotaFailureToAServiceUnavailableError() {
        ClientFixture fixture = clientFixture("kakao-test-key");
        fixture.server.expect(request -> { }).andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS));

        assertThatThrownBy(() -> fixture.client.search("화장품"))
            .isInstanceOf(ProductImageSearchException.class)
            .satisfies(exception -> {
                ProductImageSearchException imageException = (ProductImageSearchException) exception;
                assertThat(imageException.getCode()).isEqualTo("IMAGE_SEARCH_UNAVAILABLE");
                assertThat(imageException.getStatus()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
            });
    }

    @Test
    public void mapsKakaoServerFailuresToAServiceUnavailableError() {
        ClientFixture fixture = clientFixture("kakao-test-key");
        fixture.server.expect(request -> { }).andRespond(withStatus(HttpStatus.INTERNAL_SERVER_ERROR));

        assertUnavailable(() -> fixture.client.search("화장품"));
    }

    @Test
    public void mapsNetworkTimeoutsToAServiceUnavailableError() {
        RestClient restClient = RestClient.builder()
            .requestFactory((uri, method) -> {
                throw new org.springframework.web.client.ResourceAccessException("timeout");
            })
            .build();
        KakaoImageSearchApiClient client = new KakaoImageSearchApiClient(restClient, "kakao-test-key");

        assertUnavailable(() -> client.search("화장품"));
    }

    @Test
    public void mapsMalformedKakaoJsonToAnExternalServiceError() {
        ClientFixture fixture = clientFixture("kakao-test-key");
        fixture.server.expect(request -> { }).andRespond(withSuccess("{not-json}", MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> fixture.client.search("화장품"))
            .isInstanceOf(ProductImageSearchException.class)
            .satisfies(exception -> {
                ProductImageSearchException imageException = (ProductImageSearchException) exception;
                assertThat(imageException.getCode()).isEqualTo("IMAGE_SEARCH_FAILED");
                assertThat(imageException.getStatus()).isEqualTo(HttpStatus.BAD_GATEWAY);
            });
    }

    private void assertUnavailable(org.assertj.core.api.ThrowableAssert.ThrowingCallable action) {
        assertThatThrownBy(action)
            .isInstanceOf(ProductImageSearchException.class)
            .satisfies(exception -> {
                ProductImageSearchException imageException = (ProductImageSearchException) exception;
                assertThat(imageException.getCode()).isEqualTo("IMAGE_SEARCH_UNAVAILABLE");
                assertThat(imageException.getStatus()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
            });
    }
    private ClientFixture clientFixture(String apiKey) {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        RestClient restClient = builder.baseUrl("https://dapi.kakao.test").build();
        return new ClientFixture(new KakaoImageSearchApiClient(restClient, apiKey), server);
    }

    private record ClientFixture(KakaoImageSearchApiClient client, MockRestServiceServer server) {
    }
}