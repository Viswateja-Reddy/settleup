package com.settleup.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

import com.settleup.entity.NotificationLog;
import com.settleup.repository.NotificationLogRepository;

@Service
public class NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);

    private final ObjectProvider<JavaMailSender> mailSenderProvider;
    private final NotificationLogRepository logRepository;
    private final boolean mailEnabled;
    private final String fromAddress;

    public NotificationService(
            ObjectProvider<JavaMailSender> mailSenderProvider,
            NotificationLogRepository logRepository,
            @Value("${app.mail.enabled:false}") boolean mailEnabled,
            @Value("${app.mail.from:noreply@settleup.local}") String fromAddress) {
        this.mailSenderProvider = mailSenderProvider;
        this.logRepository = logRepository;
        this.mailEnabled = mailEnabled;
        this.fromAddress = fromAddress;
    }

    /**
     * Sends an email notification safely. Failures are logged and recorded
     * without throwing so financial transactions are never rolled back.
     */
    public void sendNotificationSafely(
            String recipientEmail,
            String subject,
            String body,
            String eventType) {

        String status = "SKIPPED";
        String errorMessage = null;

        if (mailEnabled) {
            JavaMailSender sender = mailSenderProvider.getIfAvailable();
            if (sender != null) {
                try {
                    SimpleMailMessage message = new SimpleMailMessage();
                    message.setFrom(fromAddress);
                    message.setTo(recipientEmail);
                    message.setSubject(subject);
                    message.setText(body);
                    sender.send(message);
                    status = "SENT";
                } catch (Exception ex) {
                    status = "FAILED";
                    errorMessage = ex.getMessage();
                    log.warn("Email notification failed for event={} recipient={}: {}",
                            eventType, recipientEmail, ex.getMessage());
                }
            }
        }

        try {
            logRepository.save(new NotificationLog(
                    recipientEmail, subject, eventType, status, truncate(errorMessage, 500)
            ));
        } catch (Exception ex) {
            log.warn("Failed to persist notification log: {}", ex.getMessage());
        }
    }

    private String truncate(String val, int maxLen) {
        if (val == null || val.length() <= maxLen) {
            return val;
        }
        return val.substring(0, maxLen);
    }
}
