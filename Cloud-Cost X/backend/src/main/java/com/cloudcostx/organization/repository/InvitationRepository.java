package com.cloudcostx.organization.repository;

import com.cloudcostx.organization.domain.Invitation;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
import java.util.UUID;

public interface InvitationRepository extends JpaRepository<Invitation, UUID> {
    @EntityGraph(attributePaths = {"organization"})
    Optional<Invitation> findByToken(String token);
}
