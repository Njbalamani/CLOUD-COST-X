package com.cloudcostx.optimization.repository;

import com.cloudcostx.optimization.domain.OptimizationApproval;
import com.cloudcostx.optimization.domain.OptimizationRecommendation;
import com.cloudcostx.optimization.domain.RecommendationStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface OptimizationRecommendationRepository extends JpaRepository<OptimizationRecommendation, UUID> {
    Page<OptimizationRecommendation> findByOrganizationId(UUID organizationId, Pageable pageable);
    List<OptimizationRecommendation> findByOrganizationIdAndStatus(UUID organizationId, RecommendationStatus status);
}
