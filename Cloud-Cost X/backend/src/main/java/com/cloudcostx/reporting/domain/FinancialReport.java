package com.cloudcostx.reporting.domain;

import com.cloudcostx.common.domain.AbstractEntity;
import jakarta.persistence.*;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "financial_reports")
public class FinancialReport extends AbstractEntity {
    @Column(name = "organization_id", nullable = false)
    public UUID organizationId;

    @Column(name = "report_type", nullable = false, length = 60)
    public String reportType;

    @Column(name = "title", nullable = false, length = 190)
    public String title;

    @Column(name = "period_start", nullable = false)
    public LocalDate periodStart;

    @Column(name = "period_end", nullable = false)
    public LocalDate periodEnd;

    @Column(name = "format", nullable = false, length = 10)
    public String format;

    @Column(name = "content", columnDefinition = "TEXT")
    public String content;

    @Column(name = "parameters", length = 2000)
    public String parameters;

    @Column(name = "generated_by")
    public UUID generatedBy;

    @Column(name = "generated_at", nullable = false)
    public Instant generatedAt = Instant.now();
}
