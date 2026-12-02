package com.cloudcostx.common.audit;

import com.cloudcostx.common.domain.AbstractEntity;
import jakarta.persistence.*;
import java.util.UUID;

@Entity
@Table(name = "audit_logs", indexes = {
        @Index(name = "idx_audit_org_time", columnList = "organization_id, created_at"),
        @Index(name = "idx_audit_user", columnList = "user_id")
})
public class AuditLog extends AbstractEntity {
    @Column(name = "organization_id")
    public UUID organizationId;

    @Column(name = "user_id")
    public UUID userId;

    @Column(name = "user_email", length = 190)
    public String userEmail;

    @Column(name = "action", nullable = false, length = 120)
    public String action;

    @Column(name = "entity_type", length = 120)
    public String entityType;

    @Column(name = "entity_id", length = 80)
    public String entityId;

    @Column(name = "details", length = 2000)
    public String details;

    @Column(name = "ip_address", length = 80)
    public String ipAddress;
}
