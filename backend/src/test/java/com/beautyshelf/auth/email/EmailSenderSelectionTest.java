package com.beautyshelf.auth.email;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

class EmailSenderSelectionTest {

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
        .withUserConfiguration(GmailApiEmailSender.class);

    @Test
    void gmailApiIsTheOnlyEmailSender() {
        contextRunner.withPropertyValues(
                "app.email-verification.gmail-api.client-id=test-client-id",
                "app.email-verification.gmail-api.client-secret=test-client-secret",
                "app.email-verification.gmail-api.refresh-token=test-refresh-token",
                "app.email-verification.gmail-api.from-email=sender@example.test"
            )
            .run(context -> {
                assertThat(context).hasSingleBean(EmailSender.class);
                assertThat(context).hasSingleBean(GmailApiEmailSender.class);
            });
    }

    @Test
    void missingGmailConfigurationFailsClosed() {
        contextRunner.run(context -> {
                assertThat(context).hasFailed();
                assertThat(context.getStartupFailure()).hasRootCauseMessage(
                    "GMAIL_CLIENT_ID is required for Gmail API email delivery");
            });
    }
}
