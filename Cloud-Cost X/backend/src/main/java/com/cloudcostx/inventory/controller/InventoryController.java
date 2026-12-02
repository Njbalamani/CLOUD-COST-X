package com.cloudcostx.inventory.controller;

import com.cloudcostx.common.dto.PageResponse;
import com.cloudcostx.inventory.dto.InventoryDtos;
import com.cloudcostx.inventory.service.InventoryService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/v1/resources")
public class InventoryController {
    private final InventoryService service;

    public InventoryController(InventoryService service) {
        this.service = service;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('RESOURCE_READ')")
    public PageResponse<InventoryDtos.ResourceDto> list(
            @RequestHeader(value = "X-Organization-Id", required = false) UUID orgId,
            @RequestParam(required = false) String provider,
            @RequestParam(required = false) String region,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String projectId,
            @RequestParam(required = false) String search,
            @PageableDefault(size = 25) Pageable pageable) {
        return service.list(orgId, provider, region, category, projectId, search, pageable);
    }

    @GetMapping("/{resourceId}")
    @PreAuthorize("hasAuthority('RESOURCE_READ')")
    public InventoryDtos.ResourceDto get(@RequestHeader(value = "X-Organization-Id", required = false) UUID orgId,
                                         @PathVariable UUID resourceId) {
        return service.get(orgId, resourceId);
    }

    @PostMapping
    @PreAuthorize("hasAuthority('RESOURCE_WRITE')")
    public InventoryDtos.ResourceDto register(@RequestHeader(value = "X-Organization-Id", required = false) UUID orgId,
                                              @Valid @RequestBody InventoryDtos.ResourceRequest request) {
        return service.register(orgId, request);
    }

    @GetMapping("/{resourceId}/history")
    @PreAuthorize("hasAuthority('RESOURCE_READ')")
    public List<InventoryDtos.HistoryDto> history(
            @RequestHeader(value = "X-Organization-Id", required = false) UUID orgId,
            @PathVariable UUID resourceId) {
        return service.history(orgId, resourceId);
    }
}
