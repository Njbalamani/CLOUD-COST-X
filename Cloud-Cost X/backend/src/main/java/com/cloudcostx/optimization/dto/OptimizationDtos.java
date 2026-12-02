package com.cloudcostx.optimization.dto;

import com.cloudcostx.optimization.domain.RecommendationStatus;
import com.cloudcostx.optimization.domain.RecommendationType;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public final class OptimizationDtos {
    private OptimizationDtos() {}

    public record GenerateRequest(LocalDate from, LocalDate to) {}

    public record RecommendationDto(UUID id, String resourceId, String resourceName, String provider,
                                    RecommendationType type, String reason, BigDecimal estimatedSavings,
                                    String currency, String calculationAssumptions, String confidence,
                                    String recommendedAction, RecommendationStatus status, String evidence) {}

    public record ApprovalRequest(String decision, String notes) {}
}
