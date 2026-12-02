package com.cloudcostx.analytics.service;

import com.cloudcostx.analytics.dto.AnalyticsDtos;
import com.cloudcostx.common.dto.PageResponse;
import com.cloudcostx.common.exception.ApiException;
import com.cloudcostx.ingestion.domain.BillingRecord;
import com.cloudcostx.ingestion.repository.BillingRecordRepository;
import com.cloudcostx.organization.repository.DepartmentRepository;
import com.cloudcostx.organization.repository.ProjectRepository;
import com.cloudcostx.security.TenantService;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class AnalyticsService {
    private final BillingRecordRepository recordRepository;
    private final ProjectRepository projectRepository;
    private final DepartmentRepository departmentRepository;
    private final TenantService tenantService;

    public AnalyticsService(BillingRecordRepository recordRepository, ProjectRepository projectRepository,
                            DepartmentRepository departmentRepository, TenantService tenantService) {
        this.recordRepository = recordRepository;
        this.projectRepository = projectRepository;
        this.departmentRepository = departmentRepository;
        this.tenantService = tenantService;
    }

    public AnalyticsDtos.Summary summary(UUID requestedOrgId, LocalDate from, LocalDate to,
                                         String provider, String region, String service, UUID projectId,
                                         UUID departmentId, UUID costCenterId) {
        UUID orgId = tenantService.resolve(requestedOrgId);
        LocalDate[] range = range(from, to);
        List<BillingRecord> records = find(orgId, range[0], range[1], provider, region, service,
                projectId, departmentId, costCenterId);
        BigDecimal total = records.stream().map(r -> n(r.amountUsd))
                .reduce(BigDecimal.ZERO, BigDecimal::add).setScale(2, RoundingMode.HALF_UP);
        long days = Math.max(1, ChronoUnit.DAYS.between(range[0], range[1]) + 1);
        BigDecimal dailyAverage = total.divide(BigDecimal.valueOf(days), 2, RoundingMode.HALF_UP);
        return new AnalyticsDtos.Summary(total, dailyAverage, records.size(), range[0], range[1], "USD");
    }

    public List<AnalyticsDtos.BreakdownItem> breakdown(UUID requestedOrgId, String dimension,
                                                       LocalDate from, LocalDate to, String provider,
                                                       String region, String service, UUID projectId,
                                                       UUID departmentId, UUID costCenterId) {
        UUID orgId = tenantService.resolve(requestedOrgId);
        LocalDate[] range = range(from, to);
        List<BillingRecord> records = find(orgId, range[0], range[1], provider, region, service,
                projectId, departmentId, costCenterId);
        BigDecimal total = records.stream().map(r -> n(r.amountUsd)).reduce(BigDecimal.ZERO, BigDecimal::add);
        Map<String, BigDecimal> grouped = new LinkedHashMap<>();
        for (BillingRecord record : records) {
            String key = keyFor(record, dimension);
            grouped.merge(key, n(record.amountUsd), BigDecimal::add);
        }
        return grouped.entrySet().stream()
                .sorted((a, b) -> b.getValue().compareTo(a.getValue()))
                .map(e -> new AnalyticsDtos.BreakdownItem(e.getKey(), label(e.getKey(), dimension, orgId),
                        e.getValue().setScale(2, RoundingMode.HALF_UP),
                        total.signum() == 0 ? BigDecimal.ZERO
                                : e.getValue().multiply(BigDecimal.valueOf(100)).divide(total, 1, RoundingMode.HALF_UP)))
                .toList();
    }

    public List<AnalyticsDtos.DailyPoint> daily(UUID requestedOrgId, LocalDate from, LocalDate to,
                                                String provider, String region, String service, UUID projectId,
                                                UUID departmentId, UUID costCenterId) {
        UUID orgId = tenantService.resolve(requestedOrgId);
        LocalDate[] range = range(from, to);
        List<BillingRecord> records = find(orgId, range[0], range[1], provider, region, service,
                projectId, departmentId, costCenterId);
        Map<LocalDate, BigDecimal> grouped = records.stream().collect(Collectors.groupingBy(
                r -> r.billingDate, TreeMap::new, Collectors.reducing(BigDecimal.ZERO, r -> n(r.amountUsd), BigDecimal::add)));
        return grouped.entrySet().stream()
                .map(e -> new AnalyticsDtos.DailyPoint(e.getKey(), e.getValue().setScale(2, RoundingMode.HALF_UP)))
                .toList();
    }

    public PageResponse<AnalyticsDtos.CostRecordDto> records(UUID requestedOrgId, LocalDate from, LocalDate to,
                                                             String provider, String region, String service,
                                                             UUID projectId, UUID departmentId, UUID costCenterId,
                                                             Pageable pageable) {
        UUID orgId = tenantService.resolve(requestedOrgId);
        LocalDate[] range = range(from, to);
        Specification<BillingRecord> spec = spec(orgId, range[0], range[1], provider, region, service,
                projectId, departmentId, costCenterId);
        return PageResponse.of(recordRepository.findAll(spec, pageable).map(r ->
                new AnalyticsDtos.CostRecordDto(r.id, r.billingDate, r.provider, r.serviceName, r.region,
                        r.resourceId, r.amount, r.currency, r.amountUsd, r.projectId, r.departmentId)));
    }

    private List<BillingRecord> find(UUID orgId, LocalDate from, LocalDate to, String provider, String region,
                                     String service, UUID projectId, UUID departmentId, UUID costCenterId) {
        return recordRepository.findAll(spec(orgId, from, to, provider, region, service,
                projectId, departmentId, costCenterId));
    }

    private Specification<BillingRecord> spec(UUID orgId, LocalDate from, LocalDate to, String provider,
                                              String region, String service, UUID projectId,
                                              UUID departmentId, UUID costCenterId) {
        return (root, query, cb) -> {
            List<jakarta.persistence.criteria.Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("organizationId"), orgId));
            predicates.add(cb.between(root.get("billingDate"), from, to));
            if (provider != null && !provider.isBlank()) predicates.add(cb.equal(cb.upper(root.get("provider")), provider.toUpperCase()));
            if (region != null && !region.isBlank()) predicates.add(cb.equal(cb.upper(root.get("region")), region.toUpperCase()));
            if (service != null && !service.isBlank()) predicates.add(cb.like(cb.upper(root.get("serviceName")), "%" + service.toUpperCase() + "%"));
            if (projectId != null) predicates.add(cb.equal(root.get("projectId"), projectId));
            if (departmentId != null) predicates.add(cb.equal(root.get("departmentId"), departmentId));
            if (costCenterId != null) predicates.add(cb.equal(root.get("costCenterId"), costCenterId));
            return cb.and(predicates.toArray(jakarta.persistence.criteria.Predicate[]::new));
        };
    }

    private LocalDate[] range(LocalDate from, LocalDate to) {
        LocalDate end = to == null ? LocalDate.now() : to;
        LocalDate start = from == null ? end.minusMonths(1) : from;
        if (start.isAfter(end)) throw new ApiException("Start date must be before end date", HttpStatus.BAD_REQUEST);
        return new LocalDate[]{start, end};
    }

    private String keyFor(BillingRecord record, String dimension) {
        return switch (dimension == null ? "provider" : dimension.toLowerCase()) {
            case "provider" -> record.provider;
            case "service" -> record.serviceName;
            case "region" -> record.region == null ? "UNKNOWN" : record.region;
            case "project" -> record.projectId == null ? "UNASSIGNED" : record.projectId.toString();
            case "department" -> record.departmentId == null ? "UNASSIGNED" : record.departmentId.toString();
            case "resource" -> record.resourceId == null ? "UNKNOWN" : record.resourceId;
            default -> throw new ApiException("Unsupported dimension: " + dimension, HttpStatus.BAD_REQUEST);
        };
    }

    private String label(String key, String dimension, UUID orgId) {
        if ("project".equalsIgnoreCase(dimension) && !"UNASSIGNED".equals(key)) {
            return projectRepository.findByOrganizationIdAndId(orgId, UUID.fromString(key))
                    .map(p -> p.name).orElse(key);
        }
        if ("department".equalsIgnoreCase(dimension) && !"UNASSIGNED".equals(key)) {
            return departmentRepository.findByOrganizationIdAndId(orgId, UUID.fromString(key))
                    .map(d -> d.name).orElse(key);
        }
        return key;
    }

    private BigDecimal n(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }
}
