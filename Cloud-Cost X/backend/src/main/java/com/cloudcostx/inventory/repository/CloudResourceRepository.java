package com.cloudcostx.inventory.repository;

import com.cloudcostx.cloudaccount.domain.ProviderCode;
import com.cloudcostx.inventory.domain.CloudResource;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CloudResourceRepository extends JpaRepository<CloudResource, UUID> {
    @EntityGraph(attributePaths = {"cloudAccount"})
    Page<CloudResource> findByOrganizationId(UUID organizationId, Pageable pageable);

    @EntityGraph(attributePaths = {"cloudAccount"})
    List<CloudResource> findByOrganizationId(UUID organizationId);

    @EntityGraph(attributePaths = {"cloudAccount"})
    Optional<CloudResource> findByOrganizationIdAndProviderAndProviderResourceId(UUID orgId, ProviderCode provider, String providerResourceId);

    boolean existsByOrganizationIdAndProviderAndProviderResourceId(UUID orgId, ProviderCode provider, String providerResourceId);

    @Override
    @EntityGraph(attributePaths = {"cloudAccount"})
    Optional<CloudResource> findById(UUID id);
}
