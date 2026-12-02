package com.cloudcostx.organization.repository;

import com.cloudcostx.organization.domain.Project;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ProjectRepository extends JpaRepository<Project, UUID> {
    @EntityGraph(attributePaths = {"department", "costCenter"})
    List<Project> findByOrganizationId(UUID organizationId);
    Optional<Project> findByOrganizationIdAndId(UUID organizationId, UUID id);
}
