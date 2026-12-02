package com.cloudcostx.allocation.service;

import com.cloudcostx.allocation.domain.AllocationRule;
import com.cloudcostx.allocation.dto.AllocationDtos;
import com.cloudcostx.allocation.repository.AllocationRuleRepository;
import com.cloudcostx.cloudaccount.domain.ProviderCode;
import com.cloudcostx.common.audit.AuditService;
import com.cloudcostx.common.exception.ApiException;
import com.cloudcostx.ingestion.domain.BillingRecord;
import com.cloudcostx.ingestion.domain.CostAllocation;
import com.cloudcostx.ingestion.repository.BillingRecordRepository;
import com.cloudcostx.ingestion.repository.CostAllocationRepository;
import com.cloudcostx.inventory.domain.CloudResource;
import com.cloudcostx.inventory.domain.ResourceTag;
import com.cloudcostx.inventory.repository.CloudResourceRepository;
import com.cloudcostx.security.CurrentUser;
import com.cloudcostx.security.TenantService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class AllocationService {
    private final AllocationRuleRepository ruleRepository;
    private final CostAllocationRepository allocationRepository;
    private final BillingRecordRepository recordRepository;
    private final CloudResourceRepository resourceRepository;
    private final TenantService tenantService;
    private final AuditService auditService;

    public AllocationService(AllocationRuleRepository ruleRepository, CostAllocationRepository allocationRepository,
                             BillingRecordRepository recordRepository, CloudResourceRepository resourceRepository,
                             TenantService tenantService, AuditService auditService) {
        this.ruleRepository = ruleRepository;
        this.allocationRepository = allocationRepository;
        this.recordRepository = recordRepository;
        this.resourceRepository = resourceRepository;
        this.tenantService = tenantService;
        this.auditService = auditService;
    }

    public List<AllocationDtos.RuleDto> listRules(UUID requestedOrgId) {
        UUID orgId = tenantService.resolve(requestedOrgId);
        return ruleRepository.findByOrganizationIdOrderByPriorityAscNameAsc(orgId).stream().map(this::toRuleDto).toList();
    }

    @Transactional
    public AllocationDtos.RuleDto createRule(UUID requestedOrgId, AllocationDtos.RuleRequest request) {
        UUID orgId = tenantService.resolve(requestedOrgId);
        validateRule(request);
        AllocationRule rule = new AllocationRule();
        rule.organizationId = orgId;
        applyRule(rule, request);
        rule = ruleRepository.save(rule);
        auditService.log("ALLOCATION_RULE_CREATED", "ALLOCATION_RULE", rule.id.toString(), rule.name);
        return toRuleDto(rule);
    }

    @Transactional
    public AllocationDtos.RuleDto updateRule(UUID requestedOrgId, UUID ruleId, AllocationDtos.RuleRequest request) {
        UUID orgId = tenantService.resolve(requestedOrgId);
        validateRule(request);
        AllocationRule rule = rule(orgId, ruleId);
        applyRule(rule, request);
        rule = ruleRepository.save(rule);
        auditService.log("ALLOCATION_RULE_UPDATED", "ALLOCATION_RULE", rule.id.toString(), rule.name);
        return toRuleDto(rule);
    }

    @Transactional
    public void deleteRule(UUID requestedOrgId, UUID ruleId) {
        UUID orgId = tenantService.resolve(requestedOrgId);
        AllocationRule rule = rule(orgId, ruleId);
        ruleRepository.delete(rule);
        auditService.log("ALLOCATION_RULE_DELETED", "ALLOCATION_RULE", rule.id.toString(), rule.name);
    }

    @Transactional
    public AllocationDtos.ApplyResult apply(UUID requestedOrgId, AllocationDtos.ApplyRequest request) {
        UUID orgId = tenantService.resolve(requestedOrgId);
        boolean overwrite = request != null && Boolean.TRUE.equals(request.overwrite());
        LocalDate[] range = range(request == null ? null : request.from(), request == null ? null : request.to());
        List<BillingRecord> records = recordRepository.findByOrganizationIdAndBillingDateBetween(orgId, range[0], range[1]);
        List<AllocationRule> rules = ruleRepository.findByOrganizationIdAndActiveTrueOrderByPriorityAscNameAsc(orgId);
        Map<String, CloudResource> resources = resourceIndex(orgId);

        int scanned = 0;
        int matched = 0;
        int skipped = 0;
        BigDecimal allocated = BigDecimal.ZERO;
        UUID userId = CurrentUser.userId();

        for (BillingRecord record : records) {
            scanned++;
            boolean alreadyAssigned = record.projectId != null || record.departmentId != null || record.costCenterId != null;
            if (alreadyAssigned && !overwrite) {
                skipped++;
                continue;
            }
            AllocationRule match = null;
            for (AllocationRule rule : rules) {
                if (matches(rule, record, resources)) {
                    match = rule;
                    break;
                }
            }
            if (match == null) continue;

            if (match.targetProjectId != null) record.projectId = match.targetProjectId;
            if (match.targetDepartmentId != null) record.departmentId = match.targetDepartmentId;
            if (match.targetCostCenterId != null) record.costCenterId = match.targetCostCenterId;
            recordRepository.save(record);

            BigDecimal amount = n(record.amountUsd != null ? record.amountUsd : record.amount);
            CostAllocation allocation = allocationRepository
                    .findFirstByOrganizationIdAndBillingRecordId(orgId, record.id)
                    .orElseGet(CostAllocation::new);
            allocation.organizationId = orgId;
            allocation.billingRecordId = record.id;
            allocation.projectId = record.projectId;
            allocation.departmentId = record.departmentId;
            allocation.costCenterId = record.costCenterId;
            allocation.percentage = BigDecimal.ONE;
            allocation.allocatedAmount = amount;
            allocation.allocatedBy = userId;
            allocationRepository.save(allocation);

            allocated = allocated.add(amount);
            matched++;
        }

        BigDecimal applied = allocated.setScale(2, RoundingMode.HALF_UP);
        auditService.log("ALLOCATION_RULES_APPLIED", "ALLOCATION", null,
                "matched=" + matched + ";skipped=" + skipped + ";scanned=" + scanned + ";amount=" + applied);
        return new AllocationDtos.ApplyResult(scanned, matched, skipped, rules.size(), applied);
    }

    public List<AllocationDtos.AllocationDto> listAllocations(UUID requestedOrgId, UUID projectId,
                                                              UUID departmentId, UUID costCenterId) {
        UUID orgId = tenantService.resolve(requestedOrgId);
        return allocationRepository.findByOrganizationIdOrderByCreatedAtDesc(orgId).stream()
                .filter(a -> projectId == null || projectId.equals(a.projectId))
                .filter(a -> departmentId == null || departmentId.equals(a.departmentId))
                .filter(a -> costCenterId == null || costCenterId.equals(a.costCenterId))
                .map(a -> new AllocationDtos.AllocationDto(a.id, a.billingRecordId, a.projectId, a.departmentId,
                        a.costCenterId, a.percentage, a.allocatedAmount, a.createdAt))
                .toList();
    }

    public AllocationDtos.TagBreakdown tagBreakdown(UUID requestedOrgId, String tagKey, LocalDate from, LocalDate to) {
        UUID orgId = tenantService.resolve(requestedOrgId);
        if (tagKey == null || tagKey.isBlank()) {
            throw new ApiException("tagKey is required", HttpStatus.BAD_REQUEST);
        }
        LocalDate[] range = range(from, to);
        List<BillingRecord> records = recordRepository.findByOrganizationIdAndBillingDateBetween(orgId, range[0], range[1]);
        Map<String, CloudResource> resources = resourceIndex(orgId);

        Map<String, BigDecimal> amounts = new LinkedHashMap<>();
        Map<String, Long> counts = new LinkedHashMap<>();
        BigDecimal total = BigDecimal.ZERO;
        BigDecimal untagged = BigDecimal.ZERO;

        for (BillingRecord record : records) {
            BigDecimal amount = n(record.amountUsd != null ? record.amountUsd : record.amount);
            total = total.add(amount);
            String value = tagValue(resources.get(resourceKey(record.provider, record.resourceId)), tagKey);
            if (value == null) {
                untagged = untagged.add(amount);
                value = "UNTAGGED";
            }
            amounts.merge(value, amount, BigDecimal::add);
            counts.merge(value, 1L, Long::sum);
        }

        List<AllocationDtos.TagBreakdownItem> items = amounts.entrySet().stream()
                .sorted((a, b) -> b.getValue().compareTo(a.getValue()))
                .map(e -> new AllocationDtos.TagBreakdownItem(e.getKey(),
                        e.getValue().setScale(2, RoundingMode.HALF_UP), counts.getOrDefault(e.getKey(), 0L)))
                .toList();
        return new AllocationDtos.TagBreakdown(tagKey, range[0], range[1],
                total.setScale(2, RoundingMode.HALF_UP), untagged.setScale(2, RoundingMode.HALF_UP), items);
    }

    public AllocationDtos.AllocationSummary summary(UUID requestedOrgId, LocalDate from, LocalDate to) {
        UUID orgId = tenantService.resolve(requestedOrgId);
        LocalDate[] range = range(from, to);
        List<BillingRecord> records = recordRepository.findByOrganizationIdAndBillingDateBetween(orgId, range[0], range[1]);
        BigDecimal total = BigDecimal.ZERO;
        BigDecimal allocated = BigDecimal.ZERO;
        for (BillingRecord record : records) {
            BigDecimal amount = n(record.amountUsd != null ? record.amountUsd : record.amount);
            total = total.add(amount);
            if (record.projectId != null || record.departmentId != null || record.costCenterId != null) {
                allocated = allocated.add(amount);
            }
        }
        BigDecimal unallocated = total.subtract(allocated);
        BigDecimal pct = total.signum() == 0 ? BigDecimal.ZERO
                : allocated.multiply(BigDecimal.valueOf(100)).divide(total, 1, RoundingMode.HALF_UP);
        long ruleCount = ruleRepository.countByOrganizationIdAndActiveTrue(orgId);
        return new AllocationDtos.AllocationSummary(range[0], range[1],
                total.setScale(2, RoundingMode.HALF_UP), allocated.setScale(2, RoundingMode.HALF_UP),
                unallocated.setScale(2, RoundingMode.HALF_UP), pct, records.size(), ruleCount);
    }

    private void validateRule(AllocationDtos.RuleRequest request) {
        require(request != null, "Rule payload is required");
        require(request.name() != null && !request.name().isBlank(), "Rule name is required");
        boolean hasTag = request.tagKey() != null && !request.tagKey().isBlank();
        boolean hasProvider = request.provider() != null && !request.provider().isBlank();
        boolean hasService = request.serviceName() != null && !request.serviceName().isBlank();
        require(hasTag || hasProvider || hasService, "A tag, provider or service match is required");
        if (request.tagValue() != null && !request.tagValue().isBlank() && !hasTag) {
            require(false, "tagKey is required when tagValue is provided");
        }
        require(request.targetProjectId() != null || request.targetDepartmentId() != null
                || request.targetCostCenterId() != null, "At least one allocation target is required");
        if (hasProvider) normalizeProvider(request.provider());
        if (request.priority() != null && request.priority() < 0) {
            throw new ApiException("Priority must be zero or greater", HttpStatus.BAD_REQUEST);
        }
    }

    private void applyRule(AllocationRule rule, AllocationDtos.RuleRequest request) {
        rule.name = request.name().trim();
        rule.description = request.description();
        rule.tagKey = blankToNull(request.tagKey());
        rule.tagValue = blankToNull(request.tagValue());
        rule.provider = blankToNull(request.provider()) == null ? null : normalizeProvider(request.provider());
        rule.serviceName = blankToNull(request.serviceName());
        rule.targetProjectId = request.targetProjectId();
        rule.targetDepartmentId = request.targetDepartmentId();
        rule.targetCostCenterId = request.targetCostCenterId();
        rule.priority = request.priority() == null ? 100 : request.priority();
        rule.active = request.active() == null || request.active();
    }

    private boolean matches(AllocationRule rule, BillingRecord record, Map<String, CloudResource> resources) {
        if (rule.provider != null && !rule.provider.equalsIgnoreCase(record.provider)) return false;
        if (rule.serviceName != null && (record.serviceName == null
                || !rule.serviceName.equalsIgnoreCase(record.serviceName))) return false;
        if (rule.tagKey != null) {
            CloudResource resource = resources.get(resourceKey(record.provider, record.resourceId));
            if (resource == null) return false;
            boolean found = false;
            for (ResourceTag tag : resource.tags) {
                if (tag.tagKey == null || !tag.tagKey.equalsIgnoreCase(rule.tagKey)) continue;
                if (rule.tagValue == null || (tag.tagValue != null && tag.tagValue.equalsIgnoreCase(rule.tagValue))) {
                    found = true;
                    break;
                }
            }
            if (!found) return false;
        }
        return true;
    }

    private Map<String, CloudResource> resourceIndex(UUID orgId) {
        return resourceRepository.findByOrganizationId(orgId).stream()
                .collect(Collectors.toMap(r -> resourceKey(r.provider.name(), r.providerResourceId),
                        r -> r, (a, b) -> a));
    }

    private String resourceKey(String provider, String resourceId) {
        return (provider == null ? "" : provider.toUpperCase(Locale.ROOT)) + "|" + (resourceId == null ? "" : resourceId);
    }

    private String tagValue(CloudResource resource, String tagKey) {
        if (resource == null) return null;
        for (ResourceTag tag : resource.tags) {
            if (tag.tagKey != null && tag.tagKey.equalsIgnoreCase(tagKey)) {
                return tag.tagValue == null || tag.tagValue.isBlank() ? "(empty)" : tag.tagValue;
            }
        }
        return null;
    }

    private AllocationRule rule(UUID orgId, UUID ruleId) {
        AllocationRule rule = ruleRepository.findById(ruleId)
                .orElseThrow(() -> new ApiException("Allocation rule not found", HttpStatus.NOT_FOUND));
        require(rule.organizationId.equals(orgId), "Allocation rule is outside your organization", HttpStatus.FORBIDDEN);
        return rule;
    }

    private String normalizeProvider(String provider) {
        try {
            return ProviderCode.valueOf(provider.trim().toUpperCase(Locale.ROOT)).name();
        } catch (IllegalArgumentException ex) {
            throw new ApiException("Unsupported provider: " + provider, HttpStatus.BAD_REQUEST);
        }
    }

    private LocalDate[] range(LocalDate from, LocalDate to) {
        LocalDate end = to == null ? LocalDate.now() : to;
        LocalDate start = from == null ? end.minusMonths(1) : from;
        if (start.isAfter(end)) throw new ApiException("Start date must be before end date", HttpStatus.BAD_REQUEST);
        return new LocalDate[]{start, end};
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private BigDecimal n(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    private void require(boolean condition, String message) {
        if (!condition) throw new ApiException(message, HttpStatus.BAD_REQUEST);
    }

    private void require(boolean condition, String message, HttpStatus status) {
        if (!condition) throw new ApiException(message, status);
    }

    private AllocationDtos.RuleDto toRuleDto(AllocationRule rule) {
        return new AllocationDtos.RuleDto(rule.id, rule.name, rule.description, rule.tagKey, rule.tagValue,
                rule.provider, rule.serviceName, rule.targetProjectId, rule.targetDepartmentId,
                rule.targetCostCenterId, rule.priority, rule.active, rule.createdAt);
    }
}
