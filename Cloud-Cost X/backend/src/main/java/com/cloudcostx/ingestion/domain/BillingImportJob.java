package com.cloudcostx.ingestion.domain;

import com.cloudcostx.cloudaccount.domain.CloudAccount;
import com.cloudcostx.common.domain.AbstractEntity;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "billing_import_jobs", indexes = @Index(name = "idx_import_org", columnList = "organization_id, started_at"))
public class BillingImportJob extends AbstractEntity {
    @Column(name = "organization_id", nullable = false)
    public UUID organizationId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "cloud_account_id")
    public CloudAccount cloudAccount;

    @Column(name = "file_name", length = 255)
    public String fileName;

    @Column(name = "source", nullable = false, length = 30)
    public String source;

    @Column(name = "data_mode", nullable = false, length = 20)
    public String dataMode = "PROVIDER";

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    public ImportJobStatus status = ImportJobStatus.PENDING;

    @Column(name = "total_rows", nullable = false)
    public int totalRows;

    @Column(name = "imported_rows", nullable = false)
    public int importedRows;

    @Column(name = "duplicate_rows", nullable = false)
    public int duplicateRows;

    @Column(name = "failed_rows", nullable = false)
    public int failedRows;

    @Column(name = "started_at")
    public Instant startedAt;

    @Column(name = "completed_at")
    public Instant completedAt;

    @Column(name = "message", length = 2000)
    public String message;

    @Column(name = "created_by")
    public UUID createdBy;

    @Column(name = "attempt", nullable = false)
    public int attempt = 1;

    @Column(name = "idempotency_key", length = 120)
    public String idempotencyKey;

    @Column(name = "payload", columnDefinition = "TEXT")
    public String payload;

    @Column(name = "date_from")
    public java.time.LocalDate dateFrom;

    @Column(name = "date_to")
    public java.time.LocalDate dateTo;
}
