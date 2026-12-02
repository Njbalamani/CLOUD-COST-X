package com.cloudcostx.anomaly.domain;

import com.cloudcostx.common.domain.AbstractEntity;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "cost_anomalies", indexes = {
        @Index(name = "idx_anomaly_org_date", columnList = "organization_id, detection_date"),
        @Index(name = "idx_anomaly_scope", columnList = "organization_id, scope_key")
})
public class CostAnomaly extends AbstractEntity {
    @Column(name = "organization_id", nullable = false)
    public UUID organizationId;

    @Column(name = "detection_date", nullable = false)
    public LocalDate detectionDate;

    @Column(name = "scope_type", nullable = false, length = 40)
    public String scopeType;

    @Column(name = "scope_key", nullable = false, length = 190)
    public String scopeKey;

    @Column(name = "provider", length = 10)
    public String provider;

    @Column(name = "service_name", length = 190)
    public String serviceName;

    @Column(name = "region", length = 80)
    public String region;

    @Column(name = "project_id")
    public UUID projectId;

    @Column(name = "expected_amount", nullable = false, precision = 19, scale = 4)
    public BigDecimal expectedAmount;

    @Column(name = "actual_amount", nullable = false, precision = 19, scale = 4)
    public BigDecimal actualAmount;

    @Column(name = "deviation_pct", nullable = false, precision = 12, scale = 4)
    public BigDecimal deviationPct;

    @Enumerated(EnumType.STRING)
    @Column(name = "severity", nullable = false, length = 20)
    public AnomalySeverity severity;

    @Column(name = "method", nullable = false, length = 80)
    public String method;

    @Column(name = "explanation", nullable = false, length = 2000)
    public String explanation;

    @Column(name = "status", nullable = false, length = 40)
    public String status = "OPEN";

    @Column(name = "investigation_notes", length = 2000)
    public String investigationNotes;

    @Column(name = "investigated_by")
    public UUID investigatedBy;

    @Column(name = "investigated_at")
    public java.time.Instant investigatedAt;

    @Column(name = "fingerprint", length = 160)
    public String fingerprint;
}
