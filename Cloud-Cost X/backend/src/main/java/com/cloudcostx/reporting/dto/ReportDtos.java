package com.cloudcostx.reporting.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public final class ReportDtos {
    private ReportDtos() {}

    public record GenerateRequest(String reportType, LocalDate from, LocalDate to, String format) {}

    public record ReportDto(UUID id, String reportType, String title, LocalDate periodStart, LocalDate periodEnd,
                            String format, Instant generatedAt) {}
}
