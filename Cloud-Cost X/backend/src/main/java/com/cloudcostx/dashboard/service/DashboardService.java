package com.cloudcostx.dashboard.service;

import com.cloudcostx.analytics.dto.AnalyticsDtos;
import com.cloudcostx.analytics.service.AnalyticsService;
import com.cloudcostx.anomaly.dto.AnomalyDtos;
import com.cloudcostx.anomaly.repository.CostAnomalyRepository;
import com.cloudcostx.budget.domain.ApprovalStatus;
import com.cloudcostx.budget.domain.Budget;
import com.cloudcostx.budget.dto.BudgetDtos;
import com.cloudcostx.budget.repository.BudgetRepository;
import com.cloudcostx.budget.service.BudgetService;
import com.cloudcostx.dashboard.dto.DashboardDtos;
import com.cloudcostx.forecast.domain.CostForecast;
import com.cloudcostx.forecast.repository.CostForecastRepository;
import com.cloudcostx.notification.repository.NotificationRepository;
import com.cloudcostx.optimization.domain.RecommendationStatus;
import com.cloudcostx.optimization.repository.OptimizationRecommendationRepository;
import com.cloudcostx.security.CurrentUser;
import com.cloudcostx.security.TenantService;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

@Service
public class DashboardService {
    private final AnalyticsService analyticsService;
    private final BudgetService budgetService;
    private final BudgetRepository budgetRepository;
    private final CostAnomalyRepository anomalyRepository;
    private final CostForecastRepository forecastRepository;
    private final OptimizationRecommendationRepository recommendationRepository;
    private final NotificationRepository notificationRepository;
    private final TenantService tenantService;

    public DashboardService(AnalyticsService analyticsService, BudgetService budgetService,
                            BudgetRepository budgetRepository, CostAnomalyRepository anomalyRepository,
                            CostForecastRepository forecastRepository,
                            OptimizationRecommendationRepository recommendationRepository,
                            NotificationRepository notificationRepository, TenantService tenantService) {
        this.analyticsService = analyticsService;
        this.budgetService = budgetService;
        this.budgetRepository = budgetRepository;
        this.anomalyRepository = anomalyRepository;
        this.forecastRepository = forecastRepository;
        this.recommendationRepository = recommendationRepository;
        this.notificationRepository = notificationRepository;
        this.tenantService = tenantService;
    }

    public DashboardDtos.DashboardDto executive(UUID requestedOrgId, LocalDate from, LocalDate to) {
        UUID orgId = tenantService.resolve(requestedOrgId);
        LocalDate end = to == null ? LocalDate.now().minusDays(1) : to;
        LocalDate start = from == null ? end.minusDays(29) : from;
        AnalyticsDtos.Summary summary = analyticsService.summary(orgId, start, end, null, null, null, null, null, null);
        long days = Math.max(1, ChronoUnit.DAYS.between(start, end) + 1);
        AnalyticsDtos.Summary previous = analyticsService.summary(orgId, start.minusDays(days), start.minusDays(1),
                null, null, null, null, null, null);
        BigDecimal changePct = previous.totalCost().signum() == 0 ? BigDecimal.ZERO
                : summary.totalCost().subtract(previous.totalCost()).abs()
                .multiply(BigDecimal.valueOf(100)).divide(previous.totalCost(), 1, RoundingMode.HALF_UP);

        int activeBudgets = 0;
        int budgetsOverThreshold = 0;
        for (Budget budget : budgetRepository.findByOrganizationId(orgId)) {
            if (!budget.active || budget.approvalStatus != ApprovalStatus.APPROVED) continue;
            activeBudgets++;
            BudgetDtos.ConsumptionDto consumption = budgetService.consumption(orgId, budget.id);
            if (!consumption.status().equals("ON_TRACK")) budgetsOverThreshold++;
        }

        List<com.cloudcostx.anomaly.domain.CostAnomaly> anomalies =
                anomalyRepository.findByOrganizationIdOrderByDetectionDateDesc(orgId, PageRequest.of(0, 1000)).getContent();
        long openAnomalies = anomalies.stream().filter(a -> "OPEN".equals(a.status)).count();

        var pendingRecommendations = recommendationRepository.findByOrganizationIdAndStatus(orgId, RecommendationStatus.PENDING);
        BigDecimal potentialSavings = pendingRecommendations.stream()
                .map(r -> r.estimatedSavings == null ? BigDecimal.ZERO : r.estimatedSavings)
                .reduce(BigDecimal.ZERO, BigDecimal::add).setScale(2, RoundingMode.HALF_UP);

        CostForecast latestForecast = forecastRepository.findByOrganizationIdOrderByPeriodStartDesc(orgId).stream()
                .filter(f -> f.scopeType.equals("ORGANIZATION") && !f.periodStart.isBefore(LocalDate.now()))
                .findFirst().orElse(null);
        BigDecimal forecasted = latestForecast == null ? BigDecimal.ZERO : latestForecast.forecastAmount;

        long unread = notificationRepository.countByOrganizationIdAndUserIdAndReadAtIsNull(
                orgId, CurrentUser.userId());
        BigDecimal unallocatedCost = analyticsService.breakdown(orgId, "project", start, end,
                null, null, null, null, null, null).stream()
                .filter(item -> item.key().equals("UNASSIGNED"))
                .map(AnalyticsDtos.BreakdownItem::amount)
                .findFirst().orElse(BigDecimal.ZERO);

        return new DashboardDtos.DashboardDto(start, end, summary.totalCost(), previous.totalCost(), changePct,
                summary.dailyAverage(), (int) summary.recordCount(), activeBudgets, budgetsOverThreshold,
                openAnomalies, pendingRecommendations.size(), potentialSavings, forecasted, unread,
                unallocatedCost, analyticsService.breakdown(orgId, "provider", start, end,
                        null, null, null, null, null, null),
                analyticsService.breakdown(orgId, "service", start, end,
                        null, null, null, null, null, null).stream().limit(10).toList(),
                anomalies.stream().limit(5).map(this::toDto).toList());
    }

    private AnomalyDtos.AnomalyDto toDto(com.cloudcostx.anomaly.domain.CostAnomaly a) {
        return new AnomalyDtos.AnomalyDto(a.id, a.detectionDate, a.scopeType, a.scopeKey, a.provider,
                a.serviceName, a.region, a.expectedAmount, a.actualAmount, a.deviationPct, a.severity,
                a.method, a.explanation, a.status, a.investigationNotes);
    }
}
