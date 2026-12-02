package com.cloudcostx.organization.repository;

import com.cloudcostx.organization.domain.CostCenter;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CostCenterRepository extends JpaRepository<CostCenter, UUID> {
    @EntityGraph(attributePaths = {"department"})
    List<CostCenter> findByOrganizationId(UUID organizationId);
    Optional<CostCenter> findByOrganizationIdAndId(UUID organizationId, UUID id);
}
