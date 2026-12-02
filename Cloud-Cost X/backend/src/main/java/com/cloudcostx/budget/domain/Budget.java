package com.cloudcostx.budget.domain;

import com.cloudcostx.common.domain.AbstractEntity;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "budgets", indexes = @Index(name = "idx_budget_org", columnList = "organization_id, period_start"))
public class Budget extends AbstractEntity {
    @Column(name = "organization_id", nullable = false)
    public UUID organizationId;

    @Column(name = "name", nullable = false, length = 190)
    public String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "scope", nullable = false, length = 20)
    public BudgetScope scope;

    @Column(name = "department_id")
    public UUID departmentId;

    @Column(name = "project_id")
    public UUID projectId;

    @Enumerated(EnumType.STRING)
    @Column(name = "period", nullable = false, length = 20)
    public BudgetPeriod period;

    @Column(name = "amount", nullable = false, precision = 19, scale = 4)
    public BigDecimal amount;

    @Column(name = "currency", nullable = false, length = 3)
    public String currency = "USD";

    @Column(name = "period_start", nullable = false)
    public LocalDate periodStart;

    @Column(name = "period_end", nullable = false)
    public LocalDate periodEnd;

    @Column(name = "thresholds", length = 255)
    public String thresholds = "50,75,90,100";

    @Enumerated(EnumType.STRING)
    @Column(name = "approval_status", nullable = false, length = 20)
    public ApprovalStatus approvalStatus = ApprovalStatus.DRAFT;

    @Column(name = "approved_by")
    public UUID approvedBy;

    @Column(name = "active", nullable = false)
    public boolean active = true;

    @Column(name = "notes", length = 1000)
    public String notes;
}
