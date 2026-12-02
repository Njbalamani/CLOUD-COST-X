package com.cloudcostx.export.service;

import com.cloudcostx.anomaly.domain.CostAnomaly;
import com.cloudcostx.anomaly.repository.CostAnomalyRepository;
import com.cloudcostx.budget.domain.Budget;
import com.cloudcostx.budget.repository.BudgetRepository;
import com.cloudcostx.chargeback.domain.ChargebackStatement;
import com.cloudcostx.chargeback.repository.ChargebackStatementRepository;
import com.cloudcostx.cloudaccount.domain.CloudAccount;
import com.cloudcostx.cloudaccount.repository.CloudAccountRepository;
import com.cloudcostx.common.audit.AuditService;
import com.cloudcostx.common.exception.ApiException;
import com.cloudcostx.export.domain.DataExport;
import com.cloudcostx.export.dto.ExportDtos;
import com.cloudcostx.export.repository.DataExportRepository;
import com.cloudcostx.forecast.domain.CostForecast;
import com.cloudcostx.forecast.repository.CostForecastRepository;
import com.cloudcostx.ingestion.domain.BillingRecord;
import com.cloudcostx.ingestion.domain.CostAllocation;
import com.cloudcostx.ingestion.repository.BillingRecordRepository;
import com.cloudcostx.ingestion.repository.CostAllocationRepository;
import com.cloudcostx.inventory.domain.CloudResource;
import com.cloudcostx.inventory.repository.CloudResourceRepository;
import com.cloudcostx.optimization.domain.OptimizationRecommendation;
import com.cloudcostx.optimization.repository.OptimizationRecommendationRepository;
import com.cloudcostx.reporting.domain.FinancialReport;
import com.cloudcostx.reporting.repository.FinancialReportRepository;
import com.cloudcostx.security.CurrentUser;
import com.cloudcostx.security.TenantService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class ExportService {
    private static final List<ExportDtos.DatasetDto> DATASETS = List.of(
            new ExportDtos.DatasetDto("ACCOUNTS", "Cloud accounts and connection status",
                    List.of("id", "provider", "account_identifier", "display_name", "account_type", "status",
                            "integration_mode", "active")),
            new ExportDtos.DatasetDto("RESOURCES", "Resource inventory with tags",
                    List.of("id", "provider", "provider_resource_id", "name", "resource_type", "resource_category",
                            "region", "status", "source", "project_id", "tags")),
            new ExportDtos.DatasetDto("BILLING", "Billing line items for a date range",
                    List.of("id", "billing_date", "provider", "service_name", "region", "resource_id", "project_id",
                            "department_id", "cost_center_id", "amount", "currency", "amount_usd", "data_mode")),
            new ExportDtos.DatasetDto("BUDGETS", "Budgets and approval state",
                    List.of("id", "name", "scope", "period", "amount", "currency", "period_start", "period_end",
                            "approval_status", "active")),
            new ExportDtos.DatasetDto("ANOMALIES", "Detected cost anomalies",
                    List.of("id", "detection_date", "scope_type", "scope_key", "provider", "service_name", "region",
                            "expected_amount", "actual_amount", "deviation_pct", "severity", "status")),
            new ExportDtos.DatasetDto("FORECASTS", "Cost forecasts",
                    List.of("id", "scope_type", "scope_key", "period_start", "period_end", "forecast_amount",
                            "lower_bound", "upper_bound", "confidence_level", "method", "generated_at")),
            new ExportDtos.DatasetDto("OPTIMIZATIONS", "Optimization recommendations",
                    List.of("id", "resource_id", "resource_name", "provider", "type", "estimated_savings", "currency",
                            "confidence", "status", "recommended_action")),
            new ExportDtos.DatasetDto("ALLOCATIONS", "Cost allocation results",
                    List.of("id", "billing_record_id", "project_id", "department_id", "cost_center_id", "percentage",
                            "allocated_amount", "created_at")),
            new ExportDtos.DatasetDto("CHARGEBACK", "Chargeback / showback statements",
                    List.of("id", "title", "dimension", "period_start", "period_end", "status", "total_amount",
                            "currency", "generated_at", "issued_at")),
            new ExportDtos.DatasetDto("REPORTS", "Generated financial reports",
                    List.of("id", "report_type", "title", "period_start", "period_end", "format", "generated_at")));

    private final DataExportRepository exportRepository;
    private final CloudAccountRepository accountRepository;
    private final CloudResourceRepository resourceRepository;
    private final BillingRecordRepository billingRepository;
    private final BudgetRepository budgetRepository;
    private final CostAnomalyRepository anomalyRepository;
    private final CostForecastRepository forecastRepository;
    private final OptimizationRecommendationRepository optimizationRepository;
    private final CostAllocationRepository allocationRepository;
    private final ChargebackStatementRepository chargebackRepository;
    private final FinancialReportRepository reportRepository;
    private final TenantService tenantService;
    private final AuditService auditService;
    private final ObjectMapper objectMapper;

    public ExportService(DataExportRepository exportRepository, CloudAccountRepository accountRepository,
                         CloudResourceRepository resourceRepository, BillingRecordRepository billingRepository,
                         BudgetRepository budgetRepository, CostAnomalyRepository anomalyRepository,
                         CostForecastRepository forecastRepository,
                         OptimizationRecommendationRepository optimizationRepository,
                         CostAllocationRepository allocationRepository,
                         ChargebackStatementRepository chargebackRepository,
                         FinancialReportRepository reportRepository, TenantService tenantService,
                         AuditService auditService, ObjectMapper objectMapper) {
        this.exportRepository = exportRepository;
        this.accountRepository = accountRepository;
        this.resourceRepository = resourceRepository;
        this.billingRepository = billingRepository;
        this.budgetRepository = budgetRepository;
        this.anomalyRepository = anomalyRepository;
        this.forecastRepository = forecastRepository;
        this.optimizationRepository = optimizationRepository;
        this.allocationRepository = allocationRepository;
        this.chargebackRepository = chargebackRepository;
        this.reportRepository = reportRepository;
        this.tenantService = tenantService;
        this.auditService = auditService;
        this.objectMapper = objectMapper;
    }

    public List<ExportDtos.DatasetDto> datasets(UUID requestedOrgId) {
        tenantService.resolve(requestedOrgId);
        return DATASETS;
    }

    @Transactional
    public ExportDtos.ExportDto createExport(UUID requestedOrgId, ExportDtos.ExportRequest request) {
        UUID orgId = tenantService.resolve(requestedOrgId);
        require(request != null && request.dataset() != null && !request.dataset().isBlank(),
                "Dataset is required");
        String dataset = request.dataset().trim().toUpperCase(Locale.ROOT);
        Dataset table = build(orgId, dataset, request);
        String format = request.format() == null ? "CSV" : request.format().trim().toUpperCase(Locale.ROOT);
        if (!Set.of("CSV", "JSON", "XLS").contains(format)) {
            throw new ApiException("Format must be CSV, JSON or XLS", HttpStatus.BAD_REQUEST);
        }
        String content = encode(table, format);
        DataExport export = new DataExport();
        export.organizationId = orgId;
        export.dataset = dataset;
        export.format = format;
        export.status = "COMPLETED";
        export.rowCount = table.rows().size();
        export.content = content;
        export.fileName = dataset.toLowerCase(Locale.ROOT) + "-" + System.currentTimeMillis()
                + "." + extension(format);
        export.parameters = "{\"from\":\"" + (request.from() == null ? "" : request.from())
                + "\",\"to\":\"" + (request.to() == null ? "" : request.to())
                + "\",\"provider\":\"" + (request.provider() == null ? "" : request.provider()) + "\"}";
        export.requestedBy = CurrentUser.userId();
        export.generatedAt = Instant.now();
        export = exportRepository.save(export);
        auditService.log("DATA_EXPORT_CREATED", "DATA_EXPORT", export.id.toString(),
                dataset + " rows=" + export.rowCount + " format=" + format);
        return toDto(export);
    }

    public List<ExportDtos.ExportDto> list(UUID requestedOrgId) {
        UUID orgId = tenantService.resolve(requestedOrgId);
        return exportRepository.findByOrganizationIdOrderByGeneratedAtDesc(orgId).stream().map(this::toDto).toList();
    }

    public DataExport get(UUID requestedOrgId, UUID exportId) {
        UUID orgId = tenantService.resolve(requestedOrgId);
        DataExport export = exportRepository.findById(exportId)
                .orElseThrow(() -> new ApiException("Export not found", HttpStatus.NOT_FOUND));
        require(export.organizationId.equals(orgId), "Export is outside your organization", HttpStatus.FORBIDDEN);
        return export;
    }

    public byte[] download(UUID requestedOrgId, UUID exportId) {
        DataExport export = get(requestedOrgId, exportId);
        return export.content == null ? new byte[0] : export.content.getBytes(StandardCharsets.UTF_8);
    }

    private Dataset build(UUID orgId, String dataset, ExportDtos.ExportRequest request) {
        String provider = request.provider() == null || request.provider().isBlank()
                ? null : request.provider().trim().toUpperCase(Locale.ROOT);
        List<String> headers = columns(dataset);
        List<List<String>> rows = new ArrayList<>();
        switch (dataset) {
            case "ACCOUNTS" -> {
                for (CloudAccount account : accountRepository.findByOrganizationId(orgId)) {
                    if (provider != null && !provider.equalsIgnoreCase(String.valueOf(account.provider))) continue;
                    rows.add(row(account.id, account.provider, account.accountIdentifier, account.displayName,
                            account.accountType, account.status, account.integrationMode, account.active));
                }
            }
            case "RESOURCES" -> {
                for (CloudResource resource : resourceRepository.findByOrganizationId(orgId)) {
                    if (provider != null && !provider.equalsIgnoreCase(String.valueOf(resource.provider))) continue;
                    String tags = resource.tags.stream()
                            .map(tag -> tag.tagKey + "=" + (tag.tagValue == null ? "" : tag.tagValue))
                            .sorted().collect(Collectors.joining(";"));
                    rows.add(row(resource.id, resource.provider, resource.providerResourceId, resource.name,
                            resource.resourceType, resource.resourceCategory, resource.region, resource.status,
                            resource.source, resource.projectId, tags));
                }
            }
            case "BILLING" -> {
                LocalDate[] range = range(request.from(), request.to());
                for (BillingRecord record : billingRepository.findByOrganizationIdAndBillingDateBetween(
                        orgId, range[0], range[1])) {
                    if (provider != null && !provider.equalsIgnoreCase(record.provider)) continue;
                    rows.add(row(record.id, record.billingDate, record.provider, record.serviceName, record.region,
                            record.resourceId, record.projectId, record.departmentId, record.costCenterId,
                            record.amount, record.currency, record.amountUsd, record.dataMode));
                }
            }
            case "BUDGETS" -> {
                for (Budget budget : budgetRepository.findByOrganizationId(orgId)) {
                    rows.add(row(budget.id, budget.name, budget.scope, budget.period, budget.amount, budget.currency,
                            budget.periodStart, budget.periodEnd, budget.approvalStatus, budget.active));
                }
            }
            case "ANOMALIES" -> {
                List<CostAnomaly> anomalies = anomalyRepository
                        .findByOrganizationIdOrderByDetectionDateDesc(orgId, Pageable.unpaged()).getContent();
                for (CostAnomaly anomaly : anomalies) {
                    if (provider != null && !provider.equalsIgnoreCase(String.valueOf(anomaly.provider))) continue;
                    rows.add(row(anomaly.id, anomaly.detectionDate, anomaly.scopeType, anomaly.scopeKey,
                            anomaly.provider, anomaly.serviceName, anomaly.region, anomaly.expectedAmount,
                            anomaly.actualAmount, anomaly.deviationPct, anomaly.severity, anomaly.status));
                }
            }
            case "FORECASTS" -> {
                for (CostForecast forecast : forecastRepository.findByOrganizationIdOrderByPeriodStartDesc(orgId)) {
                    rows.add(row(forecast.id, forecast.scopeType, forecast.scopeKey, forecast.periodStart,
                            forecast.periodEnd, forecast.forecastAmount, forecast.lowerBound, forecast.upperBound,
                            forecast.confidenceLevel, forecast.method, forecast.generatedAt));
                }
            }
            case "OPTIMIZATIONS" -> {
                List<OptimizationRecommendation> recommendations = optimizationRepository
                        .findByOrganizationId(orgId, Pageable.unpaged()).getContent();
                for (OptimizationRecommendation recommendation : recommendations) {
                    if (provider != null && !provider.equalsIgnoreCase(String.valueOf(recommendation.provider))) continue;
                    rows.add(row(recommendation.id, recommendation.resourceId, recommendation.resourceName,
                            recommendation.provider, recommendation.type, recommendation.estimatedSavings,
                            recommendation.currency, recommendation.confidence, recommendation.status,
                            recommendation.recommendedAction));
                }
            }
            case "ALLOCATIONS" -> {
                for (CostAllocation allocation : allocationRepository
                        .findByOrganizationIdOrderByCreatedAtDesc(orgId)) {
                    rows.add(row(allocation.id, allocation.billingRecordId, allocation.projectId,
                            allocation.departmentId, allocation.costCenterId, allocation.percentage,
                            allocation.allocatedAmount, allocation.createdAt));
                }
            }
            case "CHARGEBACK" -> {
                for (ChargebackStatement statement : chargebackRepository
                        .findByOrganizationIdOrderByGeneratedAtDesc(orgId)) {
                    rows.add(row(statement.id, statement.title, statement.dimension, statement.periodStart,
                            statement.periodEnd, statement.status, statement.totalAmount, statement.currency,
                            statement.generatedAt, statement.issuedAt));
                }
            }
            case "REPORTS" -> {
                for (FinancialReport report : reportRepository.findByOrganizationIdOrderByGeneratedAtDesc(orgId)) {
                    rows.add(row(report.id, report.reportType, report.title, report.periodStart, report.periodEnd,
                            report.format, report.generatedAt));
                }
            }
            default -> throw new ApiException("Unsupported dataset: " + dataset, HttpStatus.BAD_REQUEST);
        }
        return new Dataset(headers, rows);
    }

    private List<String> columns(String dataset) {
        return DATASETS.stream().filter(d -> d.name().equals(dataset)).findFirst()
                .orElseThrow(() -> new ApiException("Unsupported dataset: " + dataset, HttpStatus.BAD_REQUEST))
                .columns();
    }

    private String encode(Dataset table, String format) {
        return switch (format) {
            case "JSON" -> toJson(table);
            case "XLS" -> toSpreadsheetXml(table);
            default -> toCsv(table);
        };
    }

    private String toCsv(Dataset table) {
        StringBuilder csv = new StringBuilder();
        csv.append(table.headers().stream().map(this::csvField).collect(Collectors.joining(","))).append('\n');
        for (List<String> row : table.rows()) {
            csv.append(row.stream().map(this::csvField).collect(Collectors.joining(","))).append('\n');
        }
        return csv.toString();
    }

    private String toJson(Dataset table) {
        List<Map<String, String>> records = new ArrayList<>();
        for (List<String> row : table.rows()) {
            Map<String, String> record = new LinkedHashMap<>();
            for (int i = 0; i < table.headers().size(); i++) {
                record.put(table.headers().get(i), i < row.size() ? row.get(i) : "");
            }
            records.add(record);
        }
        try {
            return objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(records);
        } catch (Exception ex) {
            throw new ApiException("Unable to serialize export", HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    private String toSpreadsheetXml(Dataset table) {
        StringBuilder xml = new StringBuilder();
        xml.append("<?xml version=\"1.0\"?>\n")
                .append("<Workbook xmlns=\"urn:schemas-microsoft-com:office:spreadsheet\" ")
                .append("xmlns:ss=\"urn:schemas-microsoft-com:office:spreadsheet\">\n")
                .append("<Worksheet ss:Name=\"").append(xmlField("Export")).append("\">\n<Table>\n");
        appendRow(xml, table.headers());
        for (List<String> row : table.rows()) appendRow(xml, row);
        xml.append("</Table>\n</Worksheet>\n</Workbook>\n");
        return xml.toString();
    }

    private void appendRow(StringBuilder xml, List<String> values) {
        xml.append("<Row>");
        for (String value : values) {
            xml.append("<Cell><Data ss:Type=\"String\">").append(xmlField(value)).append("</Data></Cell>");
        }
        xml.append("</Row>\n");
    }

    private List<String> row(Object... values) {
        List<String> row = new ArrayList<>(values.length);
        for (Object value : values) row.add(value == null ? "" : String.valueOf(value));
        return row;
    }

    private LocalDate[] range(LocalDate from, LocalDate to) {
        LocalDate end = to == null ? LocalDate.now() : to;
        LocalDate start = from == null ? end.minusMonths(1) : from;
        if (start.isAfter(end)) throw new ApiException("Start date must be before end date", HttpStatus.BAD_REQUEST);
        return new LocalDate[]{start, end};
    }

    private String extension(String format) {
        return switch (format) {
            case "JSON" -> "json";
            case "XLS" -> "xls";
            default -> "csv";
        };
    }

    private String csvField(String value) {
        if (value == null) return "";
        if (value.contains(",") || value.contains("\"") || value.contains("\n") || value.contains("\r")) {
            return "\"" + value.replace("\"", "\"\"") + "\"";
        }
        return value;
    }

    private String xmlField(String value) {
        if (value == null) return "";
        return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&apos;");
    }

    private void require(boolean condition, String message) {
        if (!condition) throw new ApiException(message, HttpStatus.BAD_REQUEST);
    }

    private void require(boolean condition, String message, HttpStatus status) {
        if (!condition) throw new ApiException(message, status);
    }

    private ExportDtos.ExportDto toDto(DataExport export) {
        return new ExportDtos.ExportDto(export.id, export.dataset, export.format, export.status, export.fileName,
                export.rowCount, export.parameters, export.generatedAt);
    }

    private record Dataset(List<String> headers, List<List<String>> rows) {}
}
