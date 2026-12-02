package com.cloudcostx.organization.repository;

import com.cloudcostx.organization.domain.Team;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TeamRepository extends JpaRepository<Team, UUID> {
    @EntityGraph(attributePaths = {"lead"})
    List<Team> findByOrganizationId(UUID organizationId);

    @Override
    @EntityGraph(attributePaths = {"organization"})
    Optional<Team> findById(UUID id);
}
