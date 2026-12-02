package com.cloudcostx.schedule.domain;

import com.cloudcostx.common.domain.AbstractEntity;
import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "report_schedules", indexes = {
        @Index(name = "idx_report_schedule_due", columnList = "active, next_run_at"),
        @Index(name = "idx_report_schedule_org", columnList = "organization_id, next_run_at")
})
public class ReportSchedule extends AbstractEntity {
    @Column(name = "organization_id", nullable = false)
    public UUID organizationId;

    @Column(name = "name", nullable = false, length = 190)
    public String name;

    @Column(name = "report_type", nullable = false, length = 60)
    public String reportType;

    @Column(name = "format", nullable = false, length = 10)
    public String format = "CSV";

    @Column(name = "frequency", nullable = false, length = 20)
    public String frequency;

    @Column(name = "day_of_week")
    public Integer dayOfWeek;

    @Column(name = "day_of_month")
    public Integer dayOfMonth;

    @Column(name = "recipients", length = 2000)
    public String recipients;

    @Column(name = "delivery_channel", nullable = false, length = 20)
    public String deliveryChannel = "NOTIFICATION";

    @Column(name = "active", nullable = false)
    public boolean active = true;

    @Column(name = "next_run_at")
    public Instant nextRunAt;

    @Column(name = "last_run_at")
    public Instant lastRunAt;

    @Column(name = "last_status", length = 20)
    public String lastStatus;

    @Column(name = "last_message", length = 1000)
    public String lastMessage;

    @Column(name = "last_report_id")
    public UUID lastReportId;

    @Column(name = "created_by")
    public UUID createdBy;
}
