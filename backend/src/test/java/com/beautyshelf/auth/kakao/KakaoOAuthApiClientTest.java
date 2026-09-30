package com.beautyshelf.auth.kakao;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class KakaoOAuthApiClientTest {

    @Test
    void readsEmailValidityAndVerificationFlagsFromKakaoAccount() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        KakaoOAuthApiClient client = new KakaoOAuthApiClient(
            builder, "https://kauth.test.invalid", "https://kapi.test.invalid", "test-key", ""
        );
        server.expect(requestTo("https://kapi.test.invalid/v2/user/me"))
            .andRespond(withSuccess("""
                {"id":123,"kakao_account":{"email":"existing@example.com",
                "is_email_valid":true,"is_email_verified":true,
                "profile":{"nickname":"테스트"}}}
                """, MediaType.APPLICATION_JSON));

        KakaoUserInfo info = client.requestUserInfo("test-access-token");

        assertThat(info.providerUserId()).isEqualTo("123");
        assertThat(info.email()).isEqualTo("existing@example.com");
        assertThat(info.emailValid()).isTrue();
        assertThat(info.emailVerified()).isTrue();
        server.verify();
    }

    @Test
    void missingOrFalseFlagsAreNotTrusted() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        KakaoOAuthApiClient client = new KakaoOAuthApiClient(
            builder, "https://kauth.test.invalid", "https://kapi.test.invalid", "test-key", ""
        );
        server.expect(requestTo("https://kapi.test.invalid/v2/user/me"))
            .andRespond(withSuccess("""
                {"id":456,"kakao_account":{"email":"unverified@example.com",
                "is_email_valid":true,"is_email_verified":false}}
                """, MediaType.APPLICATION_JSON));

        KakaoUserInfo info = client.requestUserInfo("test-access-token");

        assertThat(info.emailValid()).isTrue();
        assertThat(info.emailVerified()).isFalse();
        server.verify();
    }
}
