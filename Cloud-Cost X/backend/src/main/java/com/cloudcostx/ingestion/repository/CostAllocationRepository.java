package com.cloudcostx.ingestion.repository;

import com.cloudcostx.ingestion.domain.CostAllocation;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CostAllocationRepository extends JpaRepository<CostAllocation, UUID> {
    List<CostAllocation> findByOrganizationId(UUID organizationId);

    List<CostAllocation> findByOrganizationIdOrderByCreatedAtDesc(UUID organizationId);

    Optional<CostAllocation> findFirstByOrganizationIdAndBillingRecordId(UUID organizationId, UUID billingRecordId);
}
