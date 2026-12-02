package com.cloudcostx.organization.domain;

import com.cloudcostx.common.domain.AbstractEntity;
import jakarta.persistence.*;

@Entity
@Table(name = "teams", uniqueConstraints = @UniqueConstraint(name = "uk_team_name", columnNames = {"organization_id", "name"}))
public class Team extends AbstractEntity {
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "organization_id", nullable = false)
    public Organization organization;

    @Column(name = "name", nullable = false, length = 190)
    public String name;

    @Column(name = "description", length = 500)
    public String description;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "lead_user_id")
    public com.cloudcostx.identity.domain.User lead;
}
