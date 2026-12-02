package com.cloudcostx.schedule.service;

import com.cloudcostx.common.audit.AuditService;
import com.cloudcostx.common.exception.ApiException;
import com.cloudcostx.notification.domain.NotificationType;
import com.cloudcostx.notification.service.NotificationService;
import com.cloudcostx.reporting.dto.ReportDtos;
import com.cloudcostx.reporting.service.ReportService;
import com.cloudcostx.schedule.domain.ReportSchedule;
import com.cloudcostx.schedule.dto.ScheduleDtos;
import com.cloudcostx.schedule.repository.ReportScheduleRepository;
import com.cloudcostx.security.AuthenticatedUser;
import com.cloudcostx.security.CurrentUser;
import com.cloudcostx.security.TenantService;
import jakarta.mail.internet.AddressException;
import jakarta.mail.internet.InternetAddress;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.*;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

@Service
public class ReportScheduleService {
    private static final Set<String> FREQUENCIES = Set.of("DAILY", "WEEKLY", "MONTHLY");
    private static final Set<String> FORMATS = Set.of("CSV", "PDF");
    private static final Set<String> CHANNELS = Set.of("NOTIFICATION", "EMAIL");

    private final ReportScheduleRepository repository;
    private final ReportService reportService;
    private final TenantService tenantService;
    private final AuditService auditService;
    private final NotificationService notificationService;
    private final ScheduledReportMailer reportMailer;

    public ReportScheduleService(ReportScheduleRepository repository, ReportService reportService,
                                 TenantService tenantService, AuditService auditService,
                                 NotificationService notificationService, ScheduledReportMailer reportMailer) {
        this.repository = repository;
        this.reportService = reportService;
        this.tenantService = tenantService;
        this.auditService = auditService;
        this.notificationService = notificationService;
        this.reportMailer = reportMailer;
    }

    public List<ScheduleDtos.ScheduleDto> list(UUID requestedOrgId) {
        UUID orgId = tenantService.resolve(requestedOrgId);
        return repository.findByOrganizationIdOrderByCreatedAtDesc(orgId).stream().map(this::toDto).toList();
    }

    @Transactional
    public ScheduleDtos.ScheduleDto create(UUID requestedOrgId, ScheduleDtos.ScheduleRequest request) {
        UUID orgId = tenantService.resolve(requestedOrgId);
        validate(request);
        ReportSchedule schedule = new ReportSchedule();
        schedule.organizationId = orgId;
        schedule.createdBy = CurrentUser.userId();
        apply(schedule, request);
        schedule.nextRunAt = nextRun(schedule);
        schedule = repository.save(schedule);
        auditService.log("REPORT_SCHEDULE_CREATED", "REPORT_SCHEDULE", schedule.id.toString(), schedule.name);
        return toDto(schedule);
    }

    @Transactional
    public ScheduleDtos.ScheduleDto update(UUID requestedOrgId, UUID scheduleId, ScheduleDtos.ScheduleRequest request) {
        UUID orgId = tenantService.resolve(requestedOrgId);
        validate(request);
        ReportSchedule schedule = schedule(orgId, scheduleId);
        apply(schedule, request);
        schedule.nextRunAt = nextRun(schedule);
        schedule = repository.save(schedule);
        auditService.log("REPORT_SCHEDULE_UPDATED", "REPORT_SCHEDULE", schedule.id.toString(), schedule.name);
        return toDto(schedule);
    }

    @Transactional
    public ScheduleDtos.ScheduleDto toggle(UUID requestedOrgId, UUID scheduleId) {
        UUID orgId = tenantService.resolve(requestedOrgId);
        ReportSchedule schedule = schedule(orgId, scheduleId);
        schedule.active = !schedule.active;
        schedule.nextRunAt = schedule.active ? nextRun(schedule) : null;
        schedule = repository.save(schedule);
        auditService.log(schedule.active ? "REPORT_SCHEDULE_ACTIVATED" : "REPORT_SCHEDULE_PAUSED",
                "REPORT_SCHEDULE", schedule.id.toString(), schedule.name);
        return toDto(schedule);
    }

    @Transactional
    public void delete(UUID requestedOrgId, UUID scheduleId) {
        UUID orgId = tenantService.resolve(requestedOrgId);
        ReportSchedule schedule = schedule(orgId, scheduleId);
        repository.delete(schedule);
        auditService.log("REPORT_SCHEDULE_DELETED", "REPORT_SCHEDULE", schedule.id.toString(), schedule.name);
    }

    @Transactional
    public ScheduleDtos.RunResult runNow(UUID requestedOrgId, UUID scheduleId) {
        UUID orgId = tenantService.resolve(requestedOrgId);
        ReportSchedule schedule = schedule(orgId, scheduleId);
        return execute(schedule, CurrentUser.userId());
    }

    @Transactional
    public ScheduleDtos.RunResult executeSchedule(UUID scheduleId) {
        ReportSchedule schedule = repository.findById(scheduleId)
                .orElseThrow(() -> new ApiException("Report schedule not found", HttpStatus.NOT_FOUND));
        if (!schedule.active) return new ScheduleDtos.RunResult(schedule.id, schedule.lastReportId, "SKIPPED",
                "Schedule is paused");
        return execute(schedule, schedule.createdBy);
    }

    @Transactional
    public void markFailed(UUID scheduleId, String message) {
        repository.findById(scheduleId).ifPresent(schedule -> {
            schedule.lastRunAt = Instant.now();
            schedule.lastStatus = "FAILED";
            schedule.lastMessage = truncate(message, 1000);
            schedule.nextRunAt = nextRun(schedule);
            repository.save(schedule);
        });
    }

    private ScheduleDtos.RunResult execute(ReportSchedule schedule, UUID generatedBy) {
        LocalDate[] period = period(schedule.frequency);
        ReportDtos.ReportDto report = generateForSchedule(schedule,
                new ReportDtos.GenerateRequest(schedule.reportType, period[0], period[1], schedule.format),
                generatedBy);
        schedule.lastRunAt = Instant.now();
        schedule.lastStatus = "COMPLETED";
        schedule.lastReportId = report.id();
        String delivery = recipients(schedule.recipients);
        String deliveryMessage = reportMailer.deliver(schedule, report);
        String message = report.title() + " generated";
        if (deliveryMessage != null) {
            message += "; " + deliveryMessage;
        } else if (!delivery.isEmpty()) {
            message += "; recipients: " + delivery;
        }
        schedule.lastMessage = truncate(message, 1000);
        schedule.nextRunAt = nextRun(schedule);
        repository.save(schedule);
        auditService.log(schedule.organizationId, generatedBy, null, "REPORT_SCHEDULE_RUN",
                "REPORT_SCHEDULE", schedule.id.toString(), schedule.lastMessage, null);
        try {
            String notificationBody = deliveryMessage == null ? report.title() : report.title() + ". " + deliveryMessage;
            notificationService.create(schedule.organizationId, null, NotificationType.SYSTEM,
                    "Scheduled report ready", notificationBody,
                    "INFO", "{\"scheduleId\":\"" + schedule.id + "\",\"reportId\":\"" + report.id() + "\"}");
        } catch (Exception ignored) {
            // Notification delivery is best-effort; the generated report is persisted.
        }
        return new ScheduleDtos.RunResult(schedule.id, report.id(), "COMPLETED", schedule.lastMessage);
    }

    private ReportDtos.ReportDto generateForSchedule(ReportSchedule schedule, ReportDtos.GenerateRequest request,
                                                     UUID generatedBy) {
        SecurityContext previous = SecurityContextHolder.getContext();
        try {
            AuthenticatedUser principal = new AuthenticatedUser(generatedBy, null, schedule.organizationId,
                    Set.of(), false);
            SecurityContext systemContext = SecurityContextHolder.createEmptyContext();
            systemContext.setAuthentication(new UsernamePasswordAuthenticationToken(principal, null,
                    principal.authorities()));
            SecurityContextHolder.setContext(systemContext);
            return reportService.generateForOrganization(schedule.organizationId, request, generatedBy);
        } finally {
            SecurityContextHolder.setContext(previous);
        }
    }

    private void validate(ScheduleDtos.ScheduleRequest request) {
        require(request != null, "Schedule payload is required");
        require(request.name() != null && !request.name().isBlank(), "Schedule name is required");
        require(request.reportType() != null && !request.reportType().isBlank(), "Report type is required");
        String format = normalize(request.format() == null ? "CSV" : request.format());
        require(FORMATS.contains(format), "Format must be CSV or PDF");
        String frequency = normalize(request.frequency() == null ? "MONTHLY" : request.frequency());
        require(FREQUENCIES.contains(frequency), "Frequency must be DAILY, WEEKLY or MONTHLY");
        if ("WEEKLY".equals(frequency) && request.dayOfWeek() != null) {
            require(request.dayOfWeek() >= 1 && request.dayOfWeek() <= 7, "dayOfWeek must be 1 (Mon) to 7 (Sun)");
        }
        if ("MONTHLY".equals(frequency) && request.dayOfMonth() != null) {
            require(request.dayOfMonth() >= 1 && request.dayOfMonth() <= 28, "dayOfMonth must be 1 to 28");
        }
        String channel = normalize(request.deliveryChannel() == null ? "NOTIFICATION" : request.deliveryChannel());
        require(CHANNELS.contains(channel), "Delivery channel must be NOTIFICATION or EMAIL");
        if ("EMAIL".equals(channel)) {
            require(request.recipients() != null && !request.recipients().isBlank(),
                    "Recipients are required for EMAIL delivery");
        }
        validateRecipients(request.recipients());
    }

    private void validateRecipients(String recipients) {
        if (recipients == null || recipients.isBlank()) return;
        try {
            InternetAddress[] addresses = InternetAddress.parse(recipients, true);
            require(addresses.length > 0, "Recipients must contain at least one email address");
            for (InternetAddress address : addresses) {
                address.validate();
                require(address.getAddress() != null && address.getAddress().contains("@"),
                        "Recipients must be valid email addresses");
            }
        } catch (AddressException ex) {
            throw new ApiException("Recipients must be valid email addresses", HttpStatus.BAD_REQUEST);
        }
    }

    private void apply(ReportSchedule schedule, ScheduleDtos.ScheduleRequest request) {
        schedule.name = request.name().trim();
        schedule.reportType = request.reportType().trim().toUpperCase(Locale.ROOT);
        schedule.format = normalize(request.format() == null ? "CSV" : request.format());
        schedule.frequency = normalize(request.frequency() == null ? "MONTHLY" : request.frequency());
        schedule.dayOfWeek = "WEEKLY".equals(schedule.frequency) ? (request.dayOfWeek() == null ? 1 : request.dayOfWeek()) : null;
        schedule.dayOfMonth = "MONTHLY".equals(schedule.frequency) ? (request.dayOfMonth() == null ? 1 : request.dayOfMonth()) : null;
        schedule.recipients = request.recipients() == null || request.recipients().isBlank() ? null : request.recipients().trim();
        schedule.deliveryChannel = normalize(request.deliveryChannel() == null ? "NOTIFICATION" : request.deliveryChannel());
        schedule.active = request.active() == null || request.active();
    }

    private Instant nextRun(ReportSchedule schedule) {
        ZonedDateTime base = Instant.now().atZone(ZoneOffset.UTC);
        ZonedDateTime next = switch (schedule.frequency) {
            case "DAILY" -> base.toLocalDate().plusDays(1).atTime(6, 0).atZone(ZoneOffset.UTC);
            case "WEEKLY" -> {
                int target = schedule.dayOfWeek == null ? 1 : schedule.dayOfWeek;
                LocalDate date = base.toLocalDate().plusDays(1);
                while (date.getDayOfWeek().getValue() != target) date = date.plusDays(1);
                yield date.atTime(6, 0).atZone(ZoneOffset.UTC);
            }
            case "MONTHLY" -> {
                LocalDate firstOfNext = base.toLocalDate().withDayOfMonth(1).plusMonths(1);
                int day = Math.min(schedule.dayOfMonth == null ? 1 : schedule.dayOfMonth, firstOfNext.lengthOfMonth());
                yield firstOfNext.withDayOfMonth(day).atTime(6, 0).atZone(ZoneOffset.UTC);
            }
            default -> base.plusDays(1);
        };
        return next.toInstant();
    }

    private LocalDate[] period(String frequency) {
        LocalDate today = LocalDate.now();
        return switch (frequency) {
            case "DAILY" -> new LocalDate[]{today.minusDays(1), today.minusDays(1)};
            case "WEEKLY" -> new LocalDate[]{today.minusWeeks(1), today.minusDays(1)};
            default -> {
                LocalDate lastMonth = today.withDayOfMonth(1).minusDays(1);
                yield new LocalDate[]{lastMonth.withDayOfMonth(1), lastMonth};
            }
        };
    }

    private String recipients(String value) {
        if (value == null) return "";
        return String.join(", ", value.split(",")).trim();
    }

    private ReportSchedule schedule(UUID orgId, UUID scheduleId) {
        ReportSchedule schedule = repository.findById(scheduleId)
                .orElseThrow(() -> new ApiException("Report schedule not found", HttpStatus.NOT_FOUND));
        require(schedule.organizationId.equals(orgId), "Report schedule is outside your organization",
                HttpStatus.FORBIDDEN);
        return schedule;
    }

    private String normalize(String value) {
        return value == null ? null : value.trim().toUpperCase(Locale.ROOT);
    }

    private String truncate(String value, int max) {
        if (value == null) return null;
        return value.length() <= max ? value : value.substring(0, max);
    }

    private void require(boolean condition, String message) {
        if (!condition) throw new ApiException(message, HttpStatus.BAD_REQUEST);
    }

    private void require(boolean condition, String message, HttpStatus status) {
        if (!condition) throw new ApiException(message, status);
    }

    private ScheduleDtos.ScheduleDto toDto(ReportSchedule schedule) {
        return new ScheduleDtos.ScheduleDto(schedule.id, schedule.name, schedule.reportType, schedule.format,
                schedule.frequency, schedule.dayOfWeek, schedule.dayOfMonth, schedule.recipients,
                schedule.deliveryChannel, schedule.active, schedule.nextRunAt, schedule.lastRunAt,
                schedule.lastStatus, schedule.lastMessage, schedule.lastReportId, schedule.createdAt);
    }
}
