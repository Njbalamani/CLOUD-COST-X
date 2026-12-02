package com.cloudcostx.schedule.dto;

import java.time.Instant;
import java.util.UUID;

public final class ScheduleDtos {
    private ScheduleDtos() {}

    public record ScheduleRequest(String name, String reportType, String format, String frequency,
                                  Integer dayOfWeek, Integer dayOfMonth, String recipients,
                                  String deliveryChannel, Boolean active) {}

    public record ScheduleDto(UUID id, String name, String reportType, String format, String frequency,
                              Integer dayOfWeek, Integer dayOfMonth, String recipients, String deliveryChannel,
                              boolean active, Instant nextRunAt, Instant lastRunAt, String lastStatus,
                              String lastMessage, UUID lastReportId, Instant createdAt) {}

    public record RunResult(UUID scheduleId, UUID reportId, String status, String message) {}
}
