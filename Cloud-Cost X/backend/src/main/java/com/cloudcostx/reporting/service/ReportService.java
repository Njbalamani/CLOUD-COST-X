package com.cloudcostx.reporting.service;

import com.cloudcostx.analytics.dto.AnalyticsDtos;
import com.cloudcostx.analytics.service.AnalyticsService;
import com.cloudcostx.budget.domain.Budget;
import com.cloudcostx.budget.dto.BudgetDtos;
import com.cloudcostx.budget.repository.BudgetRepository;
import com.cloudcostx.budget.service.BudgetService;
import com.cloudcostx.common.exception.ApiException;
import com.cloudcostx.forecast.dto.ForecastDtos;
import com.cloudcostx.forecast.service.ForecastService;
import com.cloudcostx.optimization.dto.OptimizationDtos;
import com.cloudcostx.optimization.service.OptimizationService;
import com.cloudcostx.reporting.domain.FinancialReport;
import com.cloudcostx.reporting.dto.ReportDtos;
import com.cloudcostx.reporting.repository.FinancialReportRepository;
import com.cloudcostx.security.CurrentUser;
import com.cloudcostx.security.TenantService;
import com.lowagie.text.Document;
import com.lowagie.text.Paragraph;
import com.lowagie.text.pdf.PdfWriter;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayOutputStream;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Service
public class ReportService {
    private final FinancialReportRepository reportRepository;
    private final AnalyticsService analyticsService;
    private final BudgetService budgetService;
    private final BudgetRepository budgetRepository;
    private final ForecastService forecastService;
    private final OptimizationService optimizationService;
    private final TenantService tenantService;

    public ReportService(FinancialReportRepository reportRepository, AnalyticsService analyticsService,
                         BudgetService budgetService, BudgetRepository budgetRepository, ForecastService forecastService,
                         OptimizationService optimizationService, TenantService tenantService) {
        this.reportRepository = reportRepository;
        this.analyticsService = analyticsService;
        this.budgetService = budgetService;
        this.budgetRepository = budgetRepository;
        this.forecastService = forecastService;
        this.optimizationService = optimizationService;
        this.tenantService = tenantService;
    }

    @Transactional
    public ReportDtos.ReportDto generate(UUID requestedOrgId, ReportDtos.GenerateRequest request) {
        UUID orgId = tenantService.resolve(requestedOrgId);
        return generateInternal(orgId, request, CurrentUser.userId());
    }

    /**
     * Generates a report for the given organization without relying on the security context.
     * Used by the scheduled report delivery worker.
     */
    @Transactional
    public ReportDtos.ReportDto generateForOrganization(UUID orgId, ReportDtos.GenerateRequest request,
                                                        UUID generatedBy) {
        if (orgId == null) {
            throw new ApiException("Organization is required", HttpStatus.BAD_REQUEST);
        }
        return generateInternal(orgId, request, generatedBy);
    }

    private ReportDtos.ReportDto generateInternal(UUID orgId, ReportDtos.GenerateRequest request, UUID generatedBy) {
        String type = request.reportType() == null ? "MONTHLY_SPEND" : request.reportType().toUpperCase();
        LocalDate end = request.to() == null ? LocalDate.now().minusDays(1) : request.to();
        LocalDate start = request.from() == null ? end.withDayOfMonth(1) : request.from();
        String format = request.format() == null ? "CSV" : request.format().toUpperCase();
        if (!format.equals("CSV") && !format.equals("PDF")) {
            throw new ApiException("Format must be CSV or PDF", HttpStatus.BAD_REQUEST);
        }
        String csv = buildCsv(orgId, type, start, end);
        FinancialReport report = new FinancialReport();
        report.organizationId = orgId;
        report.reportType = type;
        report.title = type.replace('_', ' ') + " (" + start + " to " + end + ")";
        report.periodStart = start;
        report.periodEnd = end;
        report.format = format;
        report.content = csv;
        report.parameters = "{\"from\":\"" + start + "\",\"to\":\"" + end + "\"}";
        report.generatedBy = generatedBy;
        report = reportRepository.save(report);
        return toDto(report);
    }

    public List<ReportDtos.ReportDto> list(UUID requestedOrgId) {
        UUID orgId = tenantService.resolve(requestedOrgId);
        return reportRepository.findByOrganizationIdOrderByGeneratedAtDesc(orgId).stream().map(this::toDto).toList();
    }

    public FinancialReport get(UUID requestedOrgId, UUID reportId) {
        UUID orgId = tenantService.resolve(requestedOrgId);
        FinancialReport report = reportRepository.findById(reportId)
                .orElseThrow(() -> new ApiException("Report not found", HttpStatus.NOT_FOUND));
        if (!report.organizationId.equals(orgId)) {
            throw new ApiException("Report is outside your organization", HttpStatus.FORBIDDEN);
        }
        return report;
    }

    public byte[] download(UUID requestedOrgId, UUID reportId) {
        return render(get(requestedOrgId, reportId));
    }

    /**
     * Renders a report file without relying on the security context. Used by scheduled email delivery.
     */
    public byte[] renderForDelivery(UUID reportId) {
        FinancialReport report = reportRepository.findById(reportId)
                .orElseThrow(() -> new ApiException("Report not found", HttpStatus.NOT_FOUND));
        return render(report);
    }

    private byte[] render(FinancialReport report) {
        if (report.format.equals("CSV")) return report.content.getBytes(java.nio.charset.StandardCharsets.UTF_8);
        try (ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            Document document = new Document();
            PdfWriter.getInstance(document, output);
            document.open();
            document.add(new Paragraph(report.title));
            document.add(new Paragraph("Generated: " + report.generatedAt));
            for (String line : report.content.split("\n")) {
                document.add(new Paragraph(line));
            }
            document.close();
            return output.toByteArray();
        } catch (Exception ex) {
            throw new ApiException("PDF generation failed: " + ex.getMessage(), HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    private String buildCsv(UUID orgId, String type, LocalDate from, LocalDate to) {
        StringBuilder csv = new StringBuilder("section,key,value,currency\n");
        switch (type) {
            case "MONTHLY_SPEND" -> {
                AnalyticsDtos.Summary summary = analyticsService.summary(orgId, from, to, null, null, null, null, null, null);
                csv.append("summary,total_cost,").append(summary.totalCost()).append(",USD\n");
                csv.append("summary,record_count,").append(summary.recordCount()).append(",\n");
                for (AnalyticsDtos.DailyPoint day : analyticsService.daily(orgId, from, to, null, null, null, null, null, null)) {
                    csv.append("daily,").append(day.date()).append(",").append(day.amount()).append(",USD\n");
                }
            }
            case "DEPARTMENT_EXPENDITURE" -> breakdownRows(csv, "department",
                    analyticsService.breakdown(orgId, "department", from, to, null, null, null, null, null, null));
            case "PROJECT_COST" -> breakdownRows(csv, "project",
                    analyticsService.breakdown(orgId, "project", from, to, null, null, null, null, null, null));
            case "PROVIDER_COMPARISON" -> breakdownRows(csv, "provider",
                    analyticsService.breakdown(orgId, "provider", from, to, null, null, null, null, null, null));
            case "BUDGET_VARIANCE" -> {
                for (Budget budget : budgetRepository.findByOrganizationId(orgId)) {
                    BudgetDtos.ConsumptionDto consumption = budgetService.consumption(orgId, budget.id);
                    csv.append("budget,").append(budget.name).append(",budget=").append(consumption.budgetAmount())
                            .append(";consumed=").append(consumption.consumed()).append(";variance=")
                            .append(consumption.variance()).append(",USD\n");
                }
            }
            case "FORECAST" -> {
                for (ForecastDtos.ForecastDto forecast : forecastService.list(orgId)) {
                    csv.append("forecast,").append(forecast.periodStart()).append(",forecast=")
                            .append(forecast.forecastAmount()).append(";lower=").append(forecast.lowerBound())
                            .append(";upper=").append(forecast.upperBound()).append(",USD\n");
                }
            }
            case "OPTIMIZATION" -> {
                optimizationService.list(orgId, PageRequest.of(0, 1000)).content().forEach(r ->
                        csv.append("recommendation,").append(r.resourceId() == null ? r.type() : r.resourceId())
                                .append(",savings=").append(r.estimatedSavings()).append(";status=")
                                .append(r.status()).append(",USD\n"));
            }
            default -> throw new ApiException("Unsupported report type: " + type, HttpStatus.BAD_REQUEST);
        }
        return csv.toString();
    }

    private void breakdownRows(StringBuilder csv, String section, List<AnalyticsDtos.BreakdownItem> items) {
        for (AnalyticsDtos.BreakdownItem item : items) {
            csv.append(section).append(",").append(item.label().replace(",", " ")).append(",")
                    .append(item.amount()).append(",USD\n");
        }
    }

    private ReportDtos.ReportDto toDto(FinancialReport report) {
        return new ReportDtos.ReportDto(report.id, report.reportType, report.title, report.periodStart,
                report.periodEnd, report.format, report.generatedAt);
    }
}
