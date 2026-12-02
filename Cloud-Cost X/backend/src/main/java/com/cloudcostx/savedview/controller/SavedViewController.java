package com.cloudcostx.savedview.controller;

import com.cloudcostx.savedview.dto.SavedViewDtos;
import com.cloudcostx.savedview.service.SavedViewService;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/v1/saved-views")
public class SavedViewController {
    private final SavedViewService service;

    public SavedViewController(SavedViewService service) {
        this.service = service;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('SAVED_VIEW_READ')")
    public List<SavedViewDtos.SavedViewDto> list(
            @RequestHeader(value = "X-Organization-Id", required = false) UUID orgId,
            @RequestParam(required = false) String resourceType) {
        return service.list(orgId, resourceType);
    }

    @PostMapping
    @PreAuthorize("hasAuthority('SAVED_VIEW_WRITE')")
    public SavedViewDtos.SavedViewDto create(
            @RequestHeader(value = "X-Organization-Id", required = false) UUID orgId,
            @Valid @RequestBody SavedViewDtos.SavedViewRequest request) {
        return service.create(orgId, request);
    }

    @PutMapping("/{viewId}")
    @PreAuthorize("hasAuthority('SAVED_VIEW_WRITE')")
    public SavedViewDtos.SavedViewDto update(
            @RequestHeader(value = "X-Organization-Id", required = false) UUID orgId,
            @PathVariable UUID viewId,
            @Valid @RequestBody SavedViewDtos.SavedViewRequest request) {
        return service.update(orgId, viewId, request);
    }

    @PostMapping("/{viewId}/default")
    @PreAuthorize("hasAuthority('SAVED_VIEW_WRITE')")
    public SavedViewDtos.SavedViewDto setDefault(
            @RequestHeader(value = "X-Organization-Id", required = false) UUID orgId,
            @PathVariable UUID viewId) {
        return service.setDefault(orgId, viewId);
    }

    @DeleteMapping("/{viewId}")
    @PreAuthorize("hasAuthority('SAVED_VIEW_WRITE')")
    public void delete(
            @RequestHeader(value = "X-Organization-Id", required = false) UUID orgId,
            @PathVariable UUID viewId) {
        service.delete(orgId, viewId);
    }
}
