package com.cloudcostx.notification.dto;

import com.cloudcostx.notification.domain.NotificationType;
import java.time.Instant;
import java.util.UUID;

public final class NotificationDtos {
    private NotificationDtos() {}

    public record NotificationDto(UUID id, NotificationType type, String title, String message,
                                  String severity, Instant readAt, Instant createdAt) {}
}
