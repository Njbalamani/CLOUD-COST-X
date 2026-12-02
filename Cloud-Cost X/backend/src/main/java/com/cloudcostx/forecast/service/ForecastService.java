package com.cloudcostx.forecast.service;

import com.cloudcostx.common.exception.ApiException;
import com.cloudcostx.forecast.domain.CostForecast;
import com.cloudcostx.forecast.dto.ForecastDtos;
import com.cloudcostx.forecast.repository.CostForecastRepository;
import com.cloudcostx.ingestion.domain.BillingRecord;
import com.cloudcostx.ingestion.repository.BillingRecordRepository;
import com.cloudcostx.security.TenantService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class ForecastService {
    private final CostForecastRepository forecastRepository;
    private final BillingRecordRepository recordRepository;
    private final TenantService tenantService;
    private final int historicalMonths;

    public ForecastService(CostForecastRepository forecastRepository, BillingRecordRepository recordRepository,
                           TenantService tenantService,
                           @Value("${app.forecast.historical-months:12}") int historicalMonths) {
        this.forecastRepository = forecastRepository;
        this.recordRepository = recordRepository;
        this.tenantService = tenantService;
        this.historicalMonths = historicalMonths;
    }

    @Transactional
    public ForecastDtos.ForecastDto generate(UUID requestedOrgId, ForecastDtos.GenerateRequest request) {
        UUID orgId = tenantService.resolve(requestedOrgId);
        String scopeType = request == null || request.scopeType() == null ? "ORGANIZATION" : request.scopeType().toUpperCase();
        String scopeKey = request == null ? null : request.scopeKey();
        String period = request == null || request.period() == null ? "MONTHLY" : request.period().toUpperCase();
        int monthsAhead = request == null || request.monthsAhead() <= 0 ? 1 : request.monthsAhead();

        YearMonth current = YearMonth.now();
        LocalDate start = current.minusMonths(historicalMonths).atDay(1);
        LocalDate end = current.atEndOfMonth();
        List<BillingRecord> records = recordRepository.findByOrganizationIdAndBillingDateBetween(orgId, start, end);
        Map<YearMonth, BigDecimal> monthly = new LinkedHashMap<>();
        for (int i = historicalMonths; i >= 0; i--) {
            monthly.put(current.minusMonths(i), BigDecimal.ZERO);
        }
        for (BillingRecord record : records) {
            if (!matchesScope(record, scopeType, scopeKey)) continue;
            monthly.merge(YearMonth.from(record.billingDate), n(record.amountUsd), BigDecimal::add);
        }
        List<BigDecimal> values = new ArrayList<>(monthly.values());
        if (values.size() < 3) throw new ApiException("At least 3 months of billing history are required for forecasting",
                HttpStatus.BAD_REQUEST);
        BigDecimal total = values.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
        if (total.signum() == 0) throw new ApiException("No billing amounts available for forecasting", HttpStatus.BAD_REQUEST);

        Regression regression = regression(values);
        BigDecimal forecastValue = BigDecimal.ZERO;
        for (int i = 1; i <= monthsAhead; i++) {
            BigDecimal predicted = regression.intercept.add(regression.slope.multiply(
                    BigDecimal.valueOf(values.size() - 1 + i)));
            forecastValue = forecastValue.add(predicted.max(BigDecimal.ZERO));
        }
        LocalDate periodStart = current.plusMonths(1).atDay(1);
        LocalDate periodEnd = period.equals("QUARTERLY") ? periodStart.plusMonths(3).minusDays(1)
                : period.equals("ANNUAL") ? periodStart.plusMonths(12).minusDays(1)
                : periodStart.plusMonths(1).minusDays(1);
        if (period.equals("QUARTERLY") && monthsAhead < 3) {
            forecastValue = forecastValue.multiply(BigDecimal.valueOf(3).divide(BigDecimal.valueOf(monthsAhead), 2, RoundingMode.HALF_UP));
        }
        if (period.equals("ANNUAL") && monthsAhead < 12) {
            forecastValue = forecastValue.multiply(BigDecimal.valueOf(12).divide(BigDecimal.valueOf(monthsAhead), 2, RoundingMode.HALF_UP));
        }

        BigDecimal z = BigDecimal.valueOf(1.28);
        BigDecimal band = regression.residualStandardError.multiply(z).multiply(BigDecimal.valueOf(monthsAhead).sqrt(new java.math.MathContext(8)));
        CostForecast forecast = new CostForecast();
        forecast.organizationId = orgId;
        forecast.scopeType = scopeType;
        forecast.scopeKey = scopeKey;
        forecast.periodStart = periodStart;
        forecast.periodEnd = periodEnd;
        forecast.forecastAmount = forecastValue.setScale(2, RoundingMode.HALF_UP);
        forecast.lowerBound = forecastValue.subtract(band).max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);
        forecast.upperBound = forecastValue.add(band).setScale(2, RoundingMode.HALF_UP);
        forecast.confidenceLevel = BigDecimal.valueOf(80);
        forecast.method = "ordinary_least_squares_linear_trend";
        forecast.historicalMonths = values.size();
        forecast.assumptions = "Linear trend fitted to " + values.size() + " monthly totals using ordinary least squares. "
                + "Slope " + regression.slope.setScale(4, RoundingMode.HALF_UP) + " USD per month. "
                + "Residual standard error " + regression.residualStandardError.setScale(2, RoundingMode.HALF_UP)
                + " USD. Prediction interval assumes normally distributed residuals and no seasonality adjustment. "
                + "Forecast is a planning estimate, not an actual cost.";
        forecast.generatedAt = java.time.Instant.now();
        return ForecastDtos.from(forecastRepository.save(forecast));
    }

    public List<ForecastDtos.ForecastDto> list(UUID requestedOrgId) {
        UUID orgId = tenantService.resolve(requestedOrgId);
        return forecastRepository.findByOrganizationIdOrderByPeriodStartDesc(orgId).stream()
                .map(ForecastDtos::from).toList();
    }

    @Transactional
    public ForecastDtos.ForecastDto recordActual(UUID requestedOrgId, UUID forecastId, ForecastDtos.ActualRequest request) {
        UUID orgId = tenantService.resolve(requestedOrgId);
        CostForecast forecast = forecastRepository.findById(forecastId)
                .orElseThrow(() -> new ApiException("Forecast not found", HttpStatus.NOT_FOUND));
        if (!forecast.organizationId.equals(orgId)) {
            throw new ApiException("Forecast is outside your organization", HttpStatus.FORBIDDEN);
        }
        if (request.actualAmount() == null) throw new ApiException("Actual amount is required", HttpStatus.BAD_REQUEST);
        forecast.actualAmount = request.actualAmount();
        BigDecimal base = request.actualAmount().signum() == 0 ? forecast.forecastAmount : request.actualAmount();
        forecast.forecastErrorPct = base.signum() == 0 ? BigDecimal.ZERO
                : forecast.forecastAmount.subtract(request.actualAmount()).abs()
                .multiply(BigDecimal.valueOf(100)).divide(base, 2, RoundingMode.HALF_UP);
        return ForecastDtos.from(forecastRepository.save(forecast));
    }

    private boolean matchesScope(BillingRecord record, String scopeType, String scopeKey) {
        if (scopeKey == null || scopeKey.isBlank()) return true;
        return switch (scopeType) {
            case "PROVIDER" -> scopeKey.equalsIgnoreCase(record.provider);
            case "SERVICE" -> scopeKey.equalsIgnoreCase(record.serviceName);
            case "REGION" -> scopeKey.equalsIgnoreCase(record.region);
            case "PROJECT" -> scopeKey.equals(String.valueOf(record.projectId));
            default -> true;
        };
    }

    private Regression regression(List<BigDecimal> values) {
        int n = values.size();
        BigDecimal meanX = BigDecimal.valueOf(n - 1).divide(BigDecimal.valueOf(2), 8, RoundingMode.HALF_UP);
        BigDecimal meanY = values.stream().reduce(BigDecimal.ZERO, BigDecimal::add)
                .divide(BigDecimal.valueOf(n), 8, RoundingMode.HALF_UP);
        BigDecimal numerator = BigDecimal.ZERO;
        BigDecimal denominator = BigDecimal.ZERO;
        for (int i = 0; i < n; i++) {
            BigDecimal dx = BigDecimal.valueOf(i).subtract(meanX);
            BigDecimal dy = values.get(i).subtract(meanY);
            numerator = numerator.add(dx.multiply(dy));
            denominator = denominator.add(dx.multiply(dx));
        }
        BigDecimal slope = denominator.signum() == 0 ? BigDecimal.ZERO : numerator.divide(denominator, 8, RoundingMode.HALF_UP);
        BigDecimal intercept = meanY.subtract(slope.multiply(meanX));
        BigDecimal squaredResiduals = BigDecimal.ZERO;
        for (int i = 0; i < n; i++) {
            BigDecimal predicted = intercept.add(slope.multiply(BigDecimal.valueOf(i)));
            BigDecimal residual = values.get(i).subtract(predicted);
            squaredResiduals = squaredResiduals.add(residual.multiply(residual));
        }
        BigDecimal variance = squaredResiduals.divide(BigDecimal.valueOf(Math.max(1, n - 2)), 8, RoundingMode.HALF_UP);
        BigDecimal rse = variance.max(BigDecimal.ZERO).sqrt(new java.math.MathContext(8));
        return new Regression(intercept, slope, rse);
    }

    private BigDecimal n(BigDecimal value) { return value == null ? BigDecimal.ZERO : value; }

    private record Regression(BigDecimal intercept, BigDecimal slope, BigDecimal residualStandardError) {}
}
