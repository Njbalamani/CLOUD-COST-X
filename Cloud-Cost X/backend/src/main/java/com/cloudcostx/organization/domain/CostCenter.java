package com.cloudcostx.organization.domain;

import com.cloudcostx.common.domain.AbstractEntity;
import jakarta.persistence.*;

@Entity
@Table(name = "cost_centers", uniqueConstraints = @UniqueConstraint(name = "uk_cost_center_code", columnNames = {"organization_id", "code"}))
public class CostCenter extends AbstractEntity {
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "organization_id", nullable = false)
    public Organization organization;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "department_id")
    public Department department;

    @Column(name = "name", nullable = false, length = 190)
    public String name;

    @Column(name = "code", nullable = false, length = 40)
    public String code;

    @Column(name = "active", nullable = false)
    public boolean active = true;
}
