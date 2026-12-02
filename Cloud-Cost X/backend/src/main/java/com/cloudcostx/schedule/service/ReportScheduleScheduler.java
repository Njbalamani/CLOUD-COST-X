package com.cloudcostx.schedule.service;

import com.cloudcostx.schedule.repository.ReportScheduleRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;

@Component
@ConditionalOnProperty(name = "app.report-scheduler.enabled", havingValue = "true", matchIfMissing = true)
public class ReportScheduleScheduler {
    private static final Logger log = LoggerFactory.getLogger(ReportScheduleScheduler.class);

    private final ReportScheduleRepository repository;
    private final ReportScheduleService service;

    public ReportScheduleScheduler(ReportScheduleRepository repository, ReportScheduleService service) {
        this.repository = repository;
        this.service = service;
    }

    @Scheduled(cron = "0 0 * * * *")
    public void runDueSchedules() {
        repository.findByActiveTrueAndNextRunAtLessThanEqual(Instant.now()).forEach(schedule -> {
            try {
                service.executeSchedule(schedule.id);
            } catch (Exception ex) {
                // A single failing schedule must not stop delivery for the remaining tenants.
                log.warn("Scheduled report {} failed: {}", schedule.id, ex.getMessage());
                try {
                    service.markFailed(schedule.id, ex.getMessage());
                } catch (Exception ignored) {
                    log.warn("Unable to record failure for scheduled report {}", schedule.id);
                }
            }
        });
    }
}
