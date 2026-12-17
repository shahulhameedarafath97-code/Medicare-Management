package com.mednexus.healthcare.notification;

import com.mednexus.healthcare.auth.User;
import com.mednexus.healthcare.auth.UserRepository;
import com.mednexus.healthcare.common.ResourceNotFoundException;
import com.mednexus.healthcare.config.AppProperties;
import com.mednexus.healthcare.security.UserPrincipal;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);

    private final NotificationRepository notificationRepository;
    private final UserRepository userRepository;
    private final AppProperties appProperties;
    private final Optional<JavaMailSender> mailSender;
    private final HttpClient httpClient = HttpClient.newHttpClient();

    public NotificationService(
            NotificationRepository notificationRepository,
            UserRepository userRepository,
            AppProperties appProperties,
            Optional<JavaMailSender> mailSender
    ) {
        this.notificationRepository = notificationRepository;
        this.userRepository = userRepository;
        this.appProperties = appProperties;
        this.mailSender = mailSender;
    }

    @Transactional
    public Notification notifyUser(UUID hospitalId, UUID userId, String eventType, String title, String message) {
        Notification notification = new Notification();
        notification.setHospitalId(hospitalId);
        notification.setUserId(userId);
        notification.setChannel("IN_APP");
        notification.setEventType(eventType);
        notification.setTitle(title);
        notification.setMessage(message);
        notification.setDeliveryStatus("DELIVERED");
        notification = notificationRepository.save(notification);

        User user = userRepository.findById(userId).orElse(null);
        if (user != null) {
            dispatchEmailIfConfigured(user, title, message);
            dispatchFcmIfConfigured(user, title, message, eventType);
        }
        return notification;
    }

    @Transactional(readOnly = true)
    public List<Notification> listMyNotifications(UUID userId) {
        return notificationRepository.findTop50ByUserIdOrderByCreatedAtDesc(userId);
    }

    @Transactional(readOnly = true)
    public long unreadCount(UUID userId) {
        return notificationRepository.countByUserIdAndReadFalse(userId);
    }

    @Transactional
    public void markRead(UUID notificationId, UserPrincipal principal) {
        Notification n = notificationRepository.findById(notificationId)
                .orElseThrow(() -> new ResourceNotFoundException("Notification not found"));
        if (n.getUserId().equals(principal.getUserId())) {
            n.setRead(true);
            notificationRepository.save(n);
        }
    }

    @Async
    protected void dispatchEmailIfConfigured(User user, String title, String message) {
        if (!appProperties.notifications().emailEnabled() || mailSender.isEmpty()) {
            return;
        }
        try {
            SimpleMailMessage mail = new SimpleMailMessage();
            mail.setFrom(appProperties.notifications().fromEmail());
            mail.setTo(user.getEmail());
            mail.setSubject("[MedNexus] " + title);
            mail.setText(message);
            mailSender.get().send(mail);
        } catch (Exception ex) {
            log.warn("Email dispatch skipped/failed for {}: {}", user.getEmail(), ex.getMessage());
        }
    }

    @Async
    protected void dispatchFcmIfConfigured(User user, String title, String message, String eventType) {
        if (!appProperties.notifications().fcmEnabled()
                || appProperties.notifications().fcmServerKey() == null
                || appProperties.notifications().fcmServerKey().isBlank()
                || user.getFcmToken() == null
                || user.getFcmToken().isBlank()) {
            return;
        }
        try {
            String payload = """
                    {"to":"%s","notification":{"title":"%s","body":"%s"},"data":{"eventType":"%s"}}
                    """.formatted(
                    escapeJson(user.getFcmToken()),
                    escapeJson(title),
                    escapeJson(message),
                    escapeJson(eventType)
            );
            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create("https://fcm.googleapis.com/fcm/send"))
                    .header("Authorization", "key=" + appProperties.notifications().fcmServerKey())
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(payload))
                    .build();
            httpClient.sendAsync(req, HttpResponse.BodyHandlers.discarding());
        } catch (Exception ex) {
            log.warn("FCM dispatch failed for user {}: {}", user.getId(), ex.getMessage());
        }
    }

    private String escapeJson(String s) {
        return s == null ? "" : s.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
