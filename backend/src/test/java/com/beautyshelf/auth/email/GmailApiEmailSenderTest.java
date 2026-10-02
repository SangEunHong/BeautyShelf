package com.beautyshelf.auth.email;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import java.io.ByteArrayInputStream;
import java.util.Base64;
import java.util.Properties;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.http.client.MockClientHttpRequest;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

@ExtendWith(OutputCaptureExtension.class)
class GmailApiEmailSenderTest {

    private static final String TOKEN_URL = "https://oauth2.googleapis.com/token";
    private static final String SEND_URL = "https://gmail.googleapis.com/gmail/v1/users/me/messages/send";
    private static final String CLIENT_ID = "test-client-id";
    private static final String CLIENT_SECRET = "test-client-secret";
    private static final String REFRESH_TOKEN = "test-refresh-token";
    private static final String ACCESS_TOKEN = "test-access-token";
    private static final String FROM_EMAIL = "sender@example.test";
    private static final String TO_EMAIL = "recipient@example.test";

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void refreshesAccessTokenAndSendsUtf8PlainTextMime(CapturedOutput output) throws Exception {
        Fixture fixture = fixture();
        fixture.tokenServer.expect(requestTo(TOKEN_URL))
            .andExpect(method(HttpMethod.POST))
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_FORM_URLENCODED))
            .andExpect(request -> {
                String body = ((MockClientHttpRequest) request).getBodyAsString();
                assertThat(body).contains("grant_type=refresh_token", "client_id=" + CLIENT_ID,
                    "client_secret=" + CLIENT_SECRET, "refresh_token=" + REFRESH_TOKEN);
            })
            .andRespond(withSuccess("{\"access_token\":\"" + ACCESS_TOKEN + "\",\"expires_in\":3599}",
                MediaType.APPLICATION_JSON));
        fixture.gmailServer.expect(requestTo(SEND_URL))
            .andExpect(method(HttpMethod.POST))
            .andExpect(header("Authorization", "Bearer " + ACCESS_TOKEN))
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
            .andExpect(request -> {
                try {
                    JsonNode body = objectMapper.readTree(((MockClientHttpRequest) request).getBodyAsString());
                    assertThat(body.size()).isEqualTo(1);
                    String raw = body.get("raw").asText();
                    assertThat(raw).matches("[A-Za-z0-9_-]+");
                    MimeMessage mime = new MimeMessage(Session.getInstance(new Properties()),
                        new ByteArrayInputStream(Base64.getUrlDecoder().decode(raw)));
                    assertThat(mime.getFrom()[0].toString()).contains(FROM_EMAIL, "BeautyShelf");
                    assertThat(mime.getRecipients(jakarta.mail.Message.RecipientType.TO)[0].toString())
                        .isEqualTo(TO_EMAIL);
                    assertThat(mime.getSubject()).isEqualTo("[BeautyShelf] 인증번호 안내");
                    assertThat(mime.getContentType()).contains("text/plain", "UTF-8");
                    assertThat(mime.getContent()).isEqualTo("인증번호는 123456입니다. 5분 안에 입력해주세요.");
                } catch (Exception exception) {
                    throw new AssertionError("MIME verification failed", exception);
                }
            })
            .andRespond(withSuccess("{\"id\":\"message-id\"}", MediaType.APPLICATION_JSON));

        fixture.sender.send(new EmailMessage(TO_EMAIL, "[BeautyShelf] 인증번호 안내",
            "인증번호는 123456입니다. 5분 안에 입력해주세요."));

        fixture.tokenServer.verify();
        fixture.gmailServer.verify();
        assertThat(output).doesNotContain(CLIENT_SECRET, REFRESH_TOKEN, ACCESS_TOKEN);
    }

    @Test
    void oauthFailureDoesNotCallGmailOrExposeCredentials(CapturedOutput output) {
        Fixture fixture = fixture();
        fixture.tokenServer.expect(requestTo(TOKEN_URL))
            .andRespond(withStatus(HttpStatus.BAD_REQUEST)
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"error\":\"invalid_grant\",\"debug\":\"" + REFRESH_TOKEN + "\"}"));

        assertThatThrownBy(() -> fixture.sender.send(message()))
            .isInstanceOf(EmailDeliveryException.class)
            .hasMessageContaining("Gmail OAuth credentials rejected with HTTP 400")
            .hasMessageNotContaining(REFRESH_TOKEN);
        fixture.tokenServer.verify();
        fixture.gmailServer.verify();
        assertThat(output).doesNotContain(CLIENT_SECRET, REFRESH_TOKEN, ACCESS_TOKEN);
    }

    @Test
    void gmailQuotaFailureDoesNotExposeResponseOrCredentials(CapturedOutput output) {
        Fixture fixture = fixture();
        fixture.tokenServer.expect(requestTo(TOKEN_URL))
            .andRespond(withSuccess("{\"access_token\":\"" + ACCESS_TOKEN + "\"}",
                MediaType.APPLICATION_JSON));
        fixture.gmailServer.expect(requestTo(SEND_URL))
            .andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS)
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"debug\":\"" + ACCESS_TOKEN + "\"}"));

        assertThatThrownBy(() -> fixture.sender.send(message()))
            .isInstanceOf(EmailDeliveryException.class)
            .hasMessageContaining("Gmail API rate or quota limit reached with HTTP 429")
            .hasMessageNotContaining(ACCESS_TOKEN);
        fixture.tokenServer.verify();
        fixture.gmailServer.verify();
        assertThat(output).doesNotContain(CLIENT_SECRET, REFRESH_TOKEN, ACCESS_TOKEN);
    }

    @Test
    void invalidMimeRecipientFailsBeforeAnyExternalRequest() {
        Fixture fixture = fixture();

        assertThatThrownBy(() -> fixture.sender.send(new EmailMessage("bad\r\nBcc: injected@example.test",
            "subject", "body")))
            .isInstanceOf(EmailDeliveryException.class)
            .hasMessage("Gmail API MIME message creation failed");
        fixture.tokenServer.verify();
        fixture.gmailServer.verify();
    }

    private Fixture fixture() {
        RestClient.Builder tokenBuilder = RestClient.builder();
        RestClient.Builder gmailBuilder = RestClient.builder();
        MockRestServiceServer tokenServer = MockRestServiceServer.bindTo(tokenBuilder).build();
        MockRestServiceServer gmailServer = MockRestServiceServer.bindTo(gmailBuilder).build();
        GmailApiEmailSender sender = new GmailApiEmailSender(tokenBuilder.build(), gmailBuilder.build(),
            CLIENT_ID, CLIENT_SECRET, REFRESH_TOKEN, FROM_EMAIL, "BeautyShelf");
        return new Fixture(sender, tokenServer, gmailServer);
    }

    private EmailMessage message() {
        return new EmailMessage(TO_EMAIL, "Subject", "Body");
    }

    private record Fixture(
        GmailApiEmailSender sender,
        MockRestServiceServer tokenServer,
        MockRestServiceServer gmailServer
    ) {
    }
}
