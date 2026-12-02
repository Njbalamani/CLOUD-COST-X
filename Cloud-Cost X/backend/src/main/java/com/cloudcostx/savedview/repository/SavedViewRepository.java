package com.cloudcostx.savedview.repository;

import com.cloudcostx.savedview.domain.SavedView;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SavedViewRepository extends JpaRepository<SavedView, UUID> {
    List<SavedView> findByOrganizationIdOrderByCreatedAtDesc(UUID organizationId);

    List<SavedView> findByOrganizationIdAndResourceTypeOrderByCreatedAtDesc(UUID organizationId, String resourceType);

    List<SavedView> findByOrganizationIdAndUserIdAndResourceType(UUID organizationId, UUID userId, String resourceType);

    Optional<SavedView> findByOrganizationIdAndId(UUID organizationId, UUID id);
}
