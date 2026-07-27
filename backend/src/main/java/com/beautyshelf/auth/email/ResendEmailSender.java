package com.beautyshelf.auth.email;

import java.time.Duration;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.client.ResourceAccessException;

@Component
@ConditionalOnProperty(name = "app.email-verification.provider", havingValue = "resend")
public class ResendEmailSender implements EmailSender {

    private static final Logger log = LoggerFactory.getLogger(ResendEmailSender.class);
    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(5);
    private static final Duration READ_TIMEOUT = Duration.ofSeconds(10);

    private final RestClient restClient;
    private final String apiKey;
    private final String from;

    public ResendEmailSender(
        @Value("${app.email-verification.resend.api-key:}") String apiKey,
        @Value("${app.email-verification.resend.from-email:}") String fromEmail,
        @Value("${app.email-verification.resend.from-name:BeautyShelf}") String fromName
    ) {
        this.apiKey = apiKey;
        this.from = formatFromAddress(fromEmail, fromName);

        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(CONNECT_TIMEOUT);
        requestFactory.setReadTimeout(READ_TIMEOUT);
        this.restClient = RestClient.builder()
            .baseUrl("https://api.resend.com")
            .requestFactory(requestFactory)
            .build();
    }

    @Override
    public void send(EmailMessage message) {
        requireConfiguration();

        try {
            restClient.post()
                .uri("/emails")
                .headers(headers -> headers.setBearerAuth(apiKey))
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of(
                    "from", from,
                    "to", new String[]{message.recipient()},
                    "subject", message.subject(),
                    "text", message.body()
                ))
                .retrieve()
                .onStatus(HttpStatusCode::isError, (request, response) -> {
                    throw new EmailDeliveryException("Resend email delivery failed with HTTP " + response.getStatusCode().value());
                })
                .toBodilessEntity();
        } catch (EmailDeliveryException exception) {
            log.warn("Resend email delivery failed with a non-success response");
            throw exception;
        } catch (RestClientResponseException exception) {
            log.warn("Resend email delivery failed with HTTP {}", exception.getStatusCode().value());
            throw new EmailDeliveryException("Resend email delivery failed", exception);
        } catch (ResourceAccessException exception) {
            log.warn("Resend email delivery timed out or could not connect");
            throw new EmailDeliveryException("Resend email delivery failed", exception);
        } catch (RuntimeException exception) {
            log.warn("Resend email delivery failed");
            throw new EmailDeliveryException("Resend email delivery failed", exception);
        }
    }

    private void requireConfiguration() {
        if (!StringUtils.hasText(apiKey)) {
            throw new IllegalStateException("RESEND_API_KEY is required when EMAIL_PROVIDER=resend");
        }
        if (!StringUtils.hasText(from)) {
            throw new IllegalStateException("RESEND_FROM_EMAIL is required when EMAIL_PROVIDER=resend");
        }
    }

    private String formatFromAddress(String address, String displayName) {
        if (!StringUtils.hasText(address)) {
            return "";
        }
        if (!StringUtils.hasText(displayName)) {
            return address;
        }
        return "\"" + displayName.replace("\"", "\\\"") + "\" <" + address + ">";
    }
}
