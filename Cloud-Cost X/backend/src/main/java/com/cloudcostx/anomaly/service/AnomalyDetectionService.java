package com.cloudcostx.anomaly.service;

import com.cloudcostx.anomaly.domain.AnomalySeverity;
import com.cloudcostx.anomaly.domain.CostAnomaly;
import com.cloudcostx.anomaly.dto.AnomalyDtos;
import com.cloudcostx.anomaly.repository.CostAnomalyRepository;
import com.cloudcostx.common.dto.PageResponse;
import com.cloudcostx.common.exception.ApiException;
import com.cloudcostx.ingestion.domain.BillingRecord;
import com.cloudcostx.ingestion.repository.BillingRecordRepository;
import com.cloudcostx.notification.domain.NotificationType;
import com.cloudcostx.notification.service.NotificationService;
import com.cloudcostx.security.CurrentUser;
import com.cloudcostx.security.TenantService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class AnomalyDetectionService {
    private final CostAnomalyRepository anomalyRepository;
    private final BillingRecordRepository recordRepository;
    private final NotificationService notificationService;
    private final TenantService tenantService;
    private final int lookbackDays;
    private final BigDecimal sigmaThreshold;
    private final BigDecimal minAbsoluteDeviation;
    private final BigDecimal minPercentDeviation;

    public AnomalyDetectionService(CostAnomalyRepository anomalyRepository, BillingRecordRepository recordRepository,
                                   NotificationService notificationService, TenantService tenantService,
                                   @Value("${app.anomaly.lookback-days:14}") int lookbackDays,
                                   @Value("${app.anomaly.sigma-threshold:2.5}") String sigmaThreshold,
                                   @Value("${app.anomaly.min-absolute-deviation:10}") String minAbsoluteDeviation,
                                   @Value("${app.anomaly.min-percent-deviation:40}") String minPercentDeviation) {
        this.anomalyRepository = anomalyRepository;
        this.recordRepository = recordRepository;
        this.notificationService = notificationService;
        this.tenantService = tenantService;
        this.lookbackDays = lookbackDays;
        this.sigmaThreshold = new BigDecimal(sigmaThreshold);
        this.minAbsoluteDeviation = new BigDecimal(minAbsoluteDeviation);
        this.minPercentDeviation = new BigDecimal(minPercentDeviation);
    }

    @Transactional
    public List<AnomalyDtos.AnomalyDto> detect(UUID requestedOrgId, LocalDate from, LocalDate to) {
        UUID orgId = tenantService.resolve(requestedOrgId);
        LocalDate end = to == null ? LocalDate.now().minusDays(1) : to;
        LocalDate start = from == null ? end.minusDays(29) : from;
        if (start.isAfter(end)) throw new ApiException("Invalid date range", HttpStatus.BAD_REQUEST);
        LocalDate historyStart = start.minusDays(lookbackDays);
        List<BillingRecord> records = recordRepository.findByOrganizationIdAndBillingDateBetween(
                orgId, historyStart, end);

        Map<String, Map<LocalDate, BigDecimal>> series = new LinkedHashMap<>();
        for (BillingRecord record : records) {
            BigDecimal amount = record.amountUsd == null ? BigDecimal.ZERO : record.amountUsd;
            for (String dimension : List.of("OVERALL", "PROVIDER", "SERVICE", "REGION", "PROJECT")) {
                String key = dimension.equals("OVERALL") ? "ALL" : keyFor(record, dimension);
                if (key == null) continue;
                series.computeIfAbsent(dimension + "|" + key, k -> new HashMap<>())
                        .merge(record.billingDate, amount, BigDecimal::add);
            }
        }

        List<CostAnomaly> created = new ArrayList<>();
        for (Map.Entry<String, Map<LocalDate, BigDecimal>> entry : series.entrySet()) {
            String[] parts = entry.getKey().split("\\|", 2);
            String dimension = parts[0];
            String key = parts[1];
            for (LocalDate date = start; !date.isAfter(end); date = date.plusDays(1)) {
                BigDecimal actual = entry.getValue().getOrDefault(date, BigDecimal.ZERO);
                if (actual.signum() == 0) continue;
                List<BigDecimal> baseline = new ArrayList<>();
                for (int i = 1; i <= lookbackDays; i++) {
                    baseline.add(entry.getValue().getOrDefault(date.minusDays(i), BigDecimal.ZERO));
                }
                BigDecimal mean = baseline.stream().reduce(BigDecimal.ZERO, BigDecimal::add)
                        .divide(BigDecimal.valueOf(baseline.size()), 4, RoundingMode.HALF_UP);
                double[] values = baseline.stream().mapToDouble(BigDecimal::doubleValue).toArray();
                double variance = Arrays.stream(values).map(v -> (v - mean.doubleValue()) * (v - mean.doubleValue()))
                        .average().orElse(0.0);
                BigDecimal stdDev = BigDecimal.valueOf(Math.sqrt(variance));
                BigDecimal threshold = mean.add(stdDev.multiply(sigmaThreshold));
                if (actual.compareTo(threshold) <= 0) continue;
                BigDecimal absoluteDeviation = actual.subtract(mean);
                if (absoluteDeviation.compareTo(minAbsoluteDeviation) < 0) continue;
                BigDecimal percentDeviation = mean.signum() == 0 ? BigDecimal.valueOf(100)
                        : absoluteDeviation.multiply(BigDecimal.valueOf(100)).divide(mean, 2, RoundingMode.HALF_UP);
                if (percentDeviation.compareTo(minPercentDeviation) < 0) continue;

                String fingerprint = orgId + "|" + date + "|" + dimension + "|" + key;
                if (anomalyRepository.findByOrganizationIdAndFingerprint(orgId, fingerprint).isPresent()) continue;
                AnomalySeverity severity = severity(percentDeviation);
                CostAnomaly anomaly = new CostAnomaly();
                anomaly.organizationId = orgId;
                anomaly.detectionDate = date;
                anomaly.scopeType = dimension;
                anomaly.scopeKey = key;
                anomaly.provider = dimension.equals("PROVIDER") ? key : null;
                anomaly.serviceName = dimension.equals("SERVICE") ? key : null;
                anomaly.region = dimension.equals("REGION") ? key : null;
                anomaly.projectId = dimension.equals("PROJECT") && isUuid(key) ? UUID.fromString(key) : null;
                anomaly.expectedAmount = mean.setScale(4, RoundingMode.HALF_UP);
                anomaly.actualAmount = actual.setScale(4, RoundingMode.HALF_UP);
                anomaly.deviationPct = percentDeviation;
                anomaly.severity = severity;
                anomaly.method = "rolling_mean_sigma";
                anomaly.fingerprint = fingerprint;
                anomaly.explanation = explain(date, dimension, key, mean, stdDev, actual,
                        absoluteDeviation, percentDeviation);
                anomaly.status = "OPEN";
                anomaly = anomalyRepository.save(anomaly);
                notificationService.create(orgId, null, NotificationType.COST_ANOMALY,
                        "Cost anomaly detected: " + dimension.toLowerCase() + " " + key,
                        anomaly.explanation, severity.name(), "{\"anomalyId\":\"" + anomaly.id + "\"}");
                created.add(anomaly);
            }
        }
        return created.stream().map(this::toDto).toList();
    }

    public PageResponse<AnomalyDtos.AnomalyDto> list(UUID requestedOrgId, Pageable pageable) {
        UUID orgId = tenantService.resolve(requestedOrgId);
        return PageResponse.of(anomalyRepository.findByOrganizationIdOrderByDetectionDateDesc(orgId, pageable)
                .map(this::toDto));
    }

    @Transactional
    public AnomalyDtos.AnomalyDto investigate(UUID requestedOrgId, UUID anomalyId, AnomalyDtos.InvestigationRequest request) {
        UUID orgId = tenantService.resolve(requestedOrgId);
        CostAnomaly anomaly = anomalyRepository.findById(anomalyId)
                .orElseThrow(() -> new ApiException("Anomaly not found", HttpStatus.NOT_FOUND));
        require(anomaly.organizationId.equals(orgId), "Anomaly is outside your organization");
        if (request.notes() != null) anomaly.investigationNotes = request.notes();
        anomaly.status = request.status() == null ? "INVESTIGATING" : request.status().toUpperCase();
        anomaly.investigatedBy = CurrentUser.userId();
        anomaly.investigatedAt = Instant.now();
        anomalyRepository.save(anomaly);
        return toDto(anomaly);
    }

    private String explain(LocalDate date, String dimension, String key, BigDecimal mean, BigDecimal stdDev,
                           BigDecimal actual, BigDecimal absoluteDeviation, BigDecimal percentDeviation) {
        return "On " + date + ", " + dimension.toLowerCase() + " '" + key + "' cost " + actual.setScale(2, RoundingMode.HALF_UP)
                + " USD versus a " + lookbackDays + "-day rolling mean of " + mean.setScale(2, RoundingMode.HALF_UP)
                + " USD (standard deviation " + stdDev.setScale(2, RoundingMode.HALF_UP) + " USD). The absolute deviation was "
                + absoluteDeviation.setScale(2, RoundingMode.HALF_UP) + " USD (" + percentDeviation + "%). The rolling-mean sigma rule "
                + "(threshold " + sigmaThreshold + " sigma and minimum " + minPercentDeviation + "% deviation) "
                + "flagged this as a statistical spending deviation. This is not a confirmed security incident; "
                + "review the underlying billing records before taking action.";
    }

    private String keyFor(BillingRecord record, String dimension) {
        return switch (dimension) {
            case "PROVIDER" -> record.provider;
            case "SERVICE" -> record.serviceName;
            case "REGION" -> record.region;
            case "PROJECT" -> record.projectId == null ? null : record.projectId.toString();
            default -> "ALL";
        };
    }

    private AnomalySeverity severity(BigDecimal pct) {
        if (pct.compareTo(BigDecimal.valueOf(200)) >= 0) return AnomalySeverity.CRITICAL;
        if (pct.compareTo(BigDecimal.valueOf(100)) >= 0) return AnomalySeverity.HIGH;
        if (pct.compareTo(BigDecimal.valueOf(50)) >= 0) return AnomalySeverity.MEDIUM;
        return AnomalySeverity.LOW;
    }

    private boolean isUuid(String value) {
        try { UUID.fromString(value); return true; } catch (Exception e) { return false; }
    }

    private AnomalyDtos.AnomalyDto toDto(CostAnomaly anomaly) {
        return new AnomalyDtos.AnomalyDto(anomaly.id, anomaly.detectionDate, anomaly.scopeType, anomaly.scopeKey,
                anomaly.provider, anomaly.serviceName, anomaly.region, anomaly.expectedAmount,
                anomaly.actualAmount, anomaly.deviationPct, anomaly.severity, anomaly.method,
                anomaly.explanation, anomaly.status, anomaly.investigationNotes);
    }

    private void require(boolean condition, String message) {
        if (!condition) throw new ApiException(message, HttpStatus.BAD_REQUEST);
    }
}
