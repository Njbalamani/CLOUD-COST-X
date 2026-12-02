package com.cloudcostx.optimization.service;

import com.cloudcostx.common.dto.PageResponse;
import com.cloudcostx.common.exception.ApiException;
import com.cloudcostx.inventory.domain.CloudResource;
import com.cloudcostx.inventory.repository.CloudResourceRepository;
import com.cloudcostx.ingestion.domain.BillingRecord;
import com.cloudcostx.ingestion.repository.BillingRecordRepository;
import com.cloudcostx.notification.domain.NotificationType;
import com.cloudcostx.notification.service.NotificationService;
import com.cloudcostx.optimization.domain.OptimizationApproval;
import com.cloudcostx.optimization.domain.OptimizationRecommendation;
import com.cloudcostx.optimization.domain.RecommendationStatus;
import com.cloudcostx.optimization.domain.RecommendationType;
import com.cloudcostx.optimization.dto.OptimizationDtos;
import com.cloudcostx.optimization.repository.OptimizationApprovalRepository;
import com.cloudcostx.optimization.repository.OptimizationRecommendationRepository;
import com.cloudcostx.security.CurrentUser;
import com.cloudcostx.security.TenantService;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class OptimizationService {
    private final OptimizationRecommendationRepository recommendationRepository;
    private final OptimizationApprovalRepository approvalRepository;
    private final BillingRecordRepository recordRepository;
    private final CloudResourceRepository resourceRepository;
    private final NotificationService notificationService;
    private final TenantService tenantService;

    public OptimizationService(OptimizationRecommendationRepository recommendationRepository,
                               OptimizationApprovalRepository approvalRepository,
                               BillingRecordRepository recordRepository, CloudResourceRepository resourceRepository,
                               NotificationService notificationService, TenantService tenantService) {
        this.recommendationRepository = recommendationRepository;
        this.approvalRepository = approvalRepository;
        this.recordRepository = recordRepository;
        this.resourceRepository = resourceRepository;
        this.notificationService = notificationService;
        this.tenantService = tenantService;
    }

    @Transactional
    public List<OptimizationDtos.RecommendationDto> generate(UUID requestedOrgId, LocalDate from, LocalDate to) {
        UUID orgId = tenantService.resolve(requestedOrgId);
        LocalDate end = to == null ? LocalDate.now().minusDays(1) : to;
        LocalDate start = from == null ? end.minusDays(29) : from;
        if (start.isAfter(end)) throw new ApiException("Invalid date range", HttpStatus.BAD_REQUEST);
        List<BillingRecord> records = recordRepository.findByOrganizationIdAndBillingDateBetween(orgId, start, end);
        List<OptimizationRecommendation> created = new ArrayList<>();

        Map<String, BigDecimal> costByResource = new LinkedHashMap<>();
        Map<String, BigDecimal> costByService = new LinkedHashMap<>();
        BigDecimal unallocatedCost = BigDecimal.ZERO;
        for (BillingRecord record : records) {
            BigDecimal amount = n(record.amountUsd);
            if (record.resourceId != null) costByResource.merge(record.resourceId, amount, BigDecimal::add);
            costByService.merge(record.serviceName.toUpperCase(), amount, BigDecimal::add);
            if (record.projectId == null && record.departmentId == null) unallocatedCost = unallocatedCost.add(amount);
        }

        for (CloudResource resource : resourceRepository.findByOrganizationId(orgId)) {
            BigDecimal resourceCost = costByResource.getOrDefault(resource.providerResourceId, BigDecimal.ZERO);
            Map<String, String> tags = tags(resource);
            String status = resource.status == null ? "" : resource.status.toUpperCase();
            if (status.contains("IDLE") || status.contains("STOPPED")) {
                created.add(save(orgId, resource, RecommendationType.IDLE_RESOURCE,
                        "Resource status '" + resource.status + "' with observed billing cost of "
                                + resourceCost.setScale(2, RoundingMode.HALF_UP) + " USD over the analysis window.",
                        resourceCost.multiply(BigDecimal.valueOf(0.9)), "MEDIUM",
                        "Review the resource, obtain owner approval, and stop or terminate it if it is confirmed unused.",
                        "Status-based idle flag; savings assume 90% of observed cost is avoidable over the same window.",
                        "resourceStatus=" + resource.status + "; observedCost=" + resourceCost));
            }
            String utilization = tags.get("utilization");
            if (utilization != null && parseDecimal(utilization).compareTo(BigDecimal.valueOf(20)) < 0 && resourceCost.signum() > 0) {
                created.add(save(orgId, resource, RecommendationType.UNDERUTILIZED_COMPUTE,
                        "Reported utilization " + utilization + "% is below the 20% threshold while the resource cost "
                                + resourceCost.setScale(2, RoundingMode.HALF_UP) + " USD.",
                        resourceCost.multiply(BigDecimal.valueOf(0.4)), "MEDIUM",
                        "Benchmark workload requirements and evaluate a smaller instance type after owner approval.",
                        "Utilization tag supplied with the resource; savings assume a 40% cost reduction from rightsizing.",
                        "utilization=" + utilization + "; observedCost=" + resourceCost));
            }
        }

        for (Map.Entry<String, BigDecimal> entry : costByService.entrySet()) {
            String service = entry.getKey();
            BigDecimal cost = entry.getValue();
            if ((service.contains("STORAGE") || service.contains("S3") || service.contains("BLOB")) && cost.compareTo(BigDecimal.valueOf(20)) > 0) {
                created.add(save(orgId, null, RecommendationType.STORAGE_OPTIMIZATION,
                        "Storage service '" + service + "' cost " + cost.setScale(2, RoundingMode.HALF_UP) + " USD in the analysis window.",
                        cost.multiply(BigDecimal.valueOf(0.2)), "MEDIUM",
                        "Review lifecycle policies, delete stale snapshots and move infrequently accessed data to a cheaper tier after approval.",
                        "Savings assume 20% of observed storage spend is addressable; no deletion is performed automatically.",
                        "service=" + service + "; observedCost=" + cost));
            }
            if ((service.contains("EC2") || service.contains("COMPUTE") || service.contains("VIRTUAL")) && cost.compareTo(BigDecimal.valueOf(500)) > 0) {
                created.add(save(orgId, null, RecommendationType.RESERVED_CAPACITY_OPPORTUNITY,
                        "Compute service '" + service + "' shows sustained spend of " + cost.setScale(2, RoundingMode.HALF_UP)
                                + " USD, which may qualify for committed-use pricing.",
                        cost.multiply(BigDecimal.valueOf(0.15)), "LOW",
                        "Compare provider commitment options against actual usage history before purchasing any commitment.",
                        "Savings assume 15% savings from a 1-year no-upfront commitment; provider pricing and usage stability must be verified.",
                        "service=" + service + "; observedCost=" + cost));
            }
        }

        if (unallocatedCost.compareTo(BigDecimal.valueOf(50)) > 0) {
            created.add(save(orgId, null, RecommendationType.ALLOCATION_IMPROVEMENT,
                    "Billing records totaling " + unallocatedCost.setScale(2, RoundingMode.HALF_UP) + " USD have no project or department allocation.",
                    BigDecimal.ZERO, "HIGH",
                    "Assign cost centers and projects to unallocated billing records to improve chargeback accuracy.",
                    "Savings are zero; this is a governance recommendation based on unallocated billing amounts.",
                    "unallocatedCost=" + unallocatedCost));
        }
        return created.stream().map(this::toDto).toList();
    }

    public PageResponse<OptimizationDtos.RecommendationDto> list(UUID requestedOrgId, Pageable pageable) {
        UUID orgId = tenantService.resolve(requestedOrgId);
        return PageResponse.of(recommendationRepository.findByOrganizationId(orgId, pageable).map(this::toDto));
    }

    @Transactional
    public OptimizationDtos.RecommendationDto approve(UUID requestedOrgId, UUID recommendationId,
                                                      OptimizationDtos.ApprovalRequest request) {
        UUID orgId = tenantService.resolve(requestedOrgId);
        OptimizationRecommendation recommendation = recommendationRepository.findById(recommendationId)
                .orElseThrow(() -> new ApiException("Recommendation not found", HttpStatus.NOT_FOUND));
        if (!recommendation.organizationId.equals(orgId)) {
            throw new ApiException("Recommendation is outside your organization", HttpStatus.FORBIDDEN);
        }
        String decision = request.decision() == null ? "" : request.decision().toUpperCase();
        if (!decision.equals("APPROVE") && !decision.equals("REJECT")) {
            throw new ApiException("Decision must be APPROVE or REJECT", HttpStatus.BAD_REQUEST);
        }
        if (recommendation.status != RecommendationStatus.PENDING) {
            throw new ApiException("Recommendation has already been decided", HttpStatus.BAD_REQUEST);
        }
        OptimizationApproval approval = new OptimizationApproval();
        approval.recommendation = recommendation;
        approval.approverId = CurrentUser.userId();
        approval.decision = decision;
        approval.notes = request.notes();
        approvalRepository.save(approval);
        recommendation.status = decision.equals("APPROVE") ? RecommendationStatus.APPROVED : RecommendationStatus.REJECTED;
        recommendationRepository.save(recommendation);
        return toDto(recommendation);
    }

    private OptimizationRecommendation save(UUID orgId, CloudResource resource, RecommendationType type,
                                            String reason, BigDecimal savings, String confidence,
                                            String action, String assumptions, String evidence) {
        OptimizationRecommendation recommendation = new OptimizationRecommendation();
        recommendation.organizationId = orgId;
        recommendation.resourceId = resource == null ? null : resource.providerResourceId;
        recommendation.resourceName = resource == null ? null : resource.name;
        recommendation.provider = resource == null ? null : resource.provider.name();
        recommendation.type = type;
        recommendation.reason = reason;
        recommendation.estimatedSavings = savings.setScale(2, RoundingMode.HALF_UP);
        recommendation.calculationAssumptions = assumptions;
        recommendation.confidence = confidence;
        recommendation.recommendedAction = action;
        recommendation.status = RecommendationStatus.PENDING;
        recommendation.evidence = evidence;
        return recommendationRepository.save(recommendation);
    }

    private Map<String, String> tags(CloudResource resource) {
        Map<String, String> result = new LinkedHashMap<>();
        if (resource.tags != null) resource.tags.forEach(t -> result.put(t.tagKey, t.tagValue));
        return result;
    }

    private BigDecimal parseDecimal(String value) {
        try { return new BigDecimal(value); } catch (Exception e) { return BigDecimal.valueOf(100); }
    }

    private BigDecimal n(BigDecimal value) { return value == null ? BigDecimal.ZERO : value; }

    private OptimizationDtos.RecommendationDto toDto(OptimizationRecommendation r) {
        return new OptimizationDtos.RecommendationDto(r.id, r.resourceId, r.resourceName, r.provider, r.type,
                r.reason, r.estimatedSavings, r.currency, r.calculationAssumptions, r.confidence,
                r.recommendedAction, r.status, r.evidence);
    }
}
