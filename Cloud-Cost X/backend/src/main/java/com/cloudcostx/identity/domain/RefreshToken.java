package com.cloudcostx.identity.domain;

import com.cloudcostx.common.domain.AbstractEntity;
import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "refresh_tokens")
public class RefreshToken extends AbstractEntity {
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    public User user;

    @Column(name = "token_hash", nullable = false, length = 128, unique = true)
    public String tokenHash;

    @Column(name = "expires_at", nullable = false)
    public Instant expiresAt;

    @Column(name = "revoked_at")
    public Instant revokedAt;

    @Column(name = "replaced_by_hash", length = 128)
    public String replacedByHash;

    @Column(name = "user_agent", length = 400)
    public String userAgent;

    @Column(name = "ip_address", length = 80)
    public String ipAddress;
}
