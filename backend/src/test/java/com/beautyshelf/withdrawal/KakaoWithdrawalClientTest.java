package com.beautyshelf.withdrawal;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withBadRequest;

import java.net.SocketTimeoutException;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.ResourceAccessException;

class KakaoWithdrawalClientTest {

    private static final String API_BASE = "https://kapi.test.invalid";
    private static final String TEST_KEY = "test-key-only";

    @Test
    void sendsKakaoProviderIdWithAdminKeyAndChecksResponseId() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        KakaoWithdrawalClient client = new KakaoWithdrawalClient(builder.baseUrl(API_BASE).build(), TEST_KEY);
        server.expect(requestTo(API_BASE + "/v1/user/unlink"))
            .andExpect(method(HttpMethod.POST))
            .andExpect(header("Authorization", "KakaoAK " + TEST_KEY))
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_FORM_URLENCODED))
            .andExpect(content().string(org.hamcrest.Matchers.allOf(
                org.hamcrest.Matchers.containsString("target_id_type=user_id"),
                org.hamcrest.Matchers.containsString("target_id=123456789")
            )))
            .andRespond(withSuccess("{\"id\":123456789}", MediaType.APPLICATION_JSON));

        client.unlink("123456789");
        server.verify();
    }

    @Test
    void rejectsMismatchedResponse() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        KakaoWithdrawalClient client = new KakaoWithdrawalClient(builder.baseUrl(API_BASE).build(), TEST_KEY);
        server.expect(requestTo(API_BASE + "/v1/user/unlink"))
            .andRespond(withSuccess("{\"id\":987654321}", MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> client.unlink("123456789")).isInstanceOf(KakaoUnlinkException.class);
        server.verify();
    }

    @Test
    void serverFailureIsNotTreatedAsUnlinked() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        KakaoWithdrawalClient client = new KakaoWithdrawalClient(builder.baseUrl(API_BASE).build(), TEST_KEY);
        server.expect(requestTo(API_BASE + "/v1/user/unlink")).andRespond(withServerError());

        assertThatThrownBy(() -> client.unlink("123456789")).isInstanceOf(KakaoUnlinkException.class);
        server.verify();
    }

    @Test
    void clientFailureIsNotAssumedToMeanAlreadyUnlinked() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        KakaoWithdrawalClient client = new KakaoWithdrawalClient(builder.baseUrl(API_BASE).build(), TEST_KEY);
        server.expect(requestTo(API_BASE + "/v1/user/unlink"))
            .andRespond(withBadRequest().body("{\"code\":-101}").contentType(MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> client.unlink("123456789")).isInstanceOf(KakaoUnlinkException.class);
        server.verify();
    }

    @Test
    void timeoutIsNotTreatedAsUnlinked() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        KakaoWithdrawalClient client = new KakaoWithdrawalClient(builder.baseUrl(API_BASE).build(), TEST_KEY);
        server.expect(requestTo(API_BASE + "/v1/user/unlink"))
            .andRespond(request -> { throw new ResourceAccessException("timeout", new SocketTimeoutException()); });

        assertThatThrownBy(() -> client.unlink("123456789")).isInstanceOf(KakaoUnlinkException.class);
        server.verify();
    }
}
