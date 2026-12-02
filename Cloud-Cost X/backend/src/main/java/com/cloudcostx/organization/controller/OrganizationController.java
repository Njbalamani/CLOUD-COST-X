package com.cloudcostx.organization.controller;

import com.cloudcostx.organization.dto.OrganizationDtos;
import com.cloudcostx.organization.service.OrganizationService;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/v1/organizations")
public class OrganizationController {
    private final OrganizationService service;

    public OrganizationController(OrganizationService service) {
        this.service = service;
    }

    @GetMapping
    public List<OrganizationDtos.OrganizationDto> myOrganizations() {
        return service.myOrganizations();
    }

    @GetMapping("/{orgId}")
    @PreAuthorize("hasAuthority('ORG_READ')")
    public OrganizationDtos.OrganizationDto get(@PathVariable UUID orgId) {
        return service.get(orgId);
    }

    @PutMapping("/{orgId}")
    @PreAuthorize("hasAuthority('ORG_WRITE')")
    public OrganizationDtos.OrganizationDto update(@PathVariable UUID orgId,
                                                   @Valid @RequestBody OrganizationDtos.OrganizationUpdateRequest request) {
        return service.update(orgId, request);
    }

    @GetMapping("/{orgId}/departments")
    @PreAuthorize("hasAuthority('ORG_READ')")
    public List<OrganizationDtos.DepartmentDto> departments(@PathVariable UUID orgId) {
        return service.departments(orgId);
    }

    @PostMapping("/{orgId}/departments")
    @PreAuthorize("hasAuthority('ORG_WRITE')")
    public OrganizationDtos.CreatedResponse createDepartment(@PathVariable UUID orgId,
                                                             @Valid @RequestBody OrganizationDtos.DepartmentRequest request) {
        return service.createDepartment(orgId, request);
    }

    @GetMapping("/{orgId}/cost-centers")
    @PreAuthorize("hasAuthority('ORG_READ')")
    public List<OrganizationDtos.CostCenterDto> costCenters(@PathVariable UUID orgId) {
        return service.costCenters(orgId);
    }

    @PostMapping("/{orgId}/cost-centers")
    @PreAuthorize("hasAuthority('ORG_WRITE')")
    public OrganizationDtos.CreatedResponse createCostCenter(@PathVariable UUID orgId,
                                                             @Valid @RequestBody OrganizationDtos.CostCenterRequest request) {
        return service.createCostCenter(orgId, request);
    }

    @GetMapping("/{orgId}/projects")
    @PreAuthorize("hasAuthority('ORG_READ')")
    public List<OrganizationDtos.ProjectDto> projects(@PathVariable UUID orgId) {
        return service.projects(orgId);
    }

    @PostMapping("/{orgId}/projects")
    @PreAuthorize("hasAuthority('ORG_WRITE')")
    public OrganizationDtos.CreatedResponse createProject(@PathVariable UUID orgId,
                                                          @Valid @RequestBody OrganizationDtos.ProjectRequest request) {
        return service.createProject(orgId, request);
    }

    @GetMapping("/{orgId}/teams")
    @PreAuthorize("hasAuthority('ORG_READ')")
    public List<OrganizationDtos.TeamDto> teams(@PathVariable UUID orgId) {
        return service.teams(orgId);
    }

    @PostMapping("/{orgId}/teams")
    @PreAuthorize("hasAuthority('ORG_WRITE')")
    public OrganizationDtos.CreatedResponse createTeam(@PathVariable UUID orgId,
                                                       @Valid @RequestBody OrganizationDtos.TeamRequest request) {
        return service.createTeam(orgId, request);
    }

    @GetMapping("/{orgId}/teams/{teamId}/members")
    @PreAuthorize("hasAuthority('ORG_READ')")
    public List<OrganizationDtos.TeamMemberDto> teamMembers(@PathVariable UUID orgId, @PathVariable UUID teamId) {
        return service.teamMembers(orgId, teamId);
    }

    @PostMapping("/{orgId}/teams/{teamId}/members")
    @PreAuthorize("hasAuthority('ORG_WRITE')")
    public OrganizationDtos.CreatedResponse addTeamMember(@PathVariable UUID orgId, @PathVariable UUID teamId,
                                                          @Valid @RequestBody OrganizationDtos.TeamMemberRequest request) {
        return service.addTeamMember(orgId, teamId, request);
    }

    @PostMapping("/{orgId}/invitations")
    @PreAuthorize("hasAuthority('USER_WRITE')")
    public OrganizationDtos.InvitationDto invite(@PathVariable UUID orgId,
                                                 @Valid @RequestBody OrganizationDtos.InvitationRequest request) {
        return service.invite(orgId, request);
    }

    @PostMapping("/invitations/{token}/accept")
    @PreAuthorize("isAuthenticated()")
    public void acceptInvitation(@PathVariable String token) {
        service.acceptInvitation(token);
    }
}
