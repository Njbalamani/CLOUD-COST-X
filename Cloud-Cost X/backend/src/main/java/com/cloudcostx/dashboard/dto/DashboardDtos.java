package com.cloudcostx.dashboard.dto;

import com.cloudcostx.analytics.dto.AnalyticsDtos;
import com.cloudcostx.anomaly.dto.AnomalyDtos;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public final class DashboardDtos {
    private DashboardDtos() {}

    public record DashboardDto(LocalDate from, LocalDate to, BigDecimal totalCost, BigDecimal previousCost,
                               BigDecimal changePct, BigDecimal dailyAverage, int recordCount,
                               int activeBudgets, int budgetsOverThreshold, long openAnomalies,
                               int pendingRecommendations, BigDecimal potentialSavings,
                               BigDecimal forecastedNextMonth, long unreadNotifications,
                               BigDecimal unallocatedCost, List<AnalyticsDtos.BreakdownItem> providerBreakdown,
                               List<AnalyticsDtos.BreakdownItem> topServices,
                               List<AnomalyDtos.AnomalyDto> recentAnomalies) {}
}
