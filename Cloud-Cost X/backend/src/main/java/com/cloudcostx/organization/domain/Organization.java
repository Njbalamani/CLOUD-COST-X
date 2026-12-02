package com.cloudcostx.organization.domain;

import com.cloudcostx.common.domain.AbstractEntity;
import jakarta.persistence.*;

@Entity
@Table(name = "organizations", uniqueConstraints = @UniqueConstraint(name = "uk_org_slug", columnNames = "slug"))
public class Organization extends AbstractEntity {
    @Column(name = "name", nullable = false, length = 190)
    public String name;

    @Column(name = "slug", nullable = false, length = 120)
    public String slug;

    @Column(name = "description", length = 1000)
    public String description;

    @Column(name = "default_currency", nullable = false, length = 3)
    public String defaultCurrency = "USD";

    @Column(name = "active", nullable = false)
    public boolean active = true;
}
