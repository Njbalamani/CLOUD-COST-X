package com.cloudcostx.cloudaccount.repository;

import com.cloudcostx.cloudaccount.domain.CloudProvider;
import com.cloudcostx.cloudaccount.domain.ProviderCode;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
import java.util.UUID;

public interface CloudProviderRepository extends JpaRepository<CloudProvider, UUID> {
    Optional<CloudProvider> findByCode(ProviderCode code);
}
