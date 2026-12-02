package com.cloudcostx.allocation.domain;

import com.cloudcostx.common.domain.AbstractEntity;
import jakarta.persistence.*;

import java.util.UUID;

@Entity
@Table(name = "allocation_rules", indexes = @Index(name = "idx_allocation_rule_org",
        columnList = "organization_id, active, priority"))
public class AllocationRule extends AbstractEntity {
    @Column(name = "organization_id", nullable = false)
    public UUID organizationId;

    @Column(name = "name", nullable = false, length = 190)
    public String name;

    @Column(name = "description", length = 1000)
    public String description;

    @Column(name = "tag_key", length = 120)
    public String tagKey;

    @Column(name = "tag_value", length = 255)
    public String tagValue;

    @Column(name = "provider", length = 10)
    public String provider;

    @Column(name = "service_name", length = 190)
    public String serviceName;

    @Column(name = "target_project_id")
    public UUID targetProjectId;

    @Column(name = "target_department_id")
    public UUID targetDepartmentId;

    @Column(name = "target_cost_center_id")
    public UUID targetCostCenterId;

    @Column(name = "priority", nullable = false)
    public int priority = 100;

    @Column(name = "active", nullable = false)
    public boolean active = true;
}
