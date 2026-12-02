package com.cloudcostx.security;

import com.cloudcostx.common.exception.ApiException;
import com.cloudcostx.organization.domain.OrganizationMembership;
import com.cloudcostx.identity.domain.User;
import com.cloudcostx.identity.repository.UserRepository;
import com.cloudcostx.organization.repository.OrganizationMembershipRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

@Service
public class TenantService {
    private final OrganizationMembershipRepository membershipRepository;
    private final UserRepository userRepository;

    public TenantService(OrganizationMembershipRepository membershipRepository, UserRepository userRepository) {
        this.membershipRepository = membershipRepository;
        this.userRepository = userRepository;
    }

    public UUID resolve(UUID requestedOrgId) {
        AuthenticatedUser user = CurrentUser.get();
        if (requestedOrgId != null) {
            requireMember(user, requestedOrgId);
            return requestedOrgId;
        }
        if (user.organizationId() != null) return user.organizationId();
        List<OrganizationMembership> memberships = membershipRepository.findByUserIdAndActiveTrue(user.userId());
        if (memberships.isEmpty()) {
            throw new ApiException("User is not assigned to any organization", HttpStatus.FORBIDDEN);
        }
        return memberships.get(0).organization.id;
    }

    public void requireMember(UUID organizationId) {
        requireMember(CurrentUser.get(), organizationId);
    }

    private void requireMember(AuthenticatedUser user, UUID organizationId) {
        if (user.superAdmin()) return;
        if (organizationId == null) {
            throw new ApiException("Organization context is required", HttpStatus.BAD_REQUEST);
        }
        if (user.organizationId() != null && user.organizationId().equals(organizationId)) return;
        if (!membershipRepository.existsByOrganizationIdAndUserId(organizationId, user.userId())) {
            throw new ApiException("Access to this organization is denied", HttpStatus.FORBIDDEN);
        }
    }

    public AuthenticatedUser refreshPrincipal(AuthenticatedUser principal, UUID organizationId) {
        User user = userRepository.findById(principal.userId())
                .orElseThrow(() -> new ApiException("User not found", HttpStatus.UNAUTHORIZED));
        if (!user.active) throw new ApiException("User account is disabled", HttpStatus.UNAUTHORIZED);
        List<OrganizationMembership> memberships = membershipRepository.findByUserIdAndActiveTrue(user.id);
        UUID effectiveOrg = organizationId == null ? principal.organizationId() : organizationId;
        if (effectiveOrg != null && !principal.superAdmin() && !memberships.stream()
                .anyMatch(m -> m.organization.id.equals(effectiveOrg))) {
            throw new ApiException("Access to this organization is denied", HttpStatus.FORBIDDEN);
        }
        var roles = memberships.stream()
                .filter(m -> effectiveOrg == null || m.organization.id.equals(effectiveOrg))
                .map(m -> m.role).collect(java.util.stream.Collectors.toSet());
        return new AuthenticatedUser(user.id, user.email, effectiveOrg, roles, user.superAdmin);
    }
}
