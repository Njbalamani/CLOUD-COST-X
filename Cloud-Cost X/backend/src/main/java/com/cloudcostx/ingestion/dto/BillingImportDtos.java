package com.cloudcostx.ingestion.dto;

import com.cloudcostx.ingestion.domain.ImportJobStatus;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public final class BillingImportDtos {
    private BillingImportDtos() {}

    public record ImportJobDto(UUID id, UUID cloudAccountId, String fileName, String source, String dataMode,
                               ImportJobStatus status, int totalRows, int importedRows, int duplicateRows,
                               int failedRows, Instant startedAt, Instant completedAt, String message,
                               int attempt, LocalDate dateFrom, LocalDate dateTo) {}
}
