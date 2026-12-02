package com.cloudcostx.inventory.service;

import com.cloudcostx.cloudaccount.domain.AccountStatus;
import com.cloudcostx.cloudaccount.domain.CloudAccount;
import com.cloudcostx.cloudaccount.repository.CloudAccountRepository;
import com.cloudcostx.common.audit.AuditService;
import com.cloudcostx.common.dto.PageResponse;
import com.cloudcostx.common.exception.ApiException;
import com.cloudcostx.inventory.domain.CloudResource;
import com.cloudcostx.inventory.domain.ResourceHistory;
import com.cloudcostx.inventory.domain.ResourceTag;
import com.cloudcostx.inventory.dto.InventoryDtos;
import com.cloudcostx.inventory.repository.CloudResourceRepository;
import com.cloudcostx.inventory.repository.ResourceHistoryRepository;
import com.cloudcostx.organization.repository.OrganizationRepository;
import com.cloudcostx.security.CurrentUser;
import com.cloudcostx.security.TenantService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
public class InventoryService {
    private final CloudResourceRepository resourceRepository;
    private final ResourceHistoryRepository historyRepository;
    private final CloudAccountRepository accountRepository;
    private final OrganizationRepository organizationRepository;
    private final TenantService tenantService;
    private final AuditService auditService;

    public InventoryService(CloudResourceRepository resourceRepository, ResourceHistoryRepository historyRepository,
                            CloudAccountRepository accountRepository, OrganizationRepository organizationRepository,
                            TenantService tenantService, AuditService auditService) {
        this.resourceRepository = resourceRepository;
        this.historyRepository = historyRepository;
        this.accountRepository = accountRepository;
        this.organizationRepository = organizationRepository;
        this.tenantService = tenantService;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public PageResponse<InventoryDtos.ResourceDto> list(UUID requestedOrgId, String provider, String region,
                                                         String category, String projectId, String search,
                                                         Pageable pageable) {
        UUID orgId = tenantService.resolve(requestedOrgId);
        Page<CloudResource> page = resourceRepository.findByOrganizationId(orgId, pageable);
        List<InventoryDtos.ResourceDto> filtered = page.stream()
                .filter(r -> provider == null || r.provider.name().equalsIgnoreCase(provider))
                .filter(r -> region == null || region.isBlank() || region.equalsIgnoreCase(r.region))
                .filter(r -> category == null || category.isBlank() || category.equalsIgnoreCase(r.resourceCategory))
                .filter(r -> projectId == null || projectId.isBlank() || projectId.equals(String.valueOf(r.projectId)))
                .filter(r -> search == null || search.isBlank() || matches(r, search))
                .filter(r -> visible(r, orgId))
                .map(this::toDto).toList();
        return new PageResponse<>(filtered, page.getNumber(), page.getSize(), filtered.size(), page.getTotalPages());
    }

    @Transactional(readOnly = true)
    public InventoryDtos.ResourceDto get(UUID requestedOrgId, UUID resourceId) {
        UUID orgId = tenantService.resolve(requestedOrgId);
        CloudResource resource = resourceRepository.findById(resourceId)
                .orElseThrow(() -> new ApiException("Resource not found", HttpStatus.NOT_FOUND));
        require(resource.organizationId.equals(orgId), "Resource is outside your organization");
        requireVisible(resource, orgId);
        return toDto(resource);
    }

    @Transactional
    public InventoryDtos.ResourceDto register(UUID requestedOrgId, InventoryDtos.ResourceRequest request) {
        UUID orgId = tenantService.resolve(requestedOrgId);
        require(request.provider() != null, "Provider is required");
        require(request.providerResourceId() != null && !request.providerResourceId().isBlank(), "Provider resource id is required");
        require(request.resourceType() != null && !request.resourceType().isBlank(), "Resource type is required");
        require(request.resourceCategory() != null && !request.resourceCategory().isBlank(), "Resource category is required");
        if (resourceRepository.existsByOrganizationIdAndProviderAndProviderResourceId(
                orgId, request.provider(), request.providerResourceId())) {
            throw new ApiException("Resource already registered", HttpStatus.CONFLICT);
        }
        CloudResource resource = new CloudResource();
        resource.organizationId = orgId;
        resource.provider = request.provider();
        resource.providerResourceId = request.providerResourceId();
        resource.name = request.name();
        resource.resourceType = request.resourceType();
        resource.resourceCategory = request.resourceCategory();
        resource.region = request.region();
        resource.projectId = request.projectId();
        resource.ownerUserId = request.ownerUserId();
        resource.status = request.status() == null ? "UNKNOWN" : request.status();
        resource.source = "MANUAL";
        resource.lastSeenAt = Instant.now();
        if (request.cloudAccountId() != null) {
            CloudAccount account = accountRepository.findByOrganizationIdAndId(orgId, request.cloudAccountId())
                    .orElseThrow(() -> new ApiException("Cloud account not found", HttpStatus.NOT_FOUND));
            require(account.provider == request.provider(), "Account provider does not match resource provider");
            resource.cloudAccount = account;
        }
        if (request.tags() != null) {
            request.tags().forEach((key, value) -> {
                ResourceTag tag = new ResourceTag();
                tag.resource = resource;
                tag.tagKey = key;
                tag.tagValue = value;
                resource.tags.add(tag);
            });
        }
        CloudResource saved = resourceRepository.save(resource);
        recordHistory(saved, "REGISTERED", "Resource registered manually");
        auditService.log(orgId, CurrentUser.userId(), CurrentUser.get().email(), "RESOURCE_REGISTERED",
                "CLOUD_RESOURCE", saved.id.toString(), saved.providerResourceId, null);
        return toDto(saved);
    }

    public List<InventoryDtos.HistoryDto> history(UUID requestedOrgId, UUID resourceId) {
        UUID orgId = tenantService.resolve(requestedOrgId);
        CloudResource resource = resourceRepository.findById(resourceId)
                .orElseThrow(() -> new ApiException("Resource not found", HttpStatus.NOT_FOUND));
        require(resource.organizationId.equals(orgId), "Resource is outside your organization");
        return historyRepository.findByResourceIdOrderByCreatedAtDesc(resourceId).stream().map(h ->
                new InventoryDtos.HistoryDto(h.id, h.changeType, h.details, h.createdAt)).toList();
    }

    private boolean visible(CloudResource resource, UUID orgId) {
        if (!"API_DISCOVERED".equals(resource.source)) return true;
        if (resource.cloudAccount == null) return false;
        CloudAccount account = accountRepository.findById(resource.cloudAccount.id).orElse(null);
        return account != null && account.status == AccountStatus.CONNECTED;
    }

    private void requireVisible(CloudResource resource, UUID orgId) {
        if (!visible(resource, orgId)) {
            throw new ApiException("Provider resource is hidden because the integration is not connected", HttpStatus.FORBIDDEN);
        }
    }

    private void recordHistory(CloudResource resource, String type, String details) {
        ResourceHistory history = new ResourceHistory();
        history.resourceId = resource.id;
        history.organizationId = resource.organizationId;
        history.changeType = type;
        history.details = details;
        history.changedBy = CurrentUser.userId();
        historyRepository.save(history);
    }

    private boolean matches(CloudResource resource, String search) {
        String term = search.toLowerCase();
        return (resource.name != null && resource.name.toLowerCase().contains(term))
                || resource.providerResourceId.toLowerCase().contains(term)
                || (resource.region != null && resource.region.toLowerCase().contains(term));
    }

    private InventoryDtos.ResourceDto toDto(CloudResource resource) {
        List<InventoryDtos.TagDto> tags = resource.tags == null ? List.of()
                : resource.tags.stream().map(t -> new InventoryDtos.TagDto(t.tagKey, t.tagValue)).toList();
        return new InventoryDtos.ResourceDto(resource.id, resource.provider, resource.providerResourceId,
                resource.name, resource.resourceType, resource.resourceCategory, resource.region,
                resource.projectId, resource.ownerUserId, resource.status, resource.source,
                resource.lastSeenAt, tags);
    }

    private void require(boolean condition, String message) {
        if (!condition) throw new ApiException(message, HttpStatus.BAD_REQUEST);
    }
}
