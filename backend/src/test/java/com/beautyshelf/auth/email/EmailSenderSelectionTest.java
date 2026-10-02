package com.beautyshelf.auth.email;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

class EmailSenderSelectionTest {

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
        .withUserConfiguration(ResendEmailSender.class, GmailApiEmailSender.class);

    @Test
    void resendProviderSelectsExistingSender() {
        contextRunner.withPropertyValues("app.email-verification.provider=resend")
            .run(context -> {
                assertThat(context).hasSingleBean(EmailSender.class);
                assertThat(context).hasSingleBean(ResendEmailSender.class);
                assertThat(context).doesNotHaveBean(GmailApiEmailSender.class);
            });
    }

    @Test
    void gmailApiProviderSelectsGmailSender() {
        contextRunner.withPropertyValues(
                "app.email-verification.provider=gmail-api",
                "app.email-verification.gmail-api.client-id=test-client-id",
                "app.email-verification.gmail-api.client-secret=test-client-secret",
                "app.email-verification.gmail-api.refresh-token=test-refresh-token",
                "app.email-verification.gmail-api.from-email=sender@example.test"
            )
            .run(context -> {
                assertThat(context).hasSingleBean(EmailSender.class);
                assertThat(context).hasSingleBean(GmailApiEmailSender.class);
                assertThat(context).doesNotHaveBean(ResendEmailSender.class);
            });
    }

    @Test
    void missingGmailConfigurationFailsClosedInsteadOfFallingBack() {
        contextRunner.withPropertyValues("app.email-verification.provider=gmail-api")
            .run(context -> {
                assertThat(context).hasFailed();
                assertThat(context.getStartupFailure()).hasRootCauseMessage(
                    "GMAIL_CLIENT_ID is required when EMAIL_PROVIDER=gmail-api");
            });
    }
}
