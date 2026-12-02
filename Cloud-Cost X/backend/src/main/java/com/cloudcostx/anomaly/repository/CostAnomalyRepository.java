package com.cloudcostx.anomaly.repository;

import com.cloudcostx.anomaly.domain.CostAnomaly;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CostAnomalyRepository extends JpaRepository<CostAnomaly, UUID> {
    Page<CostAnomaly> findByOrganizationIdOrderByDetectionDateDesc(UUID organizationId, Pageable pageable);
    List<CostAnomaly> findByOrganizationIdAndDetectionDate(UUID organizationId, LocalDate date);
    Optional<CostAnomaly> findByOrganizationIdAndFingerprint(UUID organizationId, String fingerprint);
}
