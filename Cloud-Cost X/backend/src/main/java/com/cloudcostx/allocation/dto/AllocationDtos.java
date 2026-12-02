package com.cloudcostx.allocation.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public final class AllocationDtos {
    private AllocationDtos() {}

    public record RuleRequest(String name, String description, String tagKey, String tagValue,
                              String provider, String serviceName, UUID targetProjectId,
                              UUID targetDepartmentId, UUID targetCostCenterId, Integer priority,
                              Boolean active) {}

    public record RuleDto(UUID id, String name, String description, String tagKey, String tagValue,
                          String provider, String serviceName, UUID targetProjectId,
                          UUID targetDepartmentId, UUID targetCostCenterId, int priority, boolean active,
                          Instant createdAt) {}

    public record ApplyRequest(LocalDate from, LocalDate to, Boolean overwrite) {}

    public record ApplyResult(int scanned, int matched, int skipped, int rulesEvaluated,
                              BigDecimal allocatedAmount) {}

    public record AllocationDto(UUID id, UUID billingRecordId, UUID projectId, UUID departmentId,
                                UUID costCenterId, BigDecimal percentage, BigDecimal allocatedAmount,
                                Instant createdAt) {}

    public record TagBreakdownItem(String tagValue, BigDecimal amount, long recordCount) {}

    public record TagBreakdown(String tagKey, LocalDate from, LocalDate to, BigDecimal totalAmount,
                               BigDecimal untaggedAmount, List<TagBreakdownItem> items) {}

    public record AllocationSummary(LocalDate from, LocalDate to, BigDecimal totalAmount,
                                    BigDecimal allocatedAmount, BigDecimal unallocatedAmount,
                                    BigDecimal allocatedPct, long recordCount, long ruleCount) {}
}
