package com.cloudcostx.ingestion.domain;

import com.cloudcostx.common.domain.AbstractEntity;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "billing_records", indexes = {
        @Index(name = "idx_billing_org_date", columnList = "organization_id, billing_date"),
        @Index(name = "idx_billing_account_date", columnList = "cloud_account_id, billing_date"),
        @Index(name = "idx_billing_project", columnList = "project_id"),
        @Index(name = "idx_billing_department", columnList = "department_id"),
        @Index(name = "idx_billing_service", columnList = "service_name")
}, uniqueConstraints = @UniqueConstraint(name = "uk_billing_external_id", columnNames = {"organization_id", "external_id"}))
public class BillingRecord extends AbstractEntity {
    @Column(name = "organization_id", nullable = false)
    public UUID organizationId;

    @Column(name = "cloud_account_id")
    public UUID cloudAccountId;

    @Column(name = "external_id", nullable = false, length = 255)
    public String externalId;

    @Column(name = "billing_date", nullable = false)
    public LocalDate billingDate;

    @Column(name = "provider", nullable = false, length = 10)
    public String provider;

    @Column(name = "service_name", nullable = false, length = 190)
    public String serviceName;

    @Column(name = "region", length = 80)
    public String region;

    @Column(name = "resource_id", length = 255)
    public String resourceId;

    @Column(name = "project_id")
    public UUID projectId;

    @Column(name = "department_id")
    public UUID departmentId;

    @Column(name = "cost_center_id")
    public UUID costCenterId;

    @Column(name = "amount", nullable = false, precision = 19, scale = 4)
    public BigDecimal amount;

    @Column(name = "currency", nullable = false, length = 3)
    public String currency = "USD";

    @Column(name = "amount_usd", precision = 19, scale = 4)
    public BigDecimal amountUsd;

    @Column(name = "exchange_rate", precision = 19, scale = 8)
    public BigDecimal exchangeRate = BigDecimal.ONE;

    @Column(name = "usage_quantity", precision = 19, scale = 4)
    public BigDecimal usageQuantity = BigDecimal.ZERO;

    @Column(name = "usage_unit", length = 40)
    public String usageUnit;

    @Column(name = "source", nullable = false, length = 30)
    public String source;

    @Column(name = "data_mode", nullable = false, length = 20)
    public String dataMode = "PROVIDER";

    @Column(name = "import_job_id")
    public UUID importJobId;

    @Column(name = "description", length = 500)
    public String description;
}
