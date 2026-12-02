package com.cloudcostx.budget.dto;

import com.cloudcostx.budget.domain.ApprovalStatus;
import com.cloudcostx.budget.domain.BudgetPeriod;
import com.cloudcostx.budget.domain.BudgetScope;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public final class BudgetDtos {
    private BudgetDtos() {}

    public record BudgetRequest(String name, BudgetScope scope, UUID departmentId, UUID projectId,
                                BudgetPeriod period, BigDecimal amount, String currency, LocalDate periodStart,
                                LocalDate periodEnd, String thresholds, String notes) {}

    public record ApprovalRequest(String decision, String notes) {}

    public record BudgetDto(UUID id, String name, BudgetScope scope, UUID departmentId, UUID projectId,
                            BudgetPeriod period, BigDecimal amount, String currency, LocalDate periodStart,
                            LocalDate periodEnd, String thresholds, ApprovalStatus approvalStatus, boolean active) {}

    public record ConsumptionDto(UUID budgetId, BigDecimal budgetAmount, BigDecimal consumed, BigDecimal remaining,
                                  BigDecimal utilizationPct, BigDecimal variance, String status) {}

    public record AlertDto(UUID id, UUID budgetId, String budgetName, BigDecimal thresholdPct,
                           BigDecimal consumedAmount, Instant triggeredAt, Instant acknowledgedAt, String message) {}
}
