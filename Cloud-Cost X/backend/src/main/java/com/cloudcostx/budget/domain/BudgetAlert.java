package com.cloudcostx.budget.domain;

import com.cloudcostx.common.domain.AbstractEntity;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "budget_alerts", indexes = @Index(name = "idx_budget_alert_budget", columnList = "budget_id, triggered_at"))
public class BudgetAlert extends AbstractEntity {
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "budget_id", nullable = false)
    public Budget budget;

    @Column(name = "organization_id", nullable = false)
    public java.util.UUID organizationId;

    @Column(name = "threshold_pct", nullable = false, precision = 7, scale = 2)
    public BigDecimal thresholdPct;

    @Column(name = "consumed_amount", nullable = false, precision = 19, scale = 4)
    public BigDecimal consumedAmount;

    @Column(name = "message", length = 500)
    public String message;

    @Column(name = "triggered_at", nullable = false)
    public Instant triggeredAt = Instant.now();

    @Column(name = "acknowledged_at")
    public Instant acknowledgedAt;

    @Column(name = "notified", nullable = false)
    public boolean notified;
}
