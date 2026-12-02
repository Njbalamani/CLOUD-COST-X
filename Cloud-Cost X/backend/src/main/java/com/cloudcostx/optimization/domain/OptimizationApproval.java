package com.cloudcostx.optimization.domain;

import com.cloudcostx.common.domain.AbstractEntity;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "optimization_approvals")
public class OptimizationApproval extends AbstractEntity {
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "recommendation_id", nullable = false)
    public OptimizationRecommendation recommendation;

    @Column(name = "approver_id", nullable = false)
    public UUID approverId;

    @Column(name = "decision", nullable = false, length = 20)
    public String decision;

    @Column(name = "notes", length = 1000)
    public String notes;

    @Column(name = "decided_at", nullable = false)
    public Instant decidedAt = Instant.now();
}
