package com.cloudcostx.inventory.domain;

import com.cloudcostx.common.domain.AbstractEntity;
import jakarta.persistence.*;

@Entity
@Table(name = "resource_tags", uniqueConstraints = @UniqueConstraint(name = "uk_resource_tag", columnNames = {"resource_id", "tag_key"}))
public class ResourceTag extends AbstractEntity {
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "resource_id", nullable = false)
    public CloudResource resource;

    @Column(name = "tag_key", nullable = false, length = 120)
    public String tagKey;

    @Column(name = "tag_value", length = 255)
    public String tagValue;
}
