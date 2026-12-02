package com.cloudcostx.forecast.repository;

import com.cloudcostx.forecast.domain.CostForecast;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface CostForecastRepository extends JpaRepository<CostForecast, UUID> {
    List<CostForecast> findByOrganizationIdOrderByPeriodStartDesc(UUID organizationId);
    List<CostForecast> findByOrganizationIdAndScopeTypeAndScopeKeyAndPeriodStart(UUID org, String scopeType, String scopeKey, java.time.LocalDate periodStart);
}
