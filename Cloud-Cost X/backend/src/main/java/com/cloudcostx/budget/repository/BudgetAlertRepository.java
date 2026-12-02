package com.cloudcostx.budget.repository;

import com.cloudcostx.budget.domain.BudgetAlert;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface BudgetAlertRepository extends JpaRepository<BudgetAlert, UUID> {
    @EntityGraph(attributePaths = {"budget"})
    Page<BudgetAlert> findByOrganizationIdOrderByTriggeredAtDesc(UUID organizationId, Pageable pageable);
    @EntityGraph(attributePaths = {"budget"})
    List<BudgetAlert> findByBudgetId(UUID budgetId);
    boolean existsByBudgetIdAndThresholdPct(UUID budgetId, java.math.BigDecimal thresholdPct);
}
