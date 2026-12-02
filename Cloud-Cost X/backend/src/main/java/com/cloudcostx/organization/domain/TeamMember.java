package com.cloudcostx.organization.domain;

import com.cloudcostx.common.domain.AbstractEntity;
import jakarta.persistence.*;

@Entity
@Table(name = "team_members", uniqueConstraints = @UniqueConstraint(name = "uk_team_member", columnNames = {"team_id", "user_id"}))
public class TeamMember extends AbstractEntity {
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "team_id", nullable = false)
    public Team team;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    public com.cloudcostx.identity.domain.User user;

    @Column(name = "member_role", length = 60)
    public String memberRole;
}
