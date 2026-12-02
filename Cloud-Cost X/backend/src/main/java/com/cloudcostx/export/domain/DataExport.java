package com.cloudcostx.export.domain;

import com.cloudcostx.common.domain.AbstractEntity;
import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "data_exports", indexes = @Index(name = "idx_data_export_org",
        columnList = "organization_id, generated_at"))
public class DataExport extends AbstractEntity {
    @Column(name = "organization_id", nullable = false)
    public UUID organizationId;

    @Column(name = "dataset", nullable = false, length = 60)
    public String dataset;

    @Column(name = "format", nullable = false, length = 10)
    public String format;

    @Column(name = "status", nullable = false, length = 20)
    public String status = "COMPLETED";

    @Column(name = "file_name", length = 255)
    public String fileName;

    @Column(name = "row_count", nullable = false)
    public int rowCount;

    @Column(name = "content", columnDefinition = "TEXT")
    public String content;

    @Column(name = "parameters", length = 2000)
    public String parameters;

    @Column(name = "requested_by")
    public UUID requestedBy;

    @Column(name = "generated_at", nullable = false)
    public Instant generatedAt = Instant.now();
}
