package com.cloudcostx.chargeback.domain;

import com.cloudcostx.common.domain.AbstractEntity;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "chargeback_statements", indexes = @Index(name = "idx_chargeback_statement_org",
        columnList = "organization_id, generated_at"))
public class ChargebackStatement extends AbstractEntity {
    @Column(name = "organization_id", nullable = false)
    public UUID organizationId;

    @Column(name = "title", nullable = false, length = 190)
    public String title;

    @Column(name = "dimension", nullable = false, length = 20)
    public String dimension;

    @Column(name = "period_start", nullable = false)
    public LocalDate periodStart;

    @Column(name = "period_end", nullable = false)
    public LocalDate periodEnd;

    @Column(name = "status", nullable = false, length = 20)
    public String status = "DRAFT";

    @Column(name = "total_amount", nullable = false, precision = 19, scale = 4)
    public BigDecimal totalAmount = BigDecimal.ZERO;

    @Column(name = "currency", nullable = false, length = 3)
    public String currency = "USD";

    @Column(name = "line_items", columnDefinition = "TEXT")
    public String lineItems;

    @Column(name = "notes", length = 1000)
    public String notes;

    @Column(name = "generated_by")
    public UUID generatedBy;

    @Column(name = "generated_at", nullable = false)
    public Instant generatedAt = Instant.now();

    @Column(name = "issued_by")
    public UUID issuedBy;

    @Column(name = "issued_at")
    public Instant issuedAt;
}
