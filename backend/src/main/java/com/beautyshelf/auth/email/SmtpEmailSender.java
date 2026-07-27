package com.beautyshelf.auth.email;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

@Component
@ConditionalOnProperty(
    name = "app.email-verification.provider",
    havingValue = "smtp",
    matchIfMissing = true
)
public class SmtpEmailSender implements EmailSender {

    private final JavaMailSender mailSender;
    private final String from;

    public SmtpEmailSender(
        JavaMailSender mailSender,
        @Value("${app.email-verification.from:no-reply@beautyshelf.local}") String mailFrom,
        @Value("${app.email-verification.from-name:BeautyShelf}") String mailFromName
    ) {
        this.mailSender = mailSender;
        this.from = formatFromAddress(mailFrom, mailFromName);
    }

    @Override
    public void send(EmailMessage message) {
        if (!StringUtils.hasText(from)) {
            throw new EmailDeliveryException("MAIL_FROM is required when EMAIL_PROVIDER=smtp");
        }

        try {
            SimpleMailMessage mail = new SimpleMailMessage();
            mail.setFrom(from);
            mail.setTo(message.recipient());
            mail.setSubject(message.subject());
            mail.setText(message.body());
            mailSender.send(mail);
        } catch (RuntimeException exception) {
            throw new EmailDeliveryException("SMTP email delivery failed", exception);
        }
    }

    private String formatFromAddress(String address, String displayName) {
        if (!StringUtils.hasText(displayName)) {
            return address;
        }
        return "\"" + displayName.replace("\"", "\\\"") + "\" <" + address + ">";
    }
}
