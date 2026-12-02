package com.cloudcostx.optimization.domain;

import com.cloudcostx.common.domain.AbstractEntity;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.util.UUID;

@Entity
@Table(name = "optimization_recommendations", indexes = @Index(name = "idx_reco_org_status", columnList = "organization_id, status"))
public class OptimizationRecommendation extends AbstractEntity {
    @Column(name = "organization_id", nullable = false)
    public UUID organizationId;

    @Column(name = "resource_id", length = 255)
    public String resourceId;

    @Column(name = "resource_name", length = 255)
    public String resourceName;

    @Column(name = "provider", length = 10)
    public String provider;

    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false, length = 50)
    public RecommendationType type;

    @Column(name = "reason", nullable = false, length = 2000)
    public String reason;

    @Column(name = "estimated_savings", nullable = false, precision = 19, scale = 4)
    public BigDecimal estimatedSavings;

    @Column(name = "currency", nullable = false, length = 3)
    public String currency = "USD";

    @Column(name = "calculation_assumptions", nullable = false, length = 2000)
    public String calculationAssumptions;

    @Column(name = "confidence", nullable = false, length = 20)
    public String confidence = "MEDIUM";

    @Column(name = "recommended_action", nullable = false, length = 2000)
    public String recommendedAction;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    public RecommendationStatus status = RecommendationStatus.PENDING;

    @Column(name = "evidence", length = 2000)
    public String evidence;

    @Column(name = "annualized", nullable = false)
    public boolean annualized = true;
}
