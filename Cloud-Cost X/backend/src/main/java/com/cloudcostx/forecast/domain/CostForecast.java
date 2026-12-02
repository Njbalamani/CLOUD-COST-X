package com.cloudcostx.forecast.domain;

import com.cloudcostx.common.domain.AbstractEntity;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "cost_forecasts", indexes = @Index(name = "idx_forecast_org", columnList = "organization_id, period_start"))
public class CostForecast extends AbstractEntity {
    @Column(name = "organization_id", nullable = false)
    public UUID organizationId;

    @Column(name = "scope_type", nullable = false, length = 40)
    public String scopeType;

    @Column(name = "scope_key", length = 190)
    public String scopeKey;

    @Column(name = "period_start", nullable = false)
    public LocalDate periodStart;

    @Column(name = "period_end", nullable = false)
    public LocalDate periodEnd;

    @Column(name = "forecast_amount", nullable = false, precision = 19, scale = 4)
    public BigDecimal forecastAmount;

    @Column(name = "lower_bound", precision = 19, scale = 4)
    public BigDecimal lowerBound;

    @Column(name = "upper_bound", precision = 19, scale = 4)
    public BigDecimal upperBound;

    @Column(name = "confidence_level", precision = 5, scale = 2)
    public BigDecimal confidenceLevel = new BigDecimal("80");

    @Column(name = "method", nullable = false, length = 80)
    public String method;

    @Column(name = "assumptions", length = 2000)
    public String assumptions;

    @Column(name = "generated_at", nullable = false)
    public Instant generatedAt = Instant.now();

    @Column(name = "actual_amount", precision = 19, scale = 4)
    public BigDecimal actualAmount;

    @Column(name = "forecast_error_pct", precision = 12, scale = 4)
    public BigDecimal forecastErrorPct;

    @Column(name = "historical_months", nullable = false)
    public int historicalMonths;
}
