package com.cloudcostx.identity.service;

import com.cloudcostx.common.audit.AuditService;
import com.cloudcostx.common.dto.PageResponse;
import com.cloudcostx.common.exception.ApiException;
import com.cloudcostx.organization.domain.OrganizationMembership;
import com.cloudcostx.identity.domain.PlatformRole;
import com.cloudcostx.identity.domain.User;
import com.cloudcostx.identity.dto.UserDtos;
import com.cloudcostx.identity.repository.UserRepository;
import com.cloudcostx.organization.domain.Organization;
import com.cloudcostx.organization.dto.OrganizationDtos;
import com.cloudcostx.organization.repository.OrganizationMembershipRepository;
import com.cloudcostx.organization.repository.OrganizationRepository;
import com.cloudcostx.security.TenantService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class UserManagementService {
    private final UserRepository userRepository;
    private final OrganizationRepository organizationRepository;
    private final OrganizationMembershipRepository membershipRepository;
    private final PasswordEncoder passwordEncoder;
    private final TenantService tenantService;
    private final AuditService auditService;

    public UserManagementService(UserRepository userRepository, OrganizationRepository organizationRepository,
                                 OrganizationMembershipRepository membershipRepository, PasswordEncoder passwordEncoder,
                                 TenantService tenantService, AuditService auditService) {
        this.userRepository = userRepository;
        this.organizationRepository = organizationRepository;
        this.membershipRepository = membershipRepository;
        this.passwordEncoder = passwordEncoder;
        this.tenantService = tenantService;
        this.auditService = auditService;
    }

    public PageResponse<OrganizationDtos.UserDto> list(UUID requestedOrgId, Pageable pageable) {
        UUID orgId = tenantService.resolve(requestedOrgId);
        Page<OrganizationMembership> page = membershipRepository.findByOrganizationIdAndActiveTrue(orgId, pageable);
        return PageResponse.of(page.map(this::toDto));
    }

    @Transactional
    public OrganizationDtos.UserDto create(UUID requestedOrgId, UserDtos.CreateUserRequest request) {
        UUID orgId = tenantService.resolve(requestedOrgId);
        if (request.email() == null || request.password() == null || request.role() == null) {
            throw new ApiException("Email, password and role are required", HttpStatus.BAD_REQUEST);
        }
        if (userRepository.existsByEmailIgnoreCase(request.email())) {
            throw new ApiException("Email already registered", HttpStatus.CONFLICT);
        }
        User user = new User();
        user.email = request.email().toLowerCase();
        user.fullName = request.fullName() == null ? request.email() : request.fullName();
        user.passwordHash = passwordEncoder.encode(request.password());
        user = userRepository.save(user);
        OrganizationMembership membership = new OrganizationMembership();
        membership.organization = organizationRepository.getReferenceById(orgId);
        membership.user = user;
        membership.role = request.role();
        membershipRepository.save(membership);
        auditService.log("USER_CREATED", "USER", user.id.toString(), user.email);
        return new OrganizationDtos.UserDto(user.id, user.email, user.fullName, user.active, membership.role);
    }

    @Transactional
    public OrganizationDtos.UserDto changeRole(UUID requestedOrgId, UUID userId, UserDtos.RoleUpdateRequest request) {
        UUID orgId = tenantService.resolve(requestedOrgId);
        OrganizationMembership membership = membershipRepository.findByOrganizationIdAndUserId(orgId, userId)
                .orElseThrow(() -> new ApiException("Membership not found", HttpStatus.NOT_FOUND));
        membership.role = request.role();
        membershipRepository.save(membership);
        auditService.log("USER_ROLE_CHANGED", "USER", userId.toString(), request.role().name());
        return toDto(membership);
    }

    @Transactional
    public OrganizationDtos.UserDto setActive(UUID requestedOrgId, UUID userId, UserDtos.ActiveUpdateRequest request) {
        UUID orgId = tenantService.resolve(requestedOrgId);
        OrganizationMembership membership = membershipRepository.findByOrganizationIdAndUserId(orgId, userId)
                .orElseThrow(() -> new ApiException("Membership not found", HttpStatus.NOT_FOUND));
        membership.active = request.active();
        membershipRepository.save(membership);
        User user = membership.user;
        user.active = request.active();
        userRepository.save(user);
        auditService.log(request.active() ? "USER_ACTIVATED" : "USER_DEACTIVATED", "USER", userId.toString(), user.email);
        return toDto(membership);
    }

    private OrganizationDtos.UserDto toDto(OrganizationMembership membership) {
        return new OrganizationDtos.UserDto(membership.user.id, membership.user.email,
                membership.user.fullName, membership.user.active, membership.role);
    }
}
