package com.cloudcostx.anomaly.dto;

import com.cloudcostx.anomaly.domain.AnomalySeverity;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public final class AnomalyDtos {
    private AnomalyDtos() {}

    public record DetectionRequest(LocalDate from, LocalDate to) {}

    public record AnomalyDto(UUID id, LocalDate detectionDate, String scopeType, String scopeKey,
                             String provider, String service, String region, BigDecimal expectedAmount,
                             BigDecimal actualAmount, BigDecimal deviationPct, AnomalySeverity severity,
                             String method, String explanation, String status, String investigationNotes) {}

    public record InvestigationRequest(String notes, String status) {}
}
