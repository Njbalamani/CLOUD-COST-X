package com.cloudcostx.identity.dto;

import com.cloudcostx.identity.domain.PlatformRole;

public final class UserDtos {
    private UserDtos() {}

    public record CreateUserRequest(String email, String fullName, String password, PlatformRole role) {}
    public record RoleUpdateRequest(PlatformRole role) {}
    public record ActiveUpdateRequest(boolean active) {}
}
