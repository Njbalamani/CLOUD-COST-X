package com.cloudcostx.cloudaccount.domain;

import com.cloudcostx.common.domain.AbstractEntity;
import jakarta.persistence.*;

@Entity
@Table(name = "cloud_providers")
public class CloudProvider extends AbstractEntity {
    @Enumerated(EnumType.STRING)
    @Column(name = "code", nullable = false, length = 10, unique = true)
    public ProviderCode code;

    @Column(name = "display_name", nullable = false, length = 120)
    public String displayName;

    @Column(name = "active", nullable = false)
    public boolean active = true;

    @Column(name = "capabilities", length = 1000)
    public String capabilities;
}
