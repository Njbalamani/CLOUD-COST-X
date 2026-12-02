package com.cloudcostx.optimization.controller;

import com.cloudcostx.common.dto.PageResponse;
import com.cloudcostx.optimization.dto.OptimizationDtos;
import com.cloudcostx.optimization.service.OptimizationService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/v1/optimizations")
public class OptimizationController {
    private final OptimizationService service;

    public OptimizationController(OptimizationService service) {
        this.service = service;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('RECOMMENDATION_READ')")
    public PageResponse<OptimizationDtos.RecommendationDto> list(
            @RequestHeader(value = "X-Organization-Id", required = false) UUID orgId,
            @PageableDefault(size = 25) Pageable pageable) {
        return service.list(orgId, pageable);
    }

    @PostMapping("/generate")
    @PreAuthorize("hasAuthority('RECOMMENDATION_READ')")
    public List<OptimizationDtos.RecommendationDto> generate(
            @RequestHeader(value = "X-Organization-Id", required = false) UUID orgId,
            @RequestBody(required = false) OptimizationDtos.GenerateRequest request) {
        if (request == null) request = new OptimizationDtos.GenerateRequest(null, null);
        return service.generate(orgId, request.from(), request.to());
    }

    @PostMapping("/{recommendationId}/decision")
    @PreAuthorize("hasAuthority('RECOMMENDATION_APPROVE')")
    public OptimizationDtos.RecommendationDto approve(
            @RequestHeader(value = "X-Organization-Id", required = false) UUID orgId,
            @PathVariable UUID recommendationId,
            @Valid @RequestBody OptimizationDtos.ApprovalRequest request) {
        return service.approve(orgId, recommendationId, request);
    }
}
