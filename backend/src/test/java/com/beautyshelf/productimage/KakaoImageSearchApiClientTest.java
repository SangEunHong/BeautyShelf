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
    public void sendsRequestedPageAndFiftyResultSizeAndMapsMeta() {
        ClientFixture fixture = clientFixture("kakao-test-key");
        fixture.server.expect(request -> {
            assertThat(request.getHeaders().getFirst(HttpHeaders.AUTHORIZATION)).isEqualTo("KakaoAK kakao-test-key");
            assertThat(request.getURI().getPath()).isEqualTo("/v2/search/image");
            var parameters = UriComponentsBuilder.fromUri(request.getURI()).build().getQueryParams();
            assertThat(URLDecoder.decode(parameters.getFirst("query"), StandardCharsets.UTF_8)).isEqualTo("Rom&nd 화장품");
            assertThat(parameters.getFirst("sort")).isEqualTo("accuracy");
            assertThat(parameters.getFirst("page")).isEqualTo("2");
            assertThat(parameters.getFirst("size")).isEqualTo("50");
        }).andRespond(withSuccess(
            """
                {"meta": {"is_end": false}, "documents": [{
                  "collection": "etc",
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

        KakaoImageSearchPage page = fixture.client.search("Rom&nd 화장품", 2);

        assertThat(page.end()).isFalse();
        assertThat(page.documents()).singleElement().satisfies(document -> {
            assertThat(document.imageUrl()).isEqualTo("https://example.com/image.jpg");
            assertThat(document.thumbnailUrl()).isEqualTo("https://example.com/thumb.jpg");
        });
        fixture.server.verify();
    }

    @Test
    public void failsClearlyWhenTheKakaoRestApiKeyIsMissing() {
        KakaoImageSearchApiClient client = new KakaoImageSearchApiClient(RestClient.builder().build(), "");

        assertThatThrownBy(() -> client.search("화장품", 1))
            .isInstanceOf(ProductImageSearchException.class)
            .satisfies(exception -> assertThat(((ProductImageSearchException) exception).getCode())
                .isEqualTo("IMAGE_SEARCH_CONFIGURATION_MISSING"));
    }

    @Test
    public void mapsAuthenticationQuotaServerTimeoutAndMalformedResponses() {
        for (HttpStatus status : List.of(HttpStatus.UNAUTHORIZED, HttpStatus.FORBIDDEN)) {
            ClientFixture fixture = clientFixture("kakao-test-key");
            fixture.server.expect(request -> { }).andRespond(withStatus(status));
            assertErrorCode(() -> fixture.client.search("화장품", 1), "IMAGE_SEARCH_FAILED");
        }

        ClientFixture quota = clientFixture("kakao-test-key");
        quota.server.expect(request -> { }).andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS));
        assertErrorCode(() -> quota.client.search("화장품", 1), "IMAGE_SEARCH_UNAVAILABLE");

        ClientFixture server = clientFixture("kakao-test-key");
        server.server.expect(request -> { }).andRespond(withStatus(HttpStatus.INTERNAL_SERVER_ERROR));
        assertErrorCode(() -> server.client.search("화장품", 1), "IMAGE_SEARCH_UNAVAILABLE");

        RestClient timeoutClient = RestClient.builder()
            .requestFactory((uri, method) -> {
                throw new org.springframework.web.client.ResourceAccessException("timeout");
            })
            .build();
        assertErrorCode(
            () -> new KakaoImageSearchApiClient(timeoutClient, "key").search("화장품", 1),
            "IMAGE_SEARCH_UNAVAILABLE"
        );

        ClientFixture malformed = clientFixture("kakao-test-key");
        malformed.server.expect(request -> { }).andRespond(withSuccess("{not-json}", MediaType.APPLICATION_JSON));
        assertErrorCode(() -> malformed.client.search("화장품", 1), "IMAGE_SEARCH_FAILED");
    }

    private void assertErrorCode(org.assertj.core.api.ThrowableAssert.ThrowingCallable action, String code) {
        assertThatThrownBy(action)
            .isInstanceOf(ProductImageSearchException.class)
            .satisfies(exception -> assertThat(((ProductImageSearchException) exception).getCode()).isEqualTo(code));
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
