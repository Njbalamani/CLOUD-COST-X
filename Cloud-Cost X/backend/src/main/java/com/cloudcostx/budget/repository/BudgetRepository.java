package com.cloudcostx.budget.repository;

import com.cloudcostx.budget.domain.Budget;
import com.cloudcostx.budget.domain.BudgetAllocation;
import com.cloudcostx.budget.domain.BudgetAlert;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface BudgetRepository extends JpaRepository<Budget, UUID> {
    List<Budget> findByOrganizationId(UUID organizationId);
    Page<Budget> findByOrganizationId(UUID organizationId, Pageable pageable);
    List<Budget> findByOrganizationIdAndPeriodStartLessThanEqualAndPeriodEndGreaterThanEqual(
            UUID organizationId, LocalDate start, LocalDate end);
}
