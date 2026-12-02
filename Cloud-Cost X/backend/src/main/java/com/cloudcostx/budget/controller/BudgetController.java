package com.cloudcostx.budget.controller;

import com.cloudcostx.budget.dto.BudgetDtos;
import com.cloudcostx.budget.service.BudgetService;
import com.cloudcostx.common.dto.PageResponse;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/v1/budgets")
public class BudgetController {
    private final BudgetService service;

    public BudgetController(BudgetService service) {
        this.service = service;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('BUDGET_READ')")
    public List<BudgetDtos.BudgetDto> list(@RequestHeader(value = "X-Organization-Id", required = false) UUID orgId) {
        return service.list(orgId);
    }

    @GetMapping("/{budgetId}")
    @PreAuthorize("hasAuthority('BUDGET_READ')")
    public BudgetDtos.BudgetDto get(@RequestHeader(value = "X-Organization-Id", required = false) UUID orgId,
                                    @PathVariable UUID budgetId) {
        return service.get(orgId, budgetId);
    }

    @PostMapping
    @PreAuthorize("hasAuthority('BUDGET_WRITE')")
    public BudgetDtos.BudgetDto create(@RequestHeader(value = "X-Organization-Id", required = false) UUID orgId,
                                       @Valid @RequestBody BudgetDtos.BudgetRequest request) {
        return service.create(orgId, request);
    }

    @PostMapping("/{budgetId}/submit")
    @PreAuthorize("hasAuthority('BUDGET_WRITE')")
    public BudgetDtos.BudgetDto submit(@RequestHeader(value = "X-Organization-Id", required = false) UUID orgId,
                                       @PathVariable UUID budgetId) {
        return service.submit(orgId, budgetId);
    }

    @PostMapping("/{budgetId}/decision")
    @PreAuthorize("hasAuthority('BUDGET_APPROVE')")
    public BudgetDtos.BudgetDto decide(@RequestHeader(value = "X-Organization-Id", required = false) UUID orgId,
                                       @PathVariable UUID budgetId,
                                       @Valid @RequestBody BudgetDtos.ApprovalRequest request) {
        return service.decide(orgId, budgetId, request);
    }

    @GetMapping("/{budgetId}/consumption")
    @PreAuthorize("hasAuthority('BUDGET_READ')")
    public BudgetDtos.ConsumptionDto consumption(
            @RequestHeader(value = "X-Organization-Id", required = false) UUID orgId,
            @PathVariable UUID budgetId) {
        return service.consumption(orgId, budgetId);
    }

    @PostMapping("/check-alerts")
    @PreAuthorize("hasAuthority('BUDGET_WRITE')")
    public Map<String, Integer> checkAlerts(@RequestHeader(value = "X-Organization-Id", required = false) UUID orgId) {
        return Map.of("alertsCreated", service.checkAlerts(orgId));
    }

    @GetMapping("/alerts")
    @PreAuthorize("hasAuthority('BUDGET_READ')")
    public PageResponse<BudgetDtos.AlertDto> alerts(
            @RequestHeader(value = "X-Organization-Id", required = false) UUID orgId,
            @PageableDefault(size = 25) Pageable pageable) {
        return service.alerts(orgId, pageable);
    }

    @PostMapping("/alerts/{alertId}/acknowledge")
    @PreAuthorize("hasAuthority('BUDGET_WRITE')")
    public void acknowledge(@RequestHeader(value = "X-Organization-Id", required = false) UUID orgId,
                            @PathVariable UUID alertId) {
        service.acknowledge(orgId, alertId);
    }
}
