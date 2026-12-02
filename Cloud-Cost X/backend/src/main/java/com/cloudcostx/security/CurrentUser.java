package com.cloudcostx.security;

import org.springframework.security.core.context.SecurityContextHolder;

public final class CurrentUser {
    private CurrentUser() {}

    public static AuthenticatedUser get() {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof AuthenticatedUser user)) {
            throw new org.springframework.security.access.AccessDeniedException("No authenticated user");
        }
        return user;
    }

    public static java.util.UUID organizationId() {
        java.util.UUID id = get().organizationId();
        if (id == null) throw new com.cloudcostx.common.exception.ApiException(
                "No organization selected", org.springframework.http.HttpStatus.BAD_REQUEST);
        return id;
    }

    public static java.util.UUID userId() {
        return get().userId();
    }
}
