package com.cloudcostx.chargeback.repository;

import com.cloudcostx.chargeback.domain.ChargebackStatement;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ChargebackStatementRepository extends JpaRepository<ChargebackStatement, UUID> {
    List<ChargebackStatement> findByOrganizationIdOrderByGeneratedAtDesc(UUID organizationId);

    Optional<ChargebackStatement> findByOrganizationIdAndId(UUID organizationId, UUID id);
}
