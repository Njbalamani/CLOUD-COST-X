package com.cloudcostx.ingestion.repository;

import com.cloudcostx.ingestion.domain.BillingRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import com.cloudcostx.ingestion.domain.CostAllocation;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface BillingRecordRepository extends JpaRepository<BillingRecord, UUID>, JpaSpecificationExecutor<BillingRecord> {
    Optional<BillingRecord> findByOrganizationIdAndExternalId(UUID organizationId, String externalId);
    boolean existsByOrganizationIdAndExternalId(UUID organizationId, String externalId);
    List<BillingRecord> findByOrganizationIdAndBillingDateBetween(UUID organizationId, LocalDate from, LocalDate to);

    @Query("select coalesce(sum(b.amountUsd),0) from BillingRecord b where b.organizationId=:org and b.billingDate between :from and :to")
    BigDecimal sumCost(@Param("org") UUID org, @Param("from") LocalDate from, @Param("to") LocalDate to);

    @Query("select coalesce(sum(b.amountUsd),0) from BillingRecord b where b.organizationId=:org and b.billingDate=:date")
    BigDecimal sumCostForDate(@Param("org") UUID org, @Param("date") LocalDate date);

    @Query("select b.provider, coalesce(sum(b.amountUsd),0) from BillingRecord b where b.organizationId=:org and b.billingDate between :from and :to group by b.provider")
    List<Object[]> sumByProvider(@Param("org") UUID org, @Param("from") LocalDate from, @Param("to") LocalDate to);

    @Query("select b.serviceName, coalesce(sum(b.amountUsd),0) from BillingRecord b where b.organizationId=:org and b.billingDate between :from and :to group by b.serviceName order by sum(b.amountUsd) desc")
    List<Object[]> sumByService(@Param("org") UUID org, @Param("from") LocalDate from, @Param("to") LocalDate to);

    @Query("select b.region, coalesce(sum(b.amountUsd),0) from BillingRecord b where b.organizationId=:org and b.billingDate between :from and :to group by b.region order by sum(b.amountUsd) desc")
    List<Object[]> sumByRegion(@Param("org") UUID org, @Param("from") LocalDate from, @Param("to") LocalDate to);

    @Query("select b.projectId, coalesce(sum(b.amountUsd),0) from BillingRecord b where b.organizationId=:org and b.billingDate between :from and :to group by b.projectId order by sum(b.amountUsd) desc")
    List<Object[]> sumByProject(@Param("org") UUID org, @Param("from") LocalDate from, @Param("to") LocalDate to);

    @Query("select b.departmentId, coalesce(sum(b.amountUsd),0) from BillingRecord b where b.organizationId=:org and b.billingDate between :from and :to group by b.departmentId order by sum(b.amountUsd) desc")
    List<Object[]> sumByDepartment(@Param("org") UUID org, @Param("from") LocalDate from, @Param("to") LocalDate to);

    @Query("select b.resourceId, coalesce(sum(b.amountUsd),0) from BillingRecord b where b.organizationId=:org and b.billingDate between :from and :to and b.resourceId is not null group by b.resourceId order by sum(b.amountUsd) desc")
    List<Object[]> sumByResource(@Param("org") UUID org, @Param("from") LocalDate from, @Param("to") LocalDate to);

    @Query("select b.billingDate, coalesce(sum(b.amountUsd),0) from BillingRecord b where b.organizationId=:org and b.billingDate between :from and :to group by b.billingDate order by b.billingDate")
    List<Object[]> sumByDay(@Param("org") UUID org, @Param("from") LocalDate from, @Param("to") LocalDate to);
}

