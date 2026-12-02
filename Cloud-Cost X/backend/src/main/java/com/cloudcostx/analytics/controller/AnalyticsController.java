package com.cloudcostx.analytics.controller;

import com.cloudcostx.analytics.dto.AnalyticsDtos;
import com.cloudcostx.analytics.service.AnalyticsService;
import com.cloudcostx.common.dto.PageResponse;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/v1/analytics")
public class AnalyticsController {
    private final AnalyticsService service;

    public AnalyticsController(AnalyticsService service) {
        this.service = service;
    }

    @GetMapping("/summary")
    @PreAuthorize("hasAuthority('COST_READ')")
    public AnalyticsDtos.Summary summary(
            @RequestHeader(value = "X-Organization-Id", required = false) UUID orgId,
            @RequestParam(required = false) LocalDate from, @RequestParam(required = false) LocalDate to,
            @RequestParam(required = false) String provider, @RequestParam(required = false) String region,
            @RequestParam(required = false) String serviceName, @RequestParam(required = false) UUID projectId,
            @RequestParam(required = false) UUID departmentId, @RequestParam(required = false) UUID costCenterId) {
        return service.summary(orgId, from, to, provider, region, serviceName, projectId, departmentId, costCenterId);
    }

    @GetMapping("/breakdown/{dimension}")
    @PreAuthorize("hasAuthority('COST_READ')")
    public List<AnalyticsDtos.BreakdownItem> breakdown(
            @RequestHeader(value = "X-Organization-Id", required = false) UUID orgId,
            @PathVariable String dimension,
            @RequestParam(required = false) LocalDate from, @RequestParam(required = false) LocalDate to,
            @RequestParam(required = false) String provider, @RequestParam(required = false) String region,
            @RequestParam(required = false) String serviceName, @RequestParam(required = false) UUID projectId,
            @RequestParam(required = false) UUID departmentId, @RequestParam(required = false) UUID costCenterId) {
        return service.breakdown(orgId, dimension, from, to, provider, region, serviceName,
                projectId, departmentId, costCenterId);
    }

    @GetMapping("/daily")
    @PreAuthorize("hasAuthority('COST_READ')")
    public List<AnalyticsDtos.DailyPoint> daily(
            @RequestHeader(value = "X-Organization-Id", required = false) UUID orgId,
            @RequestParam(required = false) LocalDate from, @RequestParam(required = false) LocalDate to,
            @RequestParam(required = false) String provider, @RequestParam(required = false) String region,
            @RequestParam(required = false) String serviceName, @RequestParam(required = false) UUID projectId,
            @RequestParam(required = false) UUID departmentId, @RequestParam(required = false) UUID costCenterId) {
        return service.daily(orgId, from, to, provider, region, serviceName, projectId, departmentId, costCenterId);
    }

    @GetMapping("/records")
    @PreAuthorize("hasAuthority('COST_READ')")
    public PageResponse<AnalyticsDtos.CostRecordDto> records(
            @RequestHeader(value = "X-Organization-Id", required = false) UUID orgId,
            @RequestParam(required = false) LocalDate from, @RequestParam(required = false) LocalDate to,
            @RequestParam(required = false) String provider, @RequestParam(required = false) String region,
            @RequestParam(required = false) String serviceName, @RequestParam(required = false) UUID projectId,
            @RequestParam(required = false) UUID departmentId, @RequestParam(required = false) UUID costCenterId,
            @PageableDefault(size = 50) Pageable pageable) {
        return service.records(orgId, from, to, provider, region, serviceName, projectId,
                departmentId, costCenterId, pageable);
    }
}
