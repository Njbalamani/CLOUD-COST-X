package com.cloudcostx.chargeback.service;

import com.cloudcostx.chargeback.domain.ChargebackStatement;
import com.cloudcostx.chargeback.dto.ChargebackDtos;
import com.cloudcostx.chargeback.repository.ChargebackStatementRepository;
import com.cloudcostx.common.audit.AuditService;
import com.cloudcostx.common.exception.ApiException;
import com.cloudcostx.ingestion.domain.BillingRecord;
import com.cloudcostx.ingestion.repository.BillingRecordRepository;
import com.cloudcostx.notification.domain.NotificationType;
import com.cloudcostx.notification.service.NotificationService;
import com.cloudcostx.organization.repository.CostCenterRepository;
import com.cloudcostx.organization.repository.DepartmentRepository;
import com.cloudcostx.organization.repository.ProjectRepository;
import com.cloudcostx.security.CurrentUser;
import com.cloudcostx.security.TenantService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.util.*;

@Service
public class ChargebackService {
    private static final Set<String> DIMENSIONS = Set.of("DEPARTMENT", "PROJECT", "COST_CENTER");

    private final ChargebackStatementRepository statementRepository;
    private final BillingRecordRepository recordRepository;
    private final DepartmentRepository departmentRepository;
    private final ProjectRepository projectRepository;
    private final CostCenterRepository costCenterRepository;
    private final TenantService tenantService;
    private final AuditService auditService;
    private final NotificationService notificationService;
    private final ObjectMapper objectMapper;

    public ChargebackService(ChargebackStatementRepository statementRepository,
                             BillingRecordRepository recordRepository, DepartmentRepository departmentRepository,
                             ProjectRepository projectRepository, CostCenterRepository costCenterRepository,
                             TenantService tenantService, AuditService auditService,
                             NotificationService notificationService, ObjectMapper objectMapper) {
        this.statementRepository = statementRepository;
        this.recordRepository = recordRepository;
        this.departmentRepository = departmentRepository;
        this.projectRepository = projectRepository;
        this.costCenterRepository = costCenterRepository;
        this.tenantService = tenantService;
        this.auditService = auditService;
        this.notificationService = notificationService;
        this.objectMapper = objectMapper;
    }

    public ChargebackDtos.SummaryDto summary(UUID requestedOrgId, String dimension, LocalDate from, LocalDate to) {
        UUID orgId = tenantService.resolve(requestedOrgId);
        LocalDate[] range = range(from, to);
        return compute(orgId, normalizeDimension(dimension), range[0], range[1]);
    }

    @Transactional
    public ChargebackDtos.StatementDto generate(UUID requestedOrgId, ChargebackDtos.GenerateRequest request) {
        UUID orgId = tenantService.resolve(requestedOrgId);
        require(request != null, "Chargeback request is required");
        String dimension = normalizeDimension(request.dimension());
        LocalDate[] range = range(request.from(), request.to());
        ChargebackDtos.SummaryDto summary = compute(orgId, dimension, range[0], range[1]);

        ChargebackStatement statement = new ChargebackStatement();
        statement.organizationId = orgId;
        statement.title = request.title() == null || request.title().isBlank()
                ? dimension.replace('_', ' ') + " chargeback (" + range[0] + " to " + range[1] + ")"
                : request.title().trim();
        statement.dimension = dimension;
        statement.periodStart = range[0];
        statement.periodEnd = range[1];
        statement.totalAmount = summary.totalAmount();
        statement.currency = "USD";
        statement.notes = request.notes();
        statement.status = "DRAFT";
        statement.generatedBy = CurrentUser.userId();
        statement.generatedAt = Instant.now();
        statement.lineItems = write(summary.items());
        statement = statementRepository.save(statement);
        auditService.log("CHARGEBACK_STATEMENT_GENERATED", "CHARGEBACK", statement.id.toString(), statement.title);
        return toDto(statement);
    }

    public List<ChargebackDtos.StatementDto> list(UUID requestedOrgId) {
        UUID orgId = tenantService.resolve(requestedOrgId);
        return statementRepository.findByOrganizationIdOrderByGeneratedAtDesc(orgId).stream()
                .map(this::toDto).toList();
    }

    @Transactional
    public ChargebackDtos.StatementDto issue(UUID requestedOrgId, UUID statementId) {
        UUID orgId = tenantService.resolve(requestedOrgId);
        ChargebackStatement statement = statement(orgId, statementId);
        if (!"DRAFT".equals(statement.status)) {
            throw new ApiException("Only draft statements can be issued", HttpStatus.BAD_REQUEST);
        }
        statement.status = "ISSUED";
        statement.issuedAt = Instant.now();
        statement.issuedBy = CurrentUser.userId();
        statement = statementRepository.save(statement);
        auditService.log("CHARGEBACK_STATEMENT_ISSUED", "CHARGEBACK", statement.id.toString(), statement.title);
        try {
            notificationService.create(orgId, null, NotificationType.SYSTEM, "Chargeback statement issued",
                    statement.title + " was issued for " + statement.periodStart + " to " + statement.periodEnd,
                    "INFO", "{\"statementId\":\"" + statement.id + "\"}");
        } catch (Exception ignored) {
            // Notification delivery is best-effort; the statement is already issued.
        }
        return toDto(statement);
    }

    public byte[] download(UUID requestedOrgId, UUID statementId) {
        UUID orgId = tenantService.resolve(requestedOrgId);
        ChargebackStatement statement = statement(orgId, statementId);
        StringBuilder csv = new StringBuilder("key,label,amount,percentage,record_count\n");
        try {
            JsonNode items = objectMapper.readTree(statement.lineItems == null ? "[]" : statement.lineItems);
            for (JsonNode item : items) {
                csv.append(csvField(item.path("key").asText(""))).append(',')
                        .append(csvField(item.path("label").asText(""))).append(',')
                        .append(item.path("amount").asText("")).append(',')
                        .append(item.path("percentage").asText("")).append(',')
                        .append(item.path("recordCount").asText("0")).append('\n');
            }
        } catch (Exception ex) {
            throw new ApiException("Chargeback statement could not be exported: " + ex.getMessage(),
                    HttpStatus.INTERNAL_SERVER_ERROR);
        }
        return csv.toString().getBytes(StandardCharsets.UTF_8);
    }

    private ChargebackDtos.SummaryDto compute(UUID orgId, String dimension, LocalDate from, LocalDate to) {
        List<BillingRecord> records = recordRepository.findByOrganizationIdAndBillingDateBetween(orgId, from, to);
        Map<String, BigDecimal> amounts = new LinkedHashMap<>();
        Map<String, Long> counts = new LinkedHashMap<>();
        BigDecimal total = BigDecimal.ZERO;
        BigDecimal unallocated = BigDecimal.ZERO;
        for (BillingRecord record : records) {
            BigDecimal amount = n(record.amountUsd != null ? record.amountUsd : record.amount);
            total = total.add(amount);
            String key = keyFor(record, dimension);
            if (key == null) unallocated = unallocated.add(amount);
            String groupKey = key == null ? "UNASSIGNED" : key;
            amounts.merge(groupKey, amount, BigDecimal::add);
            counts.merge(groupKey, 1L, Long::sum);
        }
        BigDecimal totalForItems = total;
        List<ChargebackDtos.SummaryItem> items = amounts.entrySet().stream()
                .sorted((a, b) -> b.getValue().compareTo(a.getValue()))
                .map(e -> new ChargebackDtos.SummaryItem(e.getKey(), label(e.getKey(), dimension, orgId),
                        e.getValue().setScale(2, RoundingMode.HALF_UP), percentage(e.getValue(), totalForItems),
                        counts.getOrDefault(e.getKey(), 0L)))
                .toList();
        return new ChargebackDtos.SummaryDto(dimension, from, to, total.setScale(2, RoundingMode.HALF_UP),
                unallocated.setScale(2, RoundingMode.HALF_UP), items);
    }

    private String keyFor(BillingRecord record, String dimension) {
        UUID key = switch (dimension) {
            case "PROJECT" -> record.projectId;
            case "COST_CENTER" -> record.costCenterId;
            default -> record.departmentId;
        };
        return key == null ? null : key.toString();
    }

    private String label(String key, String dimension, UUID orgId) {
        if ("UNASSIGNED".equals(key)) return "Unassigned";
        try {
            UUID id = UUID.fromString(key);
            return switch (dimension) {
                case "PROJECT" -> projectRepository.findByOrganizationIdAndId(orgId, id).map(p -> p.name).orElse(key);
                case "COST_CENTER" -> costCenterRepository.findByOrganizationIdAndId(orgId, id).map(c -> c.name).orElse(key);
                default -> departmentRepository.findByOrganizationIdAndId(orgId, id).map(d -> d.name).orElse(key);
            };
        } catch (IllegalArgumentException ex) {
            return key;
        }
    }

    private BigDecimal percentage(BigDecimal amount, BigDecimal total) {
        if (total.signum() == 0) return BigDecimal.ZERO;
        return amount.multiply(BigDecimal.valueOf(100)).divide(total, 1, RoundingMode.HALF_UP);
    }

    private ChargebackStatement statement(UUID orgId, UUID statementId) {
        ChargebackStatement statement = statementRepository.findById(statementId)
                .orElseThrow(() -> new ApiException("Chargeback statement not found", HttpStatus.NOT_FOUND));
        require(statement.organizationId.equals(orgId), "Chargeback statement is outside your organization",
                HttpStatus.FORBIDDEN);
        return statement;
    }

    private String normalizeDimension(String dimension) {
        String value = dimension == null ? "DEPARTMENT" : dimension.trim().toUpperCase(Locale.ROOT);
        if (!DIMENSIONS.contains(value)) {
            throw new ApiException("Dimension must be DEPARTMENT, PROJECT or COST_CENTER", HttpStatus.BAD_REQUEST);
        }
        return value;
    }

    private LocalDate[] range(LocalDate from, LocalDate to) {
        LocalDate end = to == null ? LocalDate.now() : to;
        LocalDate start = from == null ? end.minusMonths(1) : from;
        if (start.isAfter(end)) throw new ApiException("Start date must be before end date", HttpStatus.BAD_REQUEST);
        return new LocalDate[]{start, end};
    }

    private String write(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception ex) {
            throw new ApiException("Unable to serialize chargeback lines", HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    private String csvField(String value) {
        if (value == null) return "";
        if (value.contains(",") || value.contains("\"") || value.contains("\n")) {
            return "\"" + value.replace("\"", "\"\"") + "\"";
        }
        return value;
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

    private ChargebackDtos.StatementDto toDto(ChargebackStatement statement) {
        return new ChargebackDtos.StatementDto(statement.id, statement.title, statement.dimension,
                statement.periodStart, statement.periodEnd, statement.status, statement.totalAmount,
                statement.currency, statement.notes, statement.generatedAt, statement.issuedAt);
    }
}
