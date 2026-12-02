package com.cloudcostx.savedview.domain;

import com.cloudcostx.common.domain.AbstractEntity;
import jakarta.persistence.*;

import java.util.UUID;

@Entity
@Table(name = "saved_views", indexes = {
        @Index(name = "idx_saved_view_org", columnList = "organization_id, resource_type"),
        @Index(name = "idx_saved_view_user", columnList = "user_id")
})
public class SavedView extends AbstractEntity {
    @Column(name = "organization_id", nullable = false)
    public UUID organizationId;

    @Column(name = "user_id", nullable = false)
    public UUID userId;

    @Column(name = "name", nullable = false, length = 120)
    public String name;

    @Column(name = "resource_type", nullable = false, length = 60)
    public String resourceType;

    @Column(name = "filters", nullable = false, columnDefinition = "TEXT")
    public String filters;

    @Column(name = "shared", nullable = false)
    public boolean shared;

    @Column(name = "is_default", nullable = false)
    public boolean isDefault;
}
