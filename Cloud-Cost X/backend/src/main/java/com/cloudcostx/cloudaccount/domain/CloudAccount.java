package com.cloudcostx.cloudaccount.domain;

import com.cloudcostx.common.domain.AbstractEntity;
import com.cloudcostx.organization.domain.Organization;
import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "cloud_accounts", uniqueConstraints = @UniqueConstraint(name = "uk_cloud_account", columnNames = {"organization_id", "provider", "account_identifier"}))
public class CloudAccount extends AbstractEntity {
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "organization_id", nullable = false)
    public Organization organization;

    @Enumerated(EnumType.STRING)
    @Column(name = "provider", nullable = false, length = 10)
    public ProviderCode provider;

    @Column(name = "account_identifier", nullable = false, length = 190)
    public String accountIdentifier;

    @Column(name = "display_name", nullable = false, length = 190)
    public String displayName;

    @Column(name = "account_type", length = 60)
    public String accountType;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    public AccountStatus status = AccountStatus.DISCONNECTED;

    @Column(name = "integration_mode", nullable = false, length = 30)
    public String integrationMode = "CSV_IMPORT";

    @Column(name = "last_health_check_at")
    public Instant lastHealthCheckAt;

    @Column(name = "health_message", length = 1000)
    public String healthMessage;

    @Column(name = "active", nullable = false)
    public boolean active = true;
}
