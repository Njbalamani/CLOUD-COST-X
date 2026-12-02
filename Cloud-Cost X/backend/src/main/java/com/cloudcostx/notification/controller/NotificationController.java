package com.cloudcostx.notification.controller;

import com.cloudcostx.common.dto.PageResponse;
import com.cloudcostx.notification.dto.NotificationDtos;
import com.cloudcostx.notification.service.NotificationService;
import com.cloudcostx.security.CurrentUser;
import com.cloudcostx.security.TenantService;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/v1/notifications")
public class NotificationController {
    private final NotificationService service;
    private final TenantService tenantService;

    public NotificationController(NotificationService service, TenantService tenantService) {
        this.service = service;
        this.tenantService = tenantService;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('NOTIFICATION_READ')")
    public PageResponse<NotificationDtos.NotificationDto> list(@RequestHeader(value = "X-Organization-Id", required = false) UUID orgId,
                                                               @PageableDefault(size = 25) Pageable pageable) {
        UUID resolved = tenantService.resolve(orgId);
        return service.organizationNotifications(resolved, pageable);
    }

    @GetMapping("/mine")
    @PreAuthorize("isAuthenticated()")
    public PageResponse<NotificationDtos.NotificationDto> mine(
            @RequestHeader(value = "X-Organization-Id", required = false) UUID orgId,
            @PageableDefault(size = 25) Pageable pageable) {
        UUID resolved = tenantService.resolve(orgId);
        return service.myNotifications(resolved, CurrentUser.userId(), pageable);
    }

    @GetMapping("/unread-count")
    @PreAuthorize("isAuthenticated()")
    public Map<String, Long> unreadCount(@RequestHeader(value = "X-Organization-Id", required = false) UUID orgId) {
        UUID resolved = tenantService.resolve(orgId);
        return Map.of("count", service.unreadCount(resolved, CurrentUser.userId()));
    }

    @PatchMapping("/{id}/read")
    @PreAuthorize("isAuthenticated()")
    public void markRead(@RequestHeader(value = "X-Organization-Id", required = false) UUID orgId,
                         @PathVariable UUID id) {
        UUID resolved = tenantService.resolve(orgId);
        service.markRead(resolved, CurrentUser.userId(), id);
    }
}
