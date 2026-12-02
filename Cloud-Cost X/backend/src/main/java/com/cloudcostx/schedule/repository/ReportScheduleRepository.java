package com.cloudcostx.schedule.repository;

import com.cloudcostx.schedule.domain.ReportSchedule;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ReportScheduleRepository extends JpaRepository<ReportSchedule, UUID> {
    List<ReportSchedule> findByOrganizationIdOrderByCreatedAtDesc(UUID organizationId);

    Optional<ReportSchedule> findByOrganizationIdAndId(UUID organizationId, UUID id);

    List<ReportSchedule> findByActiveTrueAndNextRunAtLessThanEqual(Instant now);
}
