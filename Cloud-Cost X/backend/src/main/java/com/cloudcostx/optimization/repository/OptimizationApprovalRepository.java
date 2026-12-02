package com.cloudcostx.optimization.repository;

import com.cloudcostx.optimization.domain.OptimizationApproval;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface OptimizationApprovalRepository extends JpaRepository<OptimizationApproval, UUID> {
    List<OptimizationApproval> findByRecommendationId(UUID recommendationId);
}
