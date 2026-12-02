package com.cloudcostx.analytics.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public final class AnalyticsDtos {
    private AnalyticsDtos() {}

    public record Summary(BigDecimal totalCost, BigDecimal dailyAverage, long recordCount,
                          LocalDate from, LocalDate to, String currency) {}

    public record BreakdownItem(String key, String label, BigDecimal amount, BigDecimal percentage) {}

    public record DailyPoint(LocalDate date, BigDecimal amount) {}

    public record CostRecordDto(UUID id, LocalDate billingDate, String provider, String service,
                                String region, String resourceId, BigDecimal amount, String currency,
                                BigDecimal amountUsd, UUID projectId, UUID departmentId) {}
}
