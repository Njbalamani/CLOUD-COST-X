package com.cloudcostx.export.controller;

import com.cloudcostx.export.domain.DataExport;
import com.cloudcostx.export.dto.ExportDtos;
import com.cloudcostx.export.service.ExportService;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/v1/exports")
public class ExportController {
    private final ExportService service;

    public ExportController(ExportService service) {
        this.service = service;
    }

    @GetMapping("/datasets")
    @PreAuthorize("hasAuthority('EXPORT_READ')")
    public List<ExportDtos.DatasetDto> datasets(
            @RequestHeader(value = "X-Organization-Id", required = false) UUID orgId) {
        return service.datasets(orgId);
    }

    @GetMapping
    @PreAuthorize("hasAuthority('EXPORT_READ')")
    public List<ExportDtos.ExportDto> list(
            @RequestHeader(value = "X-Organization-Id", required = false) UUID orgId) {
        return service.list(orgId);
    }

    @PostMapping
    @PreAuthorize("hasAuthority('EXPORT_WRITE')")
    public ExportDtos.ExportDto create(
            @RequestHeader(value = "X-Organization-Id", required = false) UUID orgId,
            @RequestBody ExportDtos.ExportRequest request) {
        return service.createExport(orgId, request);
    }

    @GetMapping("/{exportId}/download")
    @PreAuthorize("hasAuthority('EXPORT_READ')")
    public ResponseEntity<byte[]> download(
            @RequestHeader(value = "X-Organization-Id", required = false) UUID orgId,
            @PathVariable UUID exportId) {
        DataExport export = service.get(orgId, exportId);
        byte[] content = service.download(orgId, exportId);
        MediaType type = switch (export.format) {
            case "JSON" -> MediaType.APPLICATION_JSON;
            case "XLS" -> MediaType.parseMediaType("application/vnd.ms-excel");
            default -> MediaType.parseMediaType("text/csv");
        };
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + export.fileName + "\"")
                .contentType(type)
                .body(content);
    }
}
