package com.cloudcostx.compliance.controller;

import com.cloudcostx.compliance.dto.ComplianceDtos;
import com.cloudcostx.compliance.service.ComplianceService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/v1/compliance")
public class ComplianceController {
    private final ComplianceService service;

    public ComplianceController(ComplianceService service) {
        this.service = service;
    }

    @GetMapping("/status")
    @PreAuthorize("hasAuthority('AUDIT_READ')")
    public ComplianceDtos.ComplianceDto status(
            @RequestHeader(value = "X-Organization-Id", required = false) UUID orgId) {
        return service.status(orgId);
    }
}
