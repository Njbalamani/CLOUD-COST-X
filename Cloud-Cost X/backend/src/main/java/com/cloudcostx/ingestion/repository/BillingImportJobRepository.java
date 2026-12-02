package com.cloudcostx.ingestion.repository;

import com.cloudcostx.ingestion.domain.BillingImportJob;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface BillingImportJobRepository extends JpaRepository<BillingImportJob, UUID> {
    @EntityGraph(attributePaths = {"cloudAccount"})
    Page<BillingImportJob> findByOrganizationIdOrderByCreatedAtDesc(UUID organizationId, Pageable pageable);

    @EntityGraph(attributePaths = {"cloudAccount"})
    Optional<BillingImportJob> findByIdempotencyKey(String key);

    @EntityGraph(attributePaths = {"cloudAccount"})
    List<BillingImportJob> findByStatusAndAttemptLessThan(com.cloudcostx.ingestion.domain.ImportJobStatus status, int attempt);

    @Override
    @EntityGraph(attributePaths = {"cloudAccount"})
    Optional<BillingImportJob> findById(UUID id);
}
