package com.cloudcostx.allocation.controller;

import com.cloudcostx.allocation.dto.AllocationDtos;
import com.cloudcostx.allocation.service.AllocationService;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/v1/allocations")
public class AllocationController {
    private final AllocationService service;

    public AllocationController(AllocationService service) {
        this.service = service;
    }

    @GetMapping("/rules")
    @PreAuthorize("hasAuthority('ALLOCATION_READ')")
    public List<AllocationDtos.RuleDto> listRules(
            @RequestHeader(value = "X-Organization-Id", required = false) UUID orgId) {
        return service.listRules(orgId);
    }

    @PostMapping("/rules")
    @PreAuthorize("hasAuthority('ALLOCATION_WRITE')")
    public AllocationDtos.RuleDto createRule(
            @RequestHeader(value = "X-Organization-Id", required = false) UUID orgId,
            @Valid @RequestBody AllocationDtos.RuleRequest request) {
        return service.createRule(orgId, request);
    }

    @PutMapping("/rules/{ruleId}")
    @PreAuthorize("hasAuthority('ALLOCATION_WRITE')")
    public AllocationDtos.RuleDto updateRule(
            @RequestHeader(value = "X-Organization-Id", required = false) UUID orgId,
            @PathVariable UUID ruleId,
            @Valid @RequestBody AllocationDtos.RuleRequest request) {
        return service.updateRule(orgId, ruleId, request);
    }

    @DeleteMapping("/rules/{ruleId}")
    @PreAuthorize("hasAuthority('ALLOCATION_WRITE')")
    public void deleteRule(
            @RequestHeader(value = "X-Organization-Id", required = false) UUID orgId,
            @PathVariable UUID ruleId) {
        service.deleteRule(orgId, ruleId);
    }

    @PostMapping("/apply")
    @PreAuthorize("hasAuthority('ALLOCATION_WRITE')")
    public AllocationDtos.ApplyResult apply(
            @RequestHeader(value = "X-Organization-Id", required = false) UUID orgId,
            @RequestBody(required = false) AllocationDtos.ApplyRequest request) {
        return service.apply(orgId, request);
    }

    @GetMapping
    @PreAuthorize("hasAuthority('ALLOCATION_READ')")
    public List<AllocationDtos.AllocationDto> list(
            @RequestHeader(value = "X-Organization-Id", required = false) UUID orgId,
            @RequestParam(required = false) UUID projectId,
            @RequestParam(required = false) UUID departmentId,
            @RequestParam(required = false) UUID costCenterId) {
        return service.listAllocations(orgId, projectId, departmentId, costCenterId);
    }

    @GetMapping("/tag-breakdown")
    @PreAuthorize("hasAuthority('ALLOCATION_READ')")
    public AllocationDtos.TagBreakdown tagBreakdown(
            @RequestHeader(value = "X-Organization-Id", required = false) UUID orgId,
            @RequestParam(defaultValue = "environment") String tagKey,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return service.tagBreakdown(orgId, tagKey, from, to);
    }

    @GetMapping("/summary")
    @PreAuthorize("hasAuthority('ALLOCATION_READ')")
    public AllocationDtos.AllocationSummary summary(
            @RequestHeader(value = "X-Organization-Id", required = false) UUID orgId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return service.summary(orgId, from, to);
    }
}
