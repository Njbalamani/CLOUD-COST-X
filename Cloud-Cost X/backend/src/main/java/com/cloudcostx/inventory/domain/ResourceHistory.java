package com.cloudcostx.inventory.domain;

import com.cloudcostx.common.domain.AbstractEntity;
import jakarta.persistence.*;

@Entity
@Table(name = "resource_history")
public class ResourceHistory extends AbstractEntity {
    @Column(name = "resource_id", nullable = false)
    public java.util.UUID resourceId;

    @Column(name = "organization_id", nullable = false)
    public java.util.UUID organizationId;

    @Column(name = "change_type", nullable = false, length = 80)
    public String changeType;

    @Column(name = "details", length = 2000)
    public String details;

    @Column(name = "changed_by")
    public java.util.UUID changedBy;
}
