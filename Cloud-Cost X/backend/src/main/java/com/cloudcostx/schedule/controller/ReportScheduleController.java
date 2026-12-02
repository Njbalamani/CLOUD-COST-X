package com.cloudcostx.schedule.controller;

import com.cloudcostx.schedule.dto.ScheduleDtos;
import com.cloudcostx.schedule.service.ReportScheduleService;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/v1/report-schedules")
public class ReportScheduleController {
    private final ReportScheduleService service;

    public ReportScheduleController(ReportScheduleService service) {
        this.service = service;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('REPORT_SCHEDULE_READ')")
    public List<ScheduleDtos.ScheduleDto> list(
            @RequestHeader(value = "X-Organization-Id", required = false) UUID orgId) {
        return service.list(orgId);
    }

    @PostMapping
    @PreAuthorize("hasAuthority('REPORT_SCHEDULE_WRITE')")
    public ScheduleDtos.ScheduleDto create(
            @RequestHeader(value = "X-Organization-Id", required = false) UUID orgId,
            @Valid @RequestBody ScheduleDtos.ScheduleRequest request) {
        return service.create(orgId, request);
    }

    @PutMapping("/{scheduleId}")
    @PreAuthorize("hasAuthority('REPORT_SCHEDULE_WRITE')")
    public ScheduleDtos.ScheduleDto update(
            @RequestHeader(value = "X-Organization-Id", required = false) UUID orgId,
            @PathVariable UUID scheduleId,
            @Valid @RequestBody ScheduleDtos.ScheduleRequest request) {
        return service.update(orgId, scheduleId, request);
    }

    @PatchMapping("/{scheduleId}/toggle")
    @PreAuthorize("hasAuthority('REPORT_SCHEDULE_WRITE')")
    public ScheduleDtos.ScheduleDto toggle(
            @RequestHeader(value = "X-Organization-Id", required = false) UUID orgId,
            @PathVariable UUID scheduleId) {
        return service.toggle(orgId, scheduleId);
    }

    @PostMapping("/{scheduleId}/run")
    @PreAuthorize("hasAuthority('REPORT_SCHEDULE_WRITE')")
    public ScheduleDtos.RunResult run(
            @RequestHeader(value = "X-Organization-Id", required = false) UUID orgId,
            @PathVariable UUID scheduleId) {
        return service.runNow(orgId, scheduleId);
    }

    @DeleteMapping("/{scheduleId}")
    @PreAuthorize("hasAuthority('REPORT_SCHEDULE_WRITE')")
    public void delete(
            @RequestHeader(value = "X-Organization-Id", required = false) UUID orgId,
            @PathVariable UUID scheduleId) {
        service.delete(orgId, scheduleId);
    }
}
