package com.cloudcostx.export.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public final class ExportDtos {
    private ExportDtos() {}

    public record DatasetDto(String name, String description, List<String> columns) {}

    public record ExportRequest(String dataset, String format, LocalDate from, LocalDate to, String provider) {}

    public record ExportDto(UUID id, String dataset, String format, String status, String fileName,
                            int rowCount, String parameters, Instant generatedAt) {}
}
