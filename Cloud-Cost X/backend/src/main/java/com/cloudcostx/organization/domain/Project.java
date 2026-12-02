package com.cloudcostx.organization.domain;

import com.cloudcostx.common.domain.AbstractEntity;
import jakarta.persistence.*;

@Entity
@Table(name = "projects", uniqueConstraints = @UniqueConstraint(name = "uk_project_code", columnNames = {"organization_id", "code"}))
public class Project extends AbstractEntity {
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "organization_id", nullable = false)
    public Organization organization;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "department_id")
    public Department department;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "cost_center_id")
    public CostCenter costCenter;

    @Column(name = "name", nullable = false, length = 190)
    public String name;

    @Column(name = "code", nullable = false, length = 40)
    public String code;

    @Column(name = "active", nullable = false)
    public boolean active = true;
}
