package com.cloudcostx.export.repository;

import com.cloudcostx.export.domain.DataExport;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DataExportRepository extends JpaRepository<DataExport, UUID> {
    List<DataExport> findByOrganizationIdOrderByGeneratedAtDesc(UUID organizationId);

    Optional<DataExport> findByOrganizationIdAndId(UUID organizationId, UUID id);
}
