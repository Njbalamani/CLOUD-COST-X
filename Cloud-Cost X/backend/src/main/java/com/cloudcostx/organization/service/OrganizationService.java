package com.cloudcostx.organization.service;

import com.cloudcostx.common.audit.AuditService;
import com.cloudcostx.common.exception.ApiException;
import com.cloudcostx.organization.domain.OrganizationMembership;
import com.cloudcostx.identity.domain.PlatformRole;
import com.cloudcostx.identity.domain.User;
import com.cloudcostx.identity.repository.UserRepository;
import com.cloudcostx.organization.domain.*;
import com.cloudcostx.organization.dto.OrganizationDtos;
import com.cloudcostx.organization.repository.*;
import com.cloudcostx.security.CurrentUser;
import com.cloudcostx.security.TenantService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;

@Service
public class OrganizationService {
    private final OrganizationRepository organizationRepository;
    private final OrganizationMembershipRepository membershipRepository;
    private final DepartmentRepository departmentRepository;
    private final CostCenterRepository costCenterRepository;
    private final ProjectRepository projectRepository;
    private final TeamRepository teamRepository;
    private final TeamMemberRepository teamMemberRepository;
    private final InvitationRepository invitationRepository;
    private final UserRepository userRepository;
    private final TenantService tenantService;
    private final AuditService auditService;

    public OrganizationService(OrganizationRepository organizationRepository,
                               OrganizationMembershipRepository membershipRepository,
                               DepartmentRepository departmentRepository, CostCenterRepository costCenterRepository,
                               ProjectRepository projectRepository, TeamRepository teamRepository,
                               TeamMemberRepository teamMemberRepository, InvitationRepository invitationRepository,
                               UserRepository userRepository, TenantService tenantService, AuditService auditService) {
        this.organizationRepository = organizationRepository;
        this.membershipRepository = membershipRepository;
        this.departmentRepository = departmentRepository;
        this.costCenterRepository = costCenterRepository;
        this.projectRepository = projectRepository;
        this.teamRepository = teamRepository;
        this.teamMemberRepository = teamMemberRepository;
        this.invitationRepository = invitationRepository;
        this.userRepository = userRepository;
        this.tenantService = tenantService;
        this.auditService = auditService;
    }

    public List<OrganizationDtos.OrganizationDto> myOrganizations() {
        var user = CurrentUser.get();
        if (user.superAdmin()) {
            return organizationRepository.findAll().stream().map(this::toDto).toList();
        }
        return membershipRepository.findByUserIdAndActiveTrue(user.userId()).stream()
                .map(m -> toDto(m.organization)).toList();
    }

    public OrganizationDtos.OrganizationDto get(UUID requestedOrgId) {
        UUID orgId = tenantService.resolve(requestedOrgId);
        return organizationRepository.findById(orgId).map(this::toDto)
                .orElseThrow(() -> new ApiException("Organization not found", HttpStatus.NOT_FOUND));
    }

    @Transactional
    public OrganizationDtos.OrganizationDto update(UUID requestedOrgId, OrganizationDtos.OrganizationUpdateRequest request) {
        UUID orgId = tenantService.resolve(requestedOrgId);
        Organization org = organizationRepository.findById(orgId)
                .orElseThrow(() -> new ApiException("Organization not found", HttpStatus.NOT_FOUND));
        if (request.name() != null) org.name = request.name();
        if (request.description() != null) org.description = request.description();
        if (request.defaultCurrency() != null) {
            validateCurrency(request.defaultCurrency());
            org.defaultCurrency = request.defaultCurrency().toUpperCase();
        }
        organizationRepository.save(org);
        auditService.log("ORGANIZATION_UPDATED", "ORGANIZATION", orgId.toString(), org.name);
        return toDto(org);
    }

    public List<OrganizationDtos.DepartmentDto> departments(UUID requestedOrgId) {
        UUID orgId = tenantService.resolve(requestedOrgId);
        return departmentRepository.findByOrganizationId(orgId).stream().map(d ->
                new OrganizationDtos.DepartmentDto(d.id, d.name, d.code, d.description, d.active)).toList();
    }

    @Transactional
    public OrganizationDtos.CreatedResponse createDepartment(UUID requestedOrgId, OrganizationDtos.DepartmentRequest request) {
        UUID orgId = tenantService.resolve(requestedOrgId);
        require(request.name() != null && !request.name().isBlank(), "Department name is required");
        require(request.code() != null && !request.code().isBlank(), "Department code is required");
        if (departmentRepository.existsByOrganizationIdAndCodeIgnoreCase(orgId, request.code())) {
            throw new ApiException("Department code already exists", HttpStatus.CONFLICT);
        }
        Department d = new Department();
        d.organization = organizationRepository.getReferenceById(orgId);
        d.name = request.name();
        d.code = request.code().toUpperCase();
        d.description = request.description();
        d = departmentRepository.save(d);
        auditService.log("DEPARTMENT_CREATED", "DEPARTMENT", d.id.toString(), d.name);
        return new OrganizationDtos.CreatedResponse(d.id);
    }

    public List<OrganizationDtos.CostCenterDto> costCenters(UUID requestedOrgId) {
        UUID orgId = tenantService.resolve(requestedOrgId);
        return costCenterRepository.findByOrganizationId(orgId).stream().map(c ->
                new OrganizationDtos.CostCenterDto(c.id, c.name, c.code,
                        c.department == null ? null : c.department.id, c.active)).toList();
    }

    @Transactional
    public OrganizationDtos.CreatedResponse createCostCenter(UUID requestedOrgId, OrganizationDtos.CostCenterRequest request) {
        UUID orgId = tenantService.resolve(requestedOrgId);
        require(request.name() != null && request.code() != null, "Name and code are required");
        CostCenter c = new CostCenter();
        c.organization = organizationRepository.getReferenceById(orgId);
        if (request.departmentId() != null) c.department = departmentRepository.findByOrganizationIdAndId(orgId, request.departmentId())
                .orElseThrow(() -> new ApiException("Department not found", HttpStatus.NOT_FOUND));
        c.name = request.name();
        c.code = request.code().toUpperCase();
        c = costCenterRepository.save(c);
        auditService.log("COST_CENTER_CREATED", "COST_CENTER", c.id.toString(), c.name);
        return new OrganizationDtos.CreatedResponse(c.id);
    }

    public List<OrganizationDtos.ProjectDto> projects(UUID requestedOrgId) {
        UUID orgId = tenantService.resolve(requestedOrgId);
        return projectRepository.findByOrganizationId(orgId).stream().map(p ->
                new OrganizationDtos.ProjectDto(p.id, p.name, p.code,
                        p.department == null ? null : p.department.id,
                        p.costCenter == null ? null : p.costCenter.id, p.active)).toList();
    }

    @Transactional
    public OrganizationDtos.CreatedResponse createProject(UUID requestedOrgId, OrganizationDtos.ProjectRequest request) {
        UUID orgId = tenantService.resolve(requestedOrgId);
        require(request.name() != null && request.code() != null, "Name and code are required");
        Project p = new Project();
        p.organization = organizationRepository.getReferenceById(orgId);
        if (request.departmentId() != null) p.department = departmentRepository.findByOrganizationIdAndId(orgId, request.departmentId())
                .orElseThrow(() -> new ApiException("Department not found", HttpStatus.NOT_FOUND));
        if (request.costCenterId() != null) p.costCenter = costCenterRepository.findByOrganizationIdAndId(orgId, request.costCenterId())
                .orElseThrow(() -> new ApiException("Cost center not found", HttpStatus.NOT_FOUND));
        p.name = request.name();
        p.code = request.code().toUpperCase();
        p = projectRepository.save(p);
        auditService.log("PROJECT_CREATED", "PROJECT", p.id.toString(), p.name);
        return new OrganizationDtos.CreatedResponse(p.id);
    }

    public List<OrganizationDtos.TeamDto> teams(UUID requestedOrgId) {
        UUID orgId = tenantService.resolve(requestedOrgId);
        return teamRepository.findByOrganizationId(orgId).stream().map(t ->
                new OrganizationDtos.TeamDto(t.id, t.name, t.description, t.lead == null ? null : t.lead.id)).toList();
    }

    @Transactional
    public OrganizationDtos.CreatedResponse createTeam(UUID requestedOrgId, OrganizationDtos.TeamRequest request) {
        UUID orgId = tenantService.resolve(requestedOrgId);
        require(request.name() != null && !request.name().isBlank(), "Team name is required");
        Team t = new Team();
        t.organization = organizationRepository.getReferenceById(orgId);
        t.name = request.name();
        t.description = request.description();
        if (request.leadUserId() != null) t.lead = userRepository.getReferenceById(request.leadUserId());
        t = teamRepository.save(t);
        auditService.log("TEAM_CREATED", "TEAM", t.id.toString(), t.name);
        return new OrganizationDtos.CreatedResponse(t.id);
    }

    public List<OrganizationDtos.TeamMemberDto> teamMembers(UUID requestedOrgId, UUID teamId) {
        UUID orgId = tenantService.resolve(requestedOrgId);
        Team team = teamRepository.findById(teamId)
                .orElseThrow(() -> new ApiException("Team not found", HttpStatus.NOT_FOUND));
        require(team.organization.id.equals(orgId), "Team is outside your organization");
        return teamMemberRepository.findByTeamId(teamId).stream().map(m ->
                new OrganizationDtos.TeamMemberDto(m.id, m.user.id, m.user.email, m.user.fullName, m.memberRole)).toList();
    }

    @Transactional
    public OrganizationDtos.CreatedResponse addTeamMember(UUID requestedOrgId, UUID teamId, OrganizationDtos.TeamMemberRequest request) {
        UUID orgId = tenantService.resolve(requestedOrgId);
        Team team = teamRepository.findById(teamId)
                .orElseThrow(() -> new ApiException("Team not found", HttpStatus.NOT_FOUND));
        require(team.organization.id.equals(orgId), "Team is outside your organization");
        if (teamMemberRepository.existsByTeamIdAndUserId(teamId, request.userId())) {
            throw new ApiException("User is already a team member", HttpStatus.CONFLICT);
        }
        TeamMember member = new TeamMember();
        member.team = team;
        member.user = userRepository.findById(request.userId())
                .orElseThrow(() -> new ApiException("User not found", HttpStatus.NOT_FOUND));
        member.memberRole = request.memberRole();
        member = teamMemberRepository.save(member);
        auditService.log("TEAM_MEMBER_ADDED", "TEAM", teamId.toString(), member.user.email);
        return new OrganizationDtos.CreatedResponse(member.id);
    }

    @Transactional
    public OrganizationDtos.InvitationDto invite(UUID requestedOrgId, OrganizationDtos.InvitationRequest request) {
        UUID orgId = tenantService.resolve(requestedOrgId);
        require(request.email() != null && request.role() != null, "Email and role are required");
        Invitation invitation = new Invitation();
        invitation.organization = organizationRepository.getReferenceById(orgId);
        invitation.email = request.email().toLowerCase();
        invitation.role = request.role();
        invitation.token = HexFormat.of().formatHex(new SecureRandom().generateSeed(24));
        invitation.expiresAt = Instant.now().plus(7, ChronoUnit.DAYS);
        invitation.invitedBy = userRepository.getReferenceById(CurrentUser.userId());
        invitation = invitationRepository.save(invitation);
        auditService.log("INVITATION_CREATED", "INVITATION", invitation.id.toString(), invitation.email);
        return new OrganizationDtos.InvitationDto(invitation.id, invitation.email, invitation.role,
                invitation.expiresAt, invitation.acceptedAt);
    }

    @Transactional
    public void acceptInvitation(String token) {
        Invitation invitation = invitationRepository.findByToken(token)
                .orElseThrow(() -> new ApiException("Invitation not found", HttpStatus.NOT_FOUND));
        var principal = CurrentUser.get();
        require(invitation.email.equalsIgnoreCase(principal.email()), "This invitation was issued to another email");
        require(invitation.acceptedAt == null, "Invitation already accepted");
        require(invitation.expiresAt.isAfter(Instant.now()), "Invitation expired");
        OrganizationMembership membership = new OrganizationMembership();
        membership.organization = invitation.organization;
        membership.user = userRepository.getReferenceById(principal.userId());
        membership.role = invitation.role;
        membershipRepository.save(membership);
        invitation.acceptedAt = Instant.now();
        invitationRepository.save(invitation);
        auditService.log(invitation.organization.id, principal.userId(), principal.email(),
                "INVITATION_ACCEPTED", "ORGANIZATION", invitation.organization.id.toString(), invitation.role.name(), null);
    }

    private OrganizationDtos.OrganizationDto toDto(Organization org) {
        return new OrganizationDtos.OrganizationDto(org.id, org.name, org.slug, org.description,
                org.defaultCurrency, org.active);
    }

    private void validateCurrency(String currency) {
        if (currency == null || currency.length() != 3) throw new ApiException("Invalid currency code", HttpStatus.BAD_REQUEST);
    }

    private void require(boolean condition, String message) {
        if (!condition) throw new ApiException(message, HttpStatus.BAD_REQUEST);
    }
}
