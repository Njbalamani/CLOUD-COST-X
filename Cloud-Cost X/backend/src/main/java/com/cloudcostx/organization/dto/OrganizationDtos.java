package com.cloudcostx.organization.dto;

import com.cloudcostx.identity.domain.PlatformRole;
import java.math.BigDecimal;
import java.util.UUID;

public final class OrganizationDtos {
    private OrganizationDtos() {}

    public record OrganizationUpdateRequest(String name, String description, String defaultCurrency) {}
    public record DepartmentRequest(String name, String code, String description) {}
    public record CostCenterRequest(String name, String code, UUID departmentId) {}
    public record ProjectRequest(String name, String code, UUID departmentId, UUID costCenterId) {}
    public record TeamRequest(String name, String description, UUID leadUserId) {}
    public record TeamMemberRequest(UUID userId, String memberRole) {}
    public record InvitationRequest(String email, PlatformRole role) {}
    public record CreatedResponse(UUID id) {}

    public record OrganizationDto(UUID id, String name, String slug, String description,
                                  String defaultCurrency, boolean active) {}
    public record DepartmentDto(UUID id, String name, String code, String description, boolean active) {}
    public record CostCenterDto(UUID id, String name, String code, UUID departmentId, boolean active) {}
    public record ProjectDto(UUID id, String name, String code, UUID departmentId, UUID costCenterId, boolean active) {}
    public record TeamDto(UUID id, String name, String description, UUID leadUserId) {}
    public record TeamMemberDto(UUID id, UUID userId, String email, String fullName, String memberRole) {}
    public record UserDto(UUID id, String email, String fullName, boolean active, PlatformRole role) {}
    public record InvitationDto(UUID id, String email, PlatformRole role, java.time.Instant expiresAt,
                                java.time.Instant acceptedAt) {}
}
