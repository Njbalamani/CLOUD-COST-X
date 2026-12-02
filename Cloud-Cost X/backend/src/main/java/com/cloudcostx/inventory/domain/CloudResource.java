package com.cloudcostx.inventory.domain;

import com.cloudcostx.common.domain.AbstractEntity;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.HashSet;
import java.util.Set;

@Entity
@Table(name = "cloud_resources", indexes = {
        @Index(name = "idx_resource_org", columnList = "organization_id"),
        @Index(name = "idx_resource_provider_id", columnList = "provider_resource_id"),
        @Index(name = "idx_resource_account", columnList = "cloud_account_id")
}, uniqueConstraints = @UniqueConstraint(name = "uk_resource_identity", columnNames = {"organization_id", "provider", "provider_resource_id"}))
public class CloudResource extends AbstractEntity {
    @Column(name = "organization_id", nullable = false)
    public java.util.UUID organizationId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "cloud_account_id")
    public com.cloudcostx.cloudaccount.domain.CloudAccount cloudAccount;

    @Enumerated(EnumType.STRING)
    @Column(name = "provider", nullable = false, length = 10)
    public com.cloudcostx.cloudaccount.domain.ProviderCode provider;

    @Column(name = "provider_resource_id", nullable = false, length = 255)
    public String providerResourceId;

    @Column(name = "name", length = 255)
    public String name;

    @Column(name = "resource_type", nullable = false, length = 120)
    public String resourceType;

    @Column(name = "resource_category", nullable = false, length = 60)
    public String resourceCategory;

    @Column(name = "region", length = 80)
    public String region;

    @Column(name = "project_id")
    public java.util.UUID projectId;

    @Column(name = "owner_user_id")
    public java.util.UUID ownerUserId;

    @Column(name = "status", length = 40)
    public String status = "UNKNOWN";

    @Column(name = "source", nullable = false, length = 30)
    public String source = "MANUAL";

    @Column(name = "last_seen_at")
    public Instant lastSeenAt;

    @OneToMany(mappedBy = "resource", cascade = CascadeType.ALL, orphanRemoval = true)
    public Set<ResourceTag> tags = new HashSet<>();
}
