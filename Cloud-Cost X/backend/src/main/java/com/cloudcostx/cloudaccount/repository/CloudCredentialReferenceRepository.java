package com.cloudcostx.cloudaccount.repository;

import com.cloudcostx.cloudaccount.domain.CloudCredentialReference;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface CloudCredentialReferenceRepository extends JpaRepository<CloudCredentialReference, UUID> {
    List<CloudCredentialReference> findByCloudAccountId(UUID accountId);
}
