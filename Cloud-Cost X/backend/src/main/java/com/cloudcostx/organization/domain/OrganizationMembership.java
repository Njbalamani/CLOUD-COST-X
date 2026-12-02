package com.cloudcostx.organization.domain;

import com.cloudcostx.common.domain.AbstractEntity;
import com.cloudcostx.identity.domain.PlatformRole;
import jakarta.persistence.*;

@Entity
@Table(name = "organization_memberships", uniqueConstraints = @UniqueConstraint(name = "uk_membership", columnNames = {"organization_id", "user_id"}))
public class OrganizationMembership extends AbstractEntity {
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "organization_id", nullable = false)
    public Organization organization;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    public com.cloudcostx.identity.domain.User user;

    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false, length = 40)
    public PlatformRole role;

    @Column(name = "active", nullable = false)
    public boolean active = true;
}
