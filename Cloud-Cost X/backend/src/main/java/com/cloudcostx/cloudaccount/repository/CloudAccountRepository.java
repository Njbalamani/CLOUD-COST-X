package com.cloudcostx.cloudaccount.repository;

import com.cloudcostx.cloudaccount.domain.CloudAccount;
import com.cloudcostx.cloudaccount.domain.ProviderCode;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CloudAccountRepository extends JpaRepository<CloudAccount, UUID> {
    List<CloudAccount> findByOrganizationId(UUID organizationId);
    Optional<CloudAccount> findByOrganizationIdAndId(UUID organizationId, UUID id);
    boolean existsByOrganizationIdAndProviderAndAccountIdentifier(UUID organizationId, ProviderCode provider, String identifier);
}
