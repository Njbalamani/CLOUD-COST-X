package com.cloudcostx.ingestion.controller;

import com.cloudcostx.common.dto.PageResponse;
import com.cloudcostx.ingestion.domain.BillingImportJob;
import com.cloudcostx.ingestion.dto.BillingImportDtos;
import com.cloudcostx.ingestion.service.BillingImportService;
import com.cloudcostx.security.CurrentUser;
import com.cloudcostx.security.TenantService;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.UUID;

@RestController
@RequestMapping("/v1/ingestion")
public class IngestionController {
    private final BillingImportService service;
    private final TenantService tenantService;

    public IngestionController(BillingImportService service, TenantService tenantService) {
        this.service = service;
        this.tenantService = tenantService;
    }

    @PostMapping("/import")
    @PreAuthorize("hasAuthority('COST_WRITE')")
    public BillingImportDtos.ImportJobDto importCsv(
            @RequestHeader(value = "X-Organization-Id", required = false) UUID orgId,
            @RequestParam UUID accountId,
            @RequestParam(required = false, defaultValue = "PROVIDER") String dataMode,
            @RequestParam("file") MultipartFile file) {
        UUID resolved = tenantService.resolve(orgId);
        BillingImportJob job = service.importCsv(resolved, accountId, file, dataMode, CurrentUser.userId());
        return new BillingImportDtos.ImportJobDto(job.id, job.cloudAccount == null ? null : job.cloudAccount.id,
                job.fileName, job.source, job.dataMode, job.status, job.totalRows, job.importedRows,
                job.duplicateRows, job.failedRows, job.startedAt, job.completedAt, job.message,
                job.attempt, job.dateFrom, job.dateTo);
    }

    @GetMapping("/jobs")
    @PreAuthorize("hasAuthority('COST_READ')")
    public PageResponse<BillingImportDtos.ImportJobDto> jobs(
            @RequestHeader(value = "X-Organization-Id", required = false) UUID orgId,
            @PageableDefault(size = 25) Pageable pageable) {
        UUID resolved = tenantService.resolve(orgId);
        return service.history(resolved, pageable);
    }

    @PostMapping("/jobs/{jobId}/retry")
    @PreAuthorize("hasAuthority('COST_WRITE')")
    public BillingImportDtos.ImportJobDto retry(
            @RequestHeader(value = "X-Organization-Id", required = false) UUID orgId,
            @PathVariable UUID jobId) {
        UUID resolved = tenantService.resolve(orgId);
        BillingImportJob job = service.retry(resolved, jobId);
        return new BillingImportDtos.ImportJobDto(job.id, job.cloudAccount == null ? null : job.cloudAccount.id,
                job.fileName, job.source, job.dataMode, job.status, job.totalRows, job.importedRows,
                job.duplicateRows, job.failedRows, job.startedAt, job.completedAt, job.message,
                job.attempt, job.dateFrom, job.dateTo);
    }
}
