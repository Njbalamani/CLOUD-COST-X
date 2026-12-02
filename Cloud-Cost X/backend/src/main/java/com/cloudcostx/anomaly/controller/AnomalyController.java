package com.cloudcostx.anomaly.controller;

import com.cloudcostx.anomaly.dto.AnomalyDtos;
import com.cloudcostx.anomaly.service.AnomalyDetectionService;
import com.cloudcostx.common.dto.PageResponse;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/v1/anomalies")
public class AnomalyController {
    private final AnomalyDetectionService service;

    public AnomalyController(AnomalyDetectionService service) {
        this.service = service;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('ANOMALY_READ')")
    public PageResponse<AnomalyDtos.AnomalyDto> list(
            @RequestHeader(value = "X-Organization-Id", required = false) UUID orgId,
            @PageableDefault(size = 25) Pageable pageable) {
        return service.list(orgId, pageable);
    }

    @PostMapping("/detect")
    @PreAuthorize("hasAuthority('ANOMALY_WRITE')")
    public List<AnomalyDtos.AnomalyDto> detect(
            @RequestHeader(value = "X-Organization-Id", required = false) UUID orgId,
            @RequestBody(required = false) AnomalyDtos.DetectionRequest request) {
        if (request == null) request = new AnomalyDtos.DetectionRequest(null, null);
        return service.detect(orgId, request.from(), request.to());
    }

    @PatchMapping("/{anomalyId}/investigation")
    @PreAuthorize("hasAuthority('ANOMALY_WRITE')")
    public AnomalyDtos.AnomalyDto investigate(
            @RequestHeader(value = "X-Organization-Id", required = false) UUID orgId,
            @PathVariable UUID anomalyId,
            @Valid @RequestBody AnomalyDtos.InvestigationRequest request) {
        return service.investigate(orgId, anomalyId, request);
    }
}
