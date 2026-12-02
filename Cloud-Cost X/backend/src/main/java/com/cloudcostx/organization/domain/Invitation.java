package com.cloudcostx.organization.domain;

import com.cloudcostx.common.domain.AbstractEntity;
import com.cloudcostx.identity.domain.PlatformRole;
import jakarta.persistence.*;

import java.time.Instant;

@Entity
@Table(name = "invitations")
public class Invitation extends AbstractEntity {
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "organization_id", nullable = false)
    public Organization organization;

    @Column(name = "email", nullable = false, length = 190)
    public String email;

    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false, length = 40)
    public PlatformRole role;

    @Column(name = "token", nullable = false, length = 120, unique = true)
    public String token;

    @Column(name = "expires_at", nullable = false)
    public Instant expiresAt;

    @Column(name = "accepted_at")
    public Instant acceptedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "invited_by")
    public com.cloudcostx.identity.domain.User invitedBy;
}
