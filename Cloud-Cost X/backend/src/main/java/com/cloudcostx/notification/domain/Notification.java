package com.cloudcostx.notification.domain;

import com.cloudcostx.common.domain.AbstractEntity;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "notifications", indexes = @Index(name = "idx_notification_org_user", columnList = "organization_id, user_id, created_at"))
public class Notification extends AbstractEntity {
    @Column(name = "organization_id", nullable = false)
    public UUID organizationId;

    @Column(name = "user_id")
    public UUID userId;

    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false, length = 40)
    public NotificationType type;

    @Column(name = "title", nullable = false, length = 190)
    public String title;

    @Column(name = "message", nullable = false, length = 2000)
    public String message;

    @Column(name = "severity", nullable = false, length = 20)
    public String severity = "INFO";

    @Column(name = "read_at")
    public Instant readAt;

    @Column(name = "created_at", nullable = false)
    public Instant createdAt = Instant.now();

    @Column(name = "metadata", length = 2000)
    public String metadata;
}
