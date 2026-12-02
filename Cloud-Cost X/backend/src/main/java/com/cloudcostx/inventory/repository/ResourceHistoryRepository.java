package com.cloudcostx.inventory.repository;

import com.cloudcostx.inventory.domain.ResourceHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface ResourceHistoryRepository extends JpaRepository<ResourceHistory, UUID> {
    List<ResourceHistory> findByResourceIdOrderByCreatedAtDesc(UUID resourceId);
}
