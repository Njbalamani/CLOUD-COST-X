package com.cloudcostx.allocation.repository;

import com.cloudcostx.allocation.domain.AllocationRule;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AllocationRuleRepository extends JpaRepository<AllocationRule, UUID> {
    List<AllocationRule> findByOrganizationIdOrderByPriorityAscNameAsc(UUID organizationId);

    List<AllocationRule> findByOrganizationIdAndActiveTrueOrderByPriorityAscNameAsc(UUID organizationId);

    Optional<AllocationRule> findByOrganizationIdAndId(UUID organizationId, UUID id);

    long countByOrganizationIdAndActiveTrue(UUID organizationId);
}
