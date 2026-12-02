package com.cloudcostx.schedule.service;

import com.cloudcostx.reporting.dto.ReportDtos;
import com.cloudcostx.reporting.service.ReportService;
import com.cloudcostx.schedule.domain.ReportSchedule;
import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

import java.util.Arrays;

@Service
public class ScheduledReportMailer {
    private static final Logger log = LoggerFactory.getLogger(ScheduledReportMailer.class);

    private final ObjectProvider<JavaMailSender> mailSenderProvider;
    private final ReportService reportService;
    private final String from;

    public ScheduledReportMailer(ObjectProvider<JavaMailSender> mailSenderProvider, ReportService reportService,
                                 @Value("${app.report-mail.from:no-reply@cloudcostx.local}") String from) {
        this.mailSenderProvider = mailSenderProvider;
        this.reportService = reportService;
        this.from = from;
    }

    /**
     * Delivers a generated report by email when the schedule requests it.
     * Returns a human-readable delivery message, or {@code null} for non-email schedules.
     */
    public String deliver(ReportSchedule schedule, ReportDtos.ReportDto report) {
        if (!"EMAIL".equalsIgnoreCase(schedule.deliveryChannel)) return null;
        String[] recipients = recipients(schedule.recipients);
        if (recipients.length == 0) {
            return "EMAIL requested but no recipients configured";
        }
        JavaMailSender sender = mailSenderProvider.getIfAvailable();
        if (sender == null) {
            return "EMAIL requested but mail is not configured; recipients: " + String.join(", ", recipients);
        }
        try {
            MimeMessage message = sender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            helper.setFrom(from);
            helper.setTo(recipients);
            helper.setSubject("CloudCostX scheduled report: " + report.title());
            helper.setText("Your scheduled CloudCostX report is attached.\n\n"
                    + "Report: " + report.title() + "\n"
                    + "Period: " + report.periodStart() + " to " + report.periodEnd() + "\n"
                    + "Format: " + report.format());
            boolean pdf = "PDF".equalsIgnoreCase(report.format());
            byte[] content = reportService.renderForDelivery(report.id());
            helper.addAttachment(fileName(report) + "." + (pdf ? "pdf" : "csv"),
                    new ByteArrayResource(content), pdf ? "application/pdf" : "text/csv");
            sender.send(message);
            return "Emailed to " + String.join(", ", recipients);
        } catch (Exception ex) {
            log.warn("Scheduled report email failed for schedule {}: {}", schedule.id, ex.getMessage());
            return "Email delivery failed: " + ex.getMessage();
        }
    }

    private String[] recipients(String value) {
        if (value == null || value.isBlank()) return new String[0];
        return Arrays.stream(value.split("[,;\\s]+"))
                .map(String::trim)
                .filter(item -> !item.isEmpty())
                .toArray(String[]::new);
    }

    private String fileName(ReportDtos.ReportDto report) {
        String safe = report.title() == null ? "report" : report.title().replaceAll("[^A-Za-z0-9._-]+", "-");
        return safe.length() > 80 ? safe.substring(0, 80) : safe;
    }
}
