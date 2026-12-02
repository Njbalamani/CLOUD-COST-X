package com.cloudcostx.security;

import com.cloudcostx.identity.domain.Permission;
import com.cloudcostx.identity.domain.PlatformRole;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

public record AuthenticatedUser(
        UUID userId,
        String email,
        UUID organizationId,
        Set<PlatformRole> roles,
        boolean superAdmin
) {
    public Collection<GrantedAuthority> authorities() {
        Set<Permission> permissions = roles.stream()
                .flatMap(role -> com.cloudcostx.identity.domain.RolePermissions.forRole(role).stream())
                .collect(Collectors.toSet());
        if (superAdmin) permissions = java.util.EnumSet.allOf(com.cloudcostx.identity.domain.Permission.class);
        List<GrantedAuthority> authorities = permissions.stream()
                .map(p -> new SimpleGrantedAuthority(p.name()))
                .collect(Collectors.toCollection(java.util.ArrayList::new));
        roles.forEach(role -> authorities.add(new SimpleGrantedAuthority("ROLE_" + role.name())));
        if (superAdmin) authorities.add(new SimpleGrantedAuthority("ROLE_SUPER_ADMIN"));
        return authorities;
    }

    public boolean hasRole(PlatformRole role) {
        return superAdmin || roles.contains(role);
    }
}
