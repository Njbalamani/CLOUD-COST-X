package com.cloudcostx.notification.service;

import com.cloudcostx.common.dto.PageResponse;
import com.cloudcostx.common.exception.ApiException;
import com.cloudcostx.notification.domain.Notification;
import com.cloudcostx.notification.domain.NotificationType;
import com.cloudcostx.notification.dto.NotificationDtos;
import com.cloudcostx.notification.repository.NotificationRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

@Service
public class NotificationService {
    private final NotificationRepository repository;
    private final SimpMessagingTemplate messagingTemplate;
    private final ObjectMapper objectMapper;

    public NotificationService(NotificationRepository repository, SimpMessagingTemplate messagingTemplate,
                               ObjectMapper objectMapper) {
        this.repository = repository;
        this.messagingTemplate = messagingTemplate;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public Notification create(UUID organizationId, UUID userId, NotificationType type, String title,
                               String message, String severity, String metadata) {
        Notification notification = new Notification();
        notification.organizationId = organizationId;
        notification.userId = userId;
        notification.type = type;
        notification.title = title;
        notification.message = message;
        notification.severity = severity == null ? "INFO" : severity;
        notification.metadata = metadata;
        notification.createdAt = Instant.now();
        notification = repository.save(notification);
        try {
            String payload = objectMapper.writeValueAsString(toDto(notification));
            messagingTemplate.convertAndSend("/topic/organization/" + organizationId + "/notifications", payload);
            if (userId != null) messagingTemplate.convertAndSendToUser(userId.toString(), "/queue/notifications", payload);
        } catch (Exception ignored) {
            // WebSocket delivery is best-effort; persisted notification remains available.
        }
        return notification;
    }

    public PageResponse<NotificationDtos.NotificationDto> organizationNotifications(UUID orgId, Pageable pageable) {
        return PageResponse.of(repository.findByOrganizationIdOrderByCreatedAtDesc(orgId, pageable).map(this::toDto));
    }

    public PageResponse<NotificationDtos.NotificationDto> myNotifications(UUID orgId, UUID userId, Pageable pageable) {
        return PageResponse.of(repository.findByOrganizationIdAndUserIdOrderByCreatedAtDesc(orgId, userId, pageable)
                .map(this::toDto));
    }

    public long unreadCount(UUID orgId, UUID userId) {
        return userId == null ? repository.countByOrganizationIdAndReadAtIsNull(orgId)
                : repository.countByOrganizationIdAndUserIdAndReadAtIsNull(orgId, userId);
    }

    @Transactional
    public void markRead(UUID orgId, UUID userId, UUID notificationId) {
        Notification notification = repository.findById(notificationId)
                .orElseThrow(() -> new ApiException("Notification not found", HttpStatus.NOT_FOUND));
        if (!notification.organizationId.equals(orgId)) {
            throw new ApiException("Notification is outside your organization", HttpStatus.FORBIDDEN);
        }
        if (notification.userId != null && !notification.userId.equals(userId)) {
            throw new ApiException("Notification is not addressed to this user", HttpStatus.FORBIDDEN);
        }
        if (notification.readAt == null) notification.readAt = Instant.now();
        repository.save(notification);
    }

    @KafkaListener(topics = "cloudcostx.notifications", groupId = "cloudcostx-notifications")
    @Transactional
    public void consume(String message) {
        try {
            JsonNode node = objectMapper.readTree(message);
            String organizationId = node.path("organizationId").asText(null);
            if (organizationId == null) return;
            create(UUID.fromString(organizationId),
                    node.hasNonNull("userId") ? UUID.fromString(node.get("userId").asText()) : null,
                    NotificationType.valueOf(node.path("type").asText("SYSTEM")),
                    node.path("title").asText("Notification"),
                    node.path("message").asText(""),
                    node.path("severity").asText("INFO"),
                    node.hasNonNull("metadata") ? node.get("metadata").toString() : null);
        } catch (Exception ignored) {
            // Malformed events are skipped to avoid blocking the consumer.
        }
    }

    private NotificationDtos.NotificationDto toDto(Notification n) {
        return new NotificationDtos.NotificationDto(n.id, n.type, n.title, n.message, n.severity, n.readAt, n.createdAt);
    }
}
