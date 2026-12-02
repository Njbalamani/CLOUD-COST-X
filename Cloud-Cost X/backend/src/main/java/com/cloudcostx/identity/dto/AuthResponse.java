package com.cloudcostx.identity.dto;

import java.util.List;
import java.util.UUID;

public record AuthResponse(
        String accessToken,
        String refreshToken,
        String tokenType,
        int expiresIn,
        UserInfo user,
        List<OrganizationSummary> organizations,
        UUID activeOrganizationId
) {
    public record UserInfo(UUID id, String email, String fullName, boolean superAdmin) {}
}
