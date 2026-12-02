package com.cloudcostx.chargeback.controller;

import com.cloudcostx.chargeback.dto.ChargebackDtos;
import com.cloudcostx.chargeback.service.ChargebackService;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/v1/chargeback")
public class ChargebackController {
    private final ChargebackService service;

    public ChargebackController(ChargebackService service) {
        this.service = service;
    }

    @GetMapping("/summary")
    @PreAuthorize("hasAuthority('CHARGEBACK_READ')")
    public ChargebackDtos.SummaryDto summary(
            @RequestHeader(value = "X-Organization-Id", required = false) UUID orgId,
            @RequestParam(defaultValue = "DEPARTMENT") String dimension,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return service.summary(orgId, dimension, from, to);
    }

    @GetMapping("/statements")
    @PreAuthorize("hasAuthority('CHARGEBACK_READ')")
    public List<ChargebackDtos.StatementDto> list(
            @RequestHeader(value = "X-Organization-Id", required = false) UUID orgId) {
        return service.list(orgId);
    }

    @PostMapping("/statements")
    @PreAuthorize("hasAuthority('CHARGEBACK_WRITE')")
    public ChargebackDtos.StatementDto generate(
            @RequestHeader(value = "X-Organization-Id", required = false) UUID orgId,
            @Valid @RequestBody ChargebackDtos.GenerateRequest request) {
        return service.generate(orgId, request);
    }

    @PostMapping("/statements/{statementId}/issue")
    @PreAuthorize("hasAuthority('CHARGEBACK_WRITE')")
    public ChargebackDtos.StatementDto issue(
            @RequestHeader(value = "X-Organization-Id", required = false) UUID orgId,
            @PathVariable UUID statementId) {
        return service.issue(orgId, statementId);
    }

    @GetMapping("/statements/{statementId}/download")
    @PreAuthorize("hasAuthority('CHARGEBACK_READ')")
    public ResponseEntity<byte[]> download(
            @RequestHeader(value = "X-Organization-Id", required = false) UUID orgId,
            @PathVariable UUID statementId) {
        byte[] bytes = service.download(orgId, statementId);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"chargeback-" + statementId + ".csv\"")
                .contentType(MediaType.parseMediaType("text/csv"))
                .body(bytes);
    }
}
