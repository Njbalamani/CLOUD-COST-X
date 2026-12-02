package com.cloudcostx.budget.domain;

import com.cloudcostx.common.domain.AbstractEntity;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.util.UUID;

@Entity
@Table(name = "budget_allocations")
public class BudgetAllocation extends AbstractEntity {
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "budget_id", nullable = false)
    public Budget budget;

    @Column(name = "department_id")
    public UUID departmentId;

    @Column(name = "project_id")
    public UUID projectId;

    @Column(name = "cost_center_id")
    public UUID costCenterId;

    @Column(name = "amount", nullable = false, precision = 19, scale = 4)
    public BigDecimal amount;

    @Column(name = "percentage", precision = 7, scale = 4)
    public BigDecimal percentage;
}
