package com.annguyentien.task_management.notification.delivery;

import com.annguyentien.task_management.notification.config.EmailDeliveryProperties;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.AddressException;
import jakarta.mail.internet.InternetAddress;
import java.nio.charset.StandardCharsets;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.mail.MailAuthenticationException;
import org.springframework.mail.MailParseException;
import org.springframework.mail.MailPreparationException;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@ConditionalOnProperty(
        prefix = "task-management.notification.email",
        name = "enabled",
        havingValue = "true"
)
public class SmtpEmailSender {

    private final JavaMailSender javaMailSender;
    private final EmailDeliveryProperties properties;

    public EmailDeliveryResult send(EmailDeliveryAttempt attempt) {
        if (!isValidAddress(attempt.recipientEmail())) {
            return EmailDeliveryResult.terminalFailure("Recipient email address is invalid.");
        }
        try {
            var message = javaMailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, false, StandardCharsets.UTF_8.name());
            helper.setFrom(properties.getFromAddress());
            helper.setTo(attempt.recipientEmail());
            helper.setSubject(attempt.subject());
            helper.setText(attempt.content(), false);
            javaMailSender.send(message);
            return EmailDeliveryResult.sent();
        }
        catch (MailAuthenticationException exception) {
            return EmailDeliveryResult.terminalFailure("Email provider authentication failed.");
        }
        catch (MailParseException | MailPreparationException | MessagingException exception) {
            return EmailDeliveryResult.terminalFailure("Email message could not be prepared.");
        }
        catch (MailException exception) {
            return EmailDeliveryResult.retryableFailure("Email provider is temporarily unavailable.");
        }
    }

    private boolean isValidAddress(String value) {
        if (value == null || value.isBlank()) {
            return false;
        }
        try {
            InternetAddress address = new InternetAddress(value, true);
            address.validate();
            return value.equalsIgnoreCase(address.getAddress());
        }
        catch (AddressException exception) {
            return false;
        }
    }
}
