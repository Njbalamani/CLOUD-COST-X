package com.cloudcostx.reporting.repository;

import com.cloudcostx.reporting.domain.FinancialReport;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface FinancialReportRepository extends JpaRepository<FinancialReport, UUID> {
    List<FinancialReport> findByOrganizationIdOrderByGeneratedAtDesc(UUID organizationId);
}
