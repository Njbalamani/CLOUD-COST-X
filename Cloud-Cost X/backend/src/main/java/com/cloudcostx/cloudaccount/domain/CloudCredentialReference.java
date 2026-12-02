package com.cloudcostx.cloudaccount.domain;

import com.cloudcostx.common.domain.AbstractEntity;
import jakarta.persistence.*;

@Entity
@Table(name = "cloud_credential_references", uniqueConstraints = @UniqueConstraint(name = "uk_credential_ref", columnNames = {"cloud_account_id", "secret_reference"}))
public class CloudCredentialReference extends AbstractEntity {
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "cloud_account_id", nullable = false)
    public CloudAccount cloudAccount;

    @Column(name = "secret_reference", nullable = false, length = 255)
    public String secretReference;

    @Column(name = "credential_type", nullable = false, length = 60)
    public String credentialType;

    @Column(name = "external_id", length = 190)
    public String externalId;

    @Column(name = "scope_description", length = 1000)
    public String scopeDescription;

    @Column(name = "active", nullable = false)
    public boolean active = true;
}
