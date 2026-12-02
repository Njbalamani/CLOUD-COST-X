package com.cloudcostx.reporting.controller;

import com.cloudcostx.reporting.dto.ReportDtos;
import com.cloudcostx.reporting.service.ReportService;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/v1/reports")
public class ReportController {
    private final ReportService service;

    public ReportController(ReportService service) {
        this.service = service;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('REPORT_READ')")
    public List<ReportDtos.ReportDto> list(
            @RequestHeader(value = "X-Organization-Id", required = false) UUID orgId) {
        return service.list(orgId);
    }

    @PostMapping("/generate")
    @PreAuthorize("hasAuthority('REPORT_WRITE')")
    public ReportDtos.ReportDto generate(
            @RequestHeader(value = "X-Organization-Id", required = false) UUID orgId,
            @Valid @RequestBody ReportDtos.GenerateRequest request) {
        return service.generate(orgId, request);
    }

    @GetMapping("/{reportId}/download")
    @PreAuthorize("hasAuthority('REPORT_READ')")
    public ResponseEntity<byte[]> download(
            @RequestHeader(value = "X-Organization-Id", required = false) UUID orgId,
            @PathVariable UUID reportId) {
        var report = service.get(orgId, reportId);
        byte[] bytes = service.download(orgId, reportId);
        String contentType = report.format.equals("PDF") ? MediaType.APPLICATION_PDF_VALUE : "text/csv";
        String extension = report.format.equals("PDF") ? "pdf" : "csv";
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + report.id + "." + extension + "\"")
                .contentType(MediaType.parseMediaType(contentType))
                .body(bytes);
    }
}
