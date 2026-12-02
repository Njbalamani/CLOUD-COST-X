package com.cloudcostx.ingestion.domain;

import com.cloudcostx.common.domain.AbstractEntity;
import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity
@Table(name = "cost_allocations", indexes = @Index(name = "idx_allocation_record", columnList = "billing_record_id"))
public class CostAllocation extends AbstractEntity {
    @Column(name = "organization_id", nullable = false)
    public java.util.UUID organizationId;

    @Column(name = "billing_record_id", nullable = false)
    public java.util.UUID billingRecordId;

    @Column(name = "project_id")
    public java.util.UUID projectId;

    @Column(name = "department_id")
    public java.util.UUID departmentId;

    @Column(name = "cost_center_id")
    public java.util.UUID costCenterId;

    @Column(name = "percentage", nullable = false, precision = 7, scale = 4)
    public BigDecimal percentage = BigDecimal.ONE;

    @Column(name = "allocated_amount", nullable = false, precision = 19, scale = 4)
    public BigDecimal allocatedAmount;

    @Column(name = "allocated_by")
    public java.util.UUID allocatedBy;
}
