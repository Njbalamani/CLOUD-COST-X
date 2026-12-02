package com.cloudcostx.common.audit;

import java.time.Instant;
import java.util.UUID;

public final class AuditDtos {
    private AuditDtos() {}

    public record LogDto(UUID id, Instant createdAt, UUID organizationId, UUID userId, String userEmail,
                         String action, String entityType, String entityId, String details, String ipAddress) {}

    public static LogDto from(AuditLog log) {
        return new LogDto(log.id, log.createdAt, log.organizationId, log.userId, log.userEmail,
                log.action, log.entityType, log.entityId, log.details, log.ipAddress);
    }
}
