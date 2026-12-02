package com.cloudcostx.organization.repository;

import com.cloudcostx.organization.domain.OrganizationMembership;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface OrganizationMembershipRepository extends JpaRepository<OrganizationMembership, UUID> {
    // Entities use public field access, so uninitialized lazy proxies would expose null
    // field values. Fetch the associations up front so callers can safely read them.
    @EntityGraph(attributePaths = {"organization", "user"})
    List<OrganizationMembership> findByUserIdAndActiveTrue(UUID userId);

    @EntityGraph(attributePaths = {"organization", "user"})
    List<OrganizationMembership> findByOrganizationIdAndActiveTrue(UUID organizationId);

    @EntityGraph(attributePaths = {"organization", "user"})
    Page<OrganizationMembership> findByOrganizationIdAndActiveTrue(UUID organizationId, Pageable pageable);

    @EntityGraph(attributePaths = {"organization", "user"})
    Optional<OrganizationMembership> findByOrganizationIdAndUserId(UUID organizationId, UUID userId);

    boolean existsByOrganizationIdAndUserId(UUID organizationId, UUID userId);
}
