package com.cloudcostx.identity.controller;

import com.cloudcostx.common.dto.PageResponse;
import com.cloudcostx.identity.dto.UserDtos;
import com.cloudcostx.identity.service.UserManagementService;
import com.cloudcostx.organization.dto.OrganizationDtos;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/v1/organizations/{orgId}/users")
public class UserManagementController {
    private final UserManagementService service;

    public UserManagementController(UserManagementService service) {
        this.service = service;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('USER_READ')")
    public PageResponse<OrganizationDtos.UserDto> list(@PathVariable UUID orgId,
                                                       @PageableDefault(size = 25) Pageable pageable) {
        return service.list(orgId, pageable);
    }

    @PostMapping
    @PreAuthorize("hasAuthority('USER_WRITE')")
    public OrganizationDtos.UserDto create(@PathVariable UUID orgId,
                                           @Valid @RequestBody UserDtos.CreateUserRequest request) {
        return service.create(orgId, request);
    }

    @PatchMapping("/{userId}/role")
    @PreAuthorize("hasAuthority('USER_WRITE')")
    public OrganizationDtos.UserDto changeRole(@PathVariable UUID orgId, @PathVariable UUID userId,
                                               @Valid @RequestBody UserDtos.RoleUpdateRequest request) {
        return service.changeRole(orgId, userId, request);
    }

    @PatchMapping("/{userId}/active")
    @PreAuthorize("hasAuthority('USER_WRITE')")
    public OrganizationDtos.UserDto setActive(@PathVariable UUID orgId, @PathVariable UUID userId,
                                              @Valid @RequestBody UserDtos.ActiveUpdateRequest request) {
        return service.setActive(orgId, userId, request);
    }
}
