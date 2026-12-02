package com.cloudcostx.dashboard.controller;

import com.cloudcostx.dashboard.dto.DashboardDtos;
import com.cloudcostx.dashboard.service.DashboardService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.UUID;

@RestController
@RequestMapping("/v1/dashboard")
public class DashboardController {
    private final DashboardService service;

    public DashboardController(DashboardService service) {
        this.service = service;
    }

    @GetMapping("/executive")
    @PreAuthorize("hasAuthority('COST_READ')")
    public DashboardDtos.DashboardDto executive(
            @RequestHeader(value = "X-Organization-Id", required = false) UUID orgId,
            @RequestParam(required = false) LocalDate from,
            @RequestParam(required = false) LocalDate to) {
        return service.executive(orgId, from, to);
    }
}
