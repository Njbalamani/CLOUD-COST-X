package com.cloudcostx.budget.service;

import com.cloudcostx.budget.domain.ApprovalStatus;
import com.cloudcostx.budget.domain.Budget;
import com.cloudcostx.budget.domain.BudgetAlert;
import com.cloudcostx.budget.domain.BudgetScope;
import com.cloudcostx.budget.dto.BudgetDtos;
import com.cloudcostx.budget.repository.BudgetAlertRepository;
import com.cloudcostx.budget.repository.BudgetRepository;
import com.cloudcostx.common.audit.AuditService;
import com.cloudcostx.common.dto.PageResponse;
import com.cloudcostx.common.exception.ApiException;
import com.cloudcostx.ingestion.domain.BillingRecord;
import com.cloudcostx.ingestion.repository.BillingRecordRepository;
import com.cloudcostx.notification.domain.NotificationType;
import com.cloudcostx.notification.service.NotificationService;
import com.cloudcostx.security.CurrentUser;
import com.cloudcostx.security.TenantService;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class BudgetService {
    private final BudgetRepository budgetRepository;
    private final BudgetAlertRepository alertRepository;
    private final BillingRecordRepository recordRepository;
    private final NotificationService notificationService;
    private final TenantService tenantService;
    private final AuditService auditService;

    public BudgetService(BudgetRepository budgetRepository, BudgetAlertRepository alertRepository,
                         BillingRecordRepository recordRepository, NotificationService notificationService,
                         TenantService tenantService, AuditService auditService) {
        this.budgetRepository = budgetRepository;
        this.alertRepository = alertRepository;
        this.recordRepository = recordRepository;
        this.notificationService = notificationService;
        this.tenantService = tenantService;
        this.auditService = auditService;
    }

    public List<BudgetDtos.BudgetDto> list(UUID requestedOrgId) {
        UUID orgId = tenantService.resolve(requestedOrgId);
        return budgetRepository.findByOrganizationId(orgId).stream().map(this::toDto).toList();
    }

    public BudgetDtos.BudgetDto get(UUID requestedOrgId, UUID budgetId) {
        return toDto(budget(requestedOrgId, budgetId));
    }

    @Transactional
    public BudgetDtos.BudgetDto create(UUID requestedOrgId, BudgetDtos.BudgetRequest request) {
        UUID orgId = tenantService.resolve(requestedOrgId);
        require(request.name() != null && !request.name().isBlank(), "Budget name is required");
        require(request.amount() != null && request.amount().signum() > 0, "Budget amount must be positive");
        require(request.periodStart() != null && request.periodEnd() != null
                && !request.periodStart().isAfter(request.periodEnd()), "Valid budget period is required");
        require(request.scope() != null && request.period() != null, "Scope and period are required");
        if (request.scope() == BudgetScope.DEPARTMENT) require(request.departmentId() != null, "Department is required");
        if (request.scope() == BudgetScope.PROJECT) require(request.projectId() != null, "Project is required");
        Budget budget = new Budget();
        budget.organizationId = orgId;
        budget.name = request.name();
        budget.scope = request.scope();
        budget.departmentId = request.departmentId();
        budget.projectId = request.projectId();
        budget.period = request.period();
        budget.amount = request.amount();
        budget.currency = request.currency() == null ? "USD" : request.currency().toUpperCase();
        budget.periodStart = request.periodStart();
        budget.periodEnd = request.periodEnd();
        budget.thresholds = request.thresholds() == null ? "50,75,90,100" : request.thresholds();
        budget.notes = request.notes();
        budget.approvalStatus = ApprovalStatus.DRAFT;
        budget = budgetRepository.save(budget);
        auditService.log("BUDGET_CREATED", "BUDGET", budget.id.toString(), budget.name);
        return toDto(budget);
    }

    @Transactional
    public BudgetDtos.BudgetDto submit(UUID requestedOrgId, UUID budgetId) {
        Budget budget = budget(requestedOrgId, budgetId);
        require(budget.approvalStatus == ApprovalStatus.DRAFT || budget.approvalStatus == ApprovalStatus.REJECTED,
                "Only draft or rejected budgets can be submitted");
        budget.approvalStatus = ApprovalStatus.PENDING;
        budgetRepository.save(budget);
        auditService.log("BUDGET_SUBMITTED", "BUDGET", budget.id.toString(), budget.name);
        return toDto(budget);
    }

    @Transactional
    public BudgetDtos.BudgetDto decide(UUID requestedOrgId, UUID budgetId, BudgetDtos.ApprovalRequest request) {
        Budget budget = budget(requestedOrgId, budgetId);
        require(budget.approvalStatus == ApprovalStatus.PENDING, "Budget is not pending approval");
        String decision = request.decision() == null ? "" : request.decision().toUpperCase();
        if (decision.equals("APPROVE")) {
            budget.approvalStatus = ApprovalStatus.APPROVED;
            budget.approvedBy = CurrentUser.userId();
        } else if (decision.equals("REJECT")) {
            budget.approvalStatus = ApprovalStatus.REJECTED;
        } else {
            throw new ApiException("Decision must be APPROVE or REJECT", HttpStatus.BAD_REQUEST);
        }
        budget.notes = request.notes() == null ? budget.notes : request.notes();
        budgetRepository.save(budget);
        auditService.log("BUDGET_" + decision + "ED", "BUDGET", budget.id.toString(), budget.name);
        return toDto(budget);
    }

    public BudgetDtos.ConsumptionDto consumption(UUID requestedOrgId, UUID budgetId) {
        Budget budget = budget(requestedOrgId, budgetId);
        BigDecimal consumed = consumed(budget);
        BigDecimal budgetAmount = budget.amount;
        BigDecimal remaining = budgetAmount.subtract(consumed);
        BigDecimal utilization = budgetAmount.signum() == 0 ? BigDecimal.ZERO
                : consumed.multiply(BigDecimal.valueOf(100)).divide(budgetAmount, 2, RoundingMode.HALF_UP);
        String status = utilization.compareTo(BigDecimal.valueOf(100)) >= 0 ? "OVER_BUDGET"
                : utilization.compareTo(BigDecimal.valueOf(90)) >= 0 ? "CRITICAL"
                : utilization.compareTo(BigDecimal.valueOf(75)) >= 0 ? "WARNING" : "ON_TRACK";
        return new BudgetDtos.ConsumptionDto(budget.id, budgetAmount.setScale(2, RoundingMode.HALF_UP),
                consumed.setScale(2, RoundingMode.HALF_UP), remaining.setScale(2, RoundingMode.HALF_UP),
                utilization, remaining.setScale(2, RoundingMode.HALF_UP), status);
    }

    @Transactional
    public int checkAlerts(UUID requestedOrgId) {
        return evaluateAlerts(tenantService.resolve(requestedOrgId));
    }

    @Transactional
    public int checkAlertsForOrganization(UUID orgId) {
        return evaluateAlerts(orgId);
    }

    private int evaluateAlerts(UUID orgId) {
        int created = 0;
        for (Budget budget : budgetRepository.findByOrganizationId(orgId)) {
            if (!budget.active || budget.approvalStatus != ApprovalStatus.APPROVED) continue;
            BigDecimal consumed = consumed(budget);
            BigDecimal utilization = budget.amount.signum() == 0 ? BigDecimal.ZERO
                    : consumed.multiply(BigDecimal.valueOf(100)).divide(budget.amount, 2, RoundingMode.HALF_UP);
            for (String thresholdText : budget.thresholds.split(",")) {
                try {
                    BigDecimal threshold = new BigDecimal(thresholdText.trim());
                    if (utilization.compareTo(threshold) < 0) continue;
                    if (alertRepository.existsByBudgetIdAndThresholdPct(budget.id, threshold)) continue;
                    BudgetAlert alert = new BudgetAlert();
                    alert.budget = budget;
                    alert.organizationId = orgId;
                    alert.thresholdPct = threshold;
                    alert.consumedAmount = consumed;
                    alert.message = "Budget '" + budget.name + "' reached " + threshold + "% of its limit";
                    alert.triggeredAt = Instant.now();
                    alertRepository.save(alert);
                    notificationService.create(orgId, null, NotificationType.BUDGET_THRESHOLD,
                            "Budget threshold reached", alert.message,
                            threshold.compareTo(BigDecimal.valueOf(90)) >= 0 ? "CRITICAL" : "WARNING",
                            "{\"budgetId\":\"" + budget.id + "\",\"threshold\":" + threshold + "}");
                    created++;
                } catch (NumberFormatException ignored) {
                    // Invalid configured thresholds are ignored rather than breaking detection.
                }
            }
        }
        return created;
    }

    public PageResponse<BudgetDtos.AlertDto> alerts(UUID requestedOrgId, Pageable pageable) {
        UUID orgId = tenantService.resolve(requestedOrgId);
        return PageResponse.of(alertRepository.findByOrganizationIdOrderByTriggeredAtDesc(orgId, pageable)
                .map(this::toDto));
    }

    @Transactional
    public void acknowledge(UUID requestedOrgId, UUID alertId) {
        UUID orgId = tenantService.resolve(requestedOrgId);
        BudgetAlert alert = alertRepository.findById(alertId)
                .orElseThrow(() -> new ApiException("Budget alert not found", HttpStatus.NOT_FOUND));
        require(alert.organizationId.equals(orgId), "Alert is outside your organization", HttpStatus.FORBIDDEN);
        alert.acknowledgedAt = Instant.now();
        alertRepository.save(alert);
    }

    private BigDecimal consumed(Budget budget) {
        List<BillingRecord> records = recordRepository.findByOrganizationIdAndBillingDateBetween(
                budget.organizationId, budget.periodStart, budget.periodEnd);
        return records.stream()
                .filter(r -> matchesScope(r, budget))
                .map(r -> r.amountUsd == null ? BigDecimal.ZERO : r.amountUsd)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private boolean matchesScope(BillingRecord record, Budget budget) {
        return switch (budget.scope) {
            case ORGANIZATION -> true;
            case DEPARTMENT -> budget.departmentId != null && budget.departmentId.equals(record.departmentId);
            case PROJECT -> budget.projectId != null && budget.projectId.equals(record.projectId);
        };
    }

    private Budget budget(UUID requestedOrgId, UUID budgetId) {
        UUID orgId = tenantService.resolve(requestedOrgId);
        Budget budget = budgetRepository.findById(budgetId)
                .orElseThrow(() -> new ApiException("Budget not found", HttpStatus.NOT_FOUND));
        require(budget.organizationId.equals(orgId), "Budget is outside your organization", HttpStatus.FORBIDDEN);
        return budget;
    }

    private BudgetDtos.BudgetDto toDto(Budget budget) {
        return new BudgetDtos.BudgetDto(budget.id, budget.name, budget.scope, budget.departmentId,
                budget.projectId, budget.period, budget.amount, budget.currency, budget.periodStart,
                budget.periodEnd, budget.thresholds, budget.approvalStatus, budget.active);
    }

    private BudgetDtos.AlertDto toDto(BudgetAlert alert) {
        return new BudgetDtos.AlertDto(alert.id, alert.budget.id, alert.budget.name, alert.thresholdPct,
                alert.consumedAmount, alert.triggeredAt, alert.acknowledgedAt, alert.message);
    }

    private void require(boolean condition, String message) {
        if (!condition) throw new ApiException(message, HttpStatus.BAD_REQUEST);
    }

    private void require(boolean condition, String message, HttpStatus status) {
        if (!condition) throw new ApiException(message, status);
    }
}
