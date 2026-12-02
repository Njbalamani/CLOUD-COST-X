package com.cloudcostx.savedview.service;

import com.cloudcostx.common.audit.AuditService;
import com.cloudcostx.common.exception.ApiException;
import com.cloudcostx.savedview.domain.SavedView;
import com.cloudcostx.savedview.dto.SavedViewDtos;
import com.cloudcostx.savedview.repository.SavedViewRepository;
import com.cloudcostx.security.CurrentUser;
import com.cloudcostx.security.TenantService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
public class SavedViewService {
    private final SavedViewRepository repository;
    private final TenantService tenantService;
    private final AuditService auditService;

    public SavedViewService(SavedViewRepository repository, TenantService tenantService, AuditService auditService) {
        this.repository = repository;
        this.tenantService = tenantService;
        this.auditService = auditService;
    }

    public List<SavedViewDtos.SavedViewDto> list(UUID requestedOrgId, String resourceType) {
        UUID orgId = tenantService.resolve(requestedOrgId);
        UUID userId = CurrentUser.userId();
        List<SavedView> views = resourceType == null || resourceType.isBlank()
                ? repository.findByOrganizationIdOrderByCreatedAtDesc(orgId)
                : repository.findByOrganizationIdAndResourceTypeOrderByCreatedAtDesc(orgId,
                        normalize(resourceType));
        return views.stream()
                .filter(view -> view.shared || view.userId.equals(userId))
                .map(view -> toDto(view, userId)).toList();
    }

    @Transactional
    public SavedViewDtos.SavedViewDto create(UUID requestedOrgId, SavedViewDtos.SavedViewRequest request) {
        UUID orgId = tenantService.resolve(requestedOrgId);
        UUID userId = CurrentUser.userId();
        validate(request);
        SavedView view = new SavedView();
        view.organizationId = orgId;
        view.userId = userId;
        apply(view, request);
        if (view.isDefault) clearDefaults(orgId, userId, view.resourceType, null);
        view = repository.save(view);
        auditService.log("SAVED_VIEW_CREATED", "SAVED_VIEW", view.id.toString(), view.name);
        return toDto(view, userId);
    }

    @Transactional
    public SavedViewDtos.SavedViewDto update(UUID requestedOrgId, UUID viewId,
                                             SavedViewDtos.SavedViewRequest request) {
        UUID orgId = tenantService.resolve(requestedOrgId);
        UUID userId = CurrentUser.userId();
        validate(request);
        SavedView view = owned(orgId, viewId, userId);
        apply(view, request);
        if (view.isDefault) clearDefaults(orgId, userId, view.resourceType, view.id);
        view = repository.save(view);
        auditService.log("SAVED_VIEW_UPDATED", "SAVED_VIEW", view.id.toString(), view.name);
        return toDto(view, userId);
    }

    @Transactional
    public SavedViewDtos.SavedViewDto setDefault(UUID requestedOrgId, UUID viewId) {
        UUID orgId = tenantService.resolve(requestedOrgId);
        UUID userId = CurrentUser.userId();
        SavedView view = owned(orgId, viewId, userId);
        clearDefaults(orgId, userId, view.resourceType, view.id);
        view.isDefault = true;
        view = repository.save(view);
        return toDto(view, userId);
    }

    @Transactional
    public void delete(UUID requestedOrgId, UUID viewId) {
        UUID orgId = tenantService.resolve(requestedOrgId);
        SavedView view = owned(orgId, viewId, CurrentUser.userId());
        repository.delete(view);
        auditService.log("SAVED_VIEW_DELETED", "SAVED_VIEW", view.id.toString(), view.name);
    }

    private void clearDefaults(UUID orgId, UUID userId, String resourceType, UUID exceptId) {
        for (SavedView existing : repository.findByOrganizationIdAndUserIdAndResourceType(orgId, userId, resourceType)) {
            if (existing.isDefault && (exceptId == null || !existing.id.equals(exceptId))) {
                existing.isDefault = false;
                repository.save(existing);
            }
        }
    }

    private void validate(SavedViewDtos.SavedViewRequest request) {
        if (request == null) throw new ApiException("Saved view payload is required", HttpStatus.BAD_REQUEST);
        if (request.name() == null || request.name().isBlank()) {
            throw new ApiException("View name is required", HttpStatus.BAD_REQUEST);
        }
        if (request.resourceType() == null || request.resourceType().isBlank()) {
            throw new ApiException("Resource type is required", HttpStatus.BAD_REQUEST);
        }
        if (request.filters() == null || request.filters().isBlank()) {
            throw new ApiException("Filters are required", HttpStatus.BAD_REQUEST);
        }
    }

    private void apply(SavedView view, SavedViewDtos.SavedViewRequest request) {
        view.name = request.name().trim();
        view.resourceType = normalize(request.resourceType());
        view.filters = request.filters().trim();
        view.shared = request.shared() != null && request.shared();
        view.isDefault = request.isDefault() != null && request.isDefault();
    }

    private SavedView owned(UUID orgId, UUID viewId, UUID userId) {
        SavedView view = repository.findById(viewId)
                .orElseThrow(() -> new ApiException("Saved view not found", HttpStatus.NOT_FOUND));
        if (!view.organizationId.equals(orgId)) {
            throw new ApiException("Saved view is outside your organization", HttpStatus.FORBIDDEN);
        }
        if (!view.userId.equals(userId)) {
            throw new ApiException("Only the owner can modify this saved view", HttpStatus.FORBIDDEN);
        }
        return view;
    }

    private String normalize(String value) {
        return value.trim().toUpperCase(Locale.ROOT);
    }

    private SavedViewDtos.SavedViewDto toDto(SavedView view, UUID currentUserId) {
        return new SavedViewDtos.SavedViewDto(view.id, view.name, view.resourceType, view.filters, view.shared,
                view.isDefault, view.userId.equals(currentUserId), view.createdAt);
    }
}
