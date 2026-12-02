package com.cloudcostx.common.audit;

import com.cloudcostx.common.dto.PageResponse;
import com.cloudcostx.security.TenantService;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.UUID;

@RestController
@RequestMapping("/v1/audit")
public class AuditController {
    private final AuditService service;
    private final TenantService tenantService;

    public AuditController(AuditService service, TenantService tenantService) {
        this.service = service;
        this.tenantService = tenantService;
    }

    @GetMapping("/logs")
    @PreAuthorize("hasAuthority('AUDIT_READ')")
    public PageResponse<AuditDtos.LogDto> logs(
            @RequestHeader(value = "X-Organization-Id", required = false) UUID orgId,
            @RequestParam(required = false) String action,
            @RequestParam(required = false) String entityType,
            @RequestParam(required = false) LocalDate from,
            @RequestParam(required = false) LocalDate to,
            @PageableDefault(size = 50) Pageable pageable) {
        UUID resolvedOrgId = tenantService.resolve(orgId);
        return PageResponse.of(service.list(resolvedOrgId, pageable, action, entityType, from, to)
                .map(AuditDtos::from));
    }

    @GetMapping("/export.csv")
    @PreAuthorize("hasAuthority('AUDIT_READ')")
    public ResponseEntity<byte[]> export(
            @RequestHeader(value = "X-Organization-Id", required = false) UUID orgId,
            @RequestParam(required = false) String action,
            @RequestParam(required = false) String entityType,
            @RequestParam(required = false) LocalDate from,
            @RequestParam(required = false) LocalDate to) {
        UUID resolvedOrgId = tenantService.resolve(orgId);
        StringBuilder csv = new StringBuilder("id,created_at,user_email,action,entity_type,entity_id,details,ip_address\n");
        for (AuditLog log : service.export(resolvedOrgId, action, entityType, from, to)) {
            csv.append(csvField(log.id == null ? "" : log.id.toString())).append(',')
                    .append(csvField(log.createdAt == null ? "" : log.createdAt.toString())).append(',')
                    .append(csvField(log.userEmail)).append(',')
                    .append(csvField(log.action)).append(',')
                    .append(csvField(log.entityType)).append(',')
                    .append(csvField(log.entityId)).append(',')
                    .append(csvField(log.details)).append(',')
                    .append(csvField(log.ipAddress)).append('\n');
        }
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"cloudcostx-audit-log.csv\"")
                .contentType(MediaType.parseMediaType("text/csv"))
                .body(csv.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }

    private String csvField(String value) {
        if (value == null) return "";
        return "\"" + value.replace("\"", "\"\"") + "\"";
    }
}
