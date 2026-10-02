package com.beautyshelf.auth.email;

import jakarta.mail.Message;
import jakarta.mail.MessagingException;
import jakarta.mail.Session;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.Map;
import java.util.Properties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Component
@ConditionalOnProperty(name = "app.email-verification.provider", havingValue = "gmail-api")
public class GmailApiEmailSender implements EmailSender {

    private static final Logger log = LoggerFactory.getLogger(GmailApiEmailSender.class);
    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(5);
    private static final Duration READ_TIMEOUT = Duration.ofSeconds(10);
    private static final String TOKEN_URL = "https://oauth2.googleapis.com/token";
    private static final String SEND_URL = "https://gmail.googleapis.com/gmail/v1/users/me/messages/send";

    private final RestClient tokenClient;
    private final RestClient gmailClient;
    private final String clientId;
    private final String clientSecret;
    private final String refreshToken;
    private final String fromEmail;
    private final String fromName;

    @Autowired
    public GmailApiEmailSender(
        @Value("${app.email-verification.gmail-api.client-id:}") String clientId,
        @Value("${app.email-verification.gmail-api.client-secret:}") String clientSecret,
        @Value("${app.email-verification.gmail-api.refresh-token:}") String refreshToken,
        @Value("${app.email-verification.gmail-api.from-email:}") String fromEmail,
        @Value("${app.email-verification.gmail-api.from-name:BeautyShelf}") String fromName
    ) {
        this(createClient(), createClient(), clientId, clientSecret, refreshToken, fromEmail, fromName);
    }

    GmailApiEmailSender(
        RestClient tokenClient,
        RestClient gmailClient,
        String clientId,
        String clientSecret,
        String refreshToken,
        String fromEmail,
        String fromName
    ) {
        requireConfiguration(clientId, clientSecret, refreshToken, fromEmail);
        this.tokenClient = tokenClient;
        this.gmailClient = gmailClient;
        this.clientId = clientId;
        this.clientSecret = clientSecret;
        this.refreshToken = refreshToken;
        this.fromEmail = fromEmail;
        this.fromName = fromName;
    }

    @Override
    public void send(EmailMessage message) {
        try {
            String raw = encodeMimeMessage(message);
            String accessToken = refreshAccessToken();
            gmailClient.post()
                .uri(SEND_URL)
                .headers(headers -> headers.setBearerAuth(accessToken))
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("raw", raw))
                .retrieve()
                .onStatus(HttpStatusCode::isError, (request, response) -> {
                    if (response.getStatusCode().value() == 429) {
                        throw new EmailDeliveryException("Gmail API rate or quota limit reached with HTTP 429");
                    }
                    throw new EmailDeliveryException("Gmail API email delivery failed with HTTP "
                        + response.getStatusCode().value());
                })
                .toBodilessEntity();
        } catch (EmailDeliveryException exception) {
            log.warn("Gmail API email delivery failed: {}", exception.getMessage());
            throw exception;
        } catch (RestClientException exception) {
            log.warn("Gmail API email delivery could not connect or complete");
            throw new EmailDeliveryException("Gmail API email delivery failed");
        }
    }

    private String refreshAccessToken() {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("client_id", clientId);
        form.add("client_secret", clientSecret);
        form.add("refresh_token", refreshToken);
        form.add("grant_type", "refresh_token");

        Map<?, ?> response;
        try {
            response = tokenClient.post()
                .uri(TOKEN_URL)
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(form)
                .retrieve()
                .onStatus(HttpStatusCode::isError, (request, errorResponse) -> {
                    if (errorResponse.getStatusCode().value() == 400
                        || errorResponse.getStatusCode().value() == 401) {
                        throw new EmailDeliveryException("Gmail OAuth credentials rejected with HTTP "
                            + errorResponse.getStatusCode().value());
                    }
                    throw new EmailDeliveryException("Gmail OAuth token request failed with HTTP "
                        + errorResponse.getStatusCode().value());
                })
                .body(Map.class);
        } catch (EmailDeliveryException exception) {
            throw exception;
        } catch (RestClientException exception) {
            throw new EmailDeliveryException("Gmail OAuth token request could not connect or complete");
        }
        if (response == null || !(response.get("access_token") instanceof String accessToken)
            || !StringUtils.hasText(accessToken)) {
            throw new EmailDeliveryException("Gmail OAuth token response was invalid");
        }
        return accessToken;
    }

    private String encodeMimeMessage(EmailMessage message) {
        try {
            MimeMessage mime = new MimeMessage(Session.getInstance(new Properties()));
            InternetAddress from = new InternetAddress(fromEmail, fromName, StandardCharsets.UTF_8.name());
            from.validate();
            InternetAddress recipient = new InternetAddress(message.recipient(), true);
            recipient.validate();
            mime.setFrom(from);
            mime.setRecipient(Message.RecipientType.TO, recipient);
            mime.setSubject(message.subject(), StandardCharsets.UTF_8.name());
            mime.setText(message.body(), StandardCharsets.UTF_8.name());
            mime.saveChanges();
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            mime.writeTo(output);
            return Base64.getUrlEncoder().withoutPadding().encodeToString(output.toByteArray());
        } catch (MessagingException | IOException | IllegalArgumentException exception) {
            throw new EmailDeliveryException("Gmail API MIME message creation failed");
        }
    }

    private static RestClient createClient() {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(CONNECT_TIMEOUT);
        requestFactory.setReadTimeout(READ_TIMEOUT);
        return RestClient.builder().requestFactory(requestFactory).build();
    }

    private static void requireConfiguration(
        String clientId,
        String clientSecret,
        String refreshToken,
        String fromEmail
    ) {
        if (!StringUtils.hasText(clientId)) {
            throw new IllegalStateException("GMAIL_CLIENT_ID is required when EMAIL_PROVIDER=gmail-api");
        }
        if (!StringUtils.hasText(clientSecret)) {
            throw new IllegalStateException("GMAIL_CLIENT_SECRET is required when EMAIL_PROVIDER=gmail-api");
        }
        if (!StringUtils.hasText(refreshToken)) {
            throw new IllegalStateException("GMAIL_REFRESH_TOKEN is required when EMAIL_PROVIDER=gmail-api");
        }
        if (!StringUtils.hasText(fromEmail)) {
            throw new IllegalStateException("GMAIL_FROM_EMAIL is required when EMAIL_PROVIDER=gmail-api");
        }
        try {
            new InternetAddress(fromEmail, true).validate();
        } catch (MessagingException exception) {
            throw new IllegalStateException("GMAIL_FROM_EMAIL must be a valid email address");
        }
    }
}
