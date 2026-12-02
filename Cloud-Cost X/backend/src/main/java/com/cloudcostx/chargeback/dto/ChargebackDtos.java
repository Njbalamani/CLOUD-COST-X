package com.cloudcostx.chargeback.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public final class ChargebackDtos {
    private ChargebackDtos() {}

    public record GenerateRequest(String title, String dimension, LocalDate from, LocalDate to, String notes) {}

    public record SummaryItem(String key, String label, BigDecimal amount, BigDecimal percentage, long recordCount) {}

    public record SummaryDto(String dimension, LocalDate from, LocalDate to, BigDecimal totalAmount,
                             BigDecimal unallocatedAmount, List<SummaryItem> items) {}

    public record StatementDto(UUID id, String title, String dimension, LocalDate periodStart,
                               LocalDate periodEnd, String status, BigDecimal totalAmount, String currency,
                               String notes, Instant generatedAt, Instant issuedAt) {}
}
