package com.cloudcostx.schedule.service;

import com.cloudcostx.reporting.dto.ReportDtos;
import com.cloudcostx.reporting.service.ReportService;
import com.cloudcostx.schedule.domain.ReportSchedule;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.support.DefaultListableBeanFactory;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ScheduledReportMailerTest {

    @Test
    void sendsEmailWithReportAttachment() throws Exception {
        CapturingMailSender sender = new CapturingMailSender();
        DefaultListableBeanFactory beans = new DefaultListableBeanFactory();
        beans.registerSingleton("mailSender", sender);
        ObjectProvider<JavaMailSender> provider = beans.getBeanProvider(JavaMailSender.class);

        ReportSchedule schedule = new ReportSchedule();
        schedule.id = UUID.randomUUID();
        schedule.deliveryChannel = "EMAIL";
        schedule.recipients = "finance@example.com; ops@example.com";

        ReportDtos.ReportDto report = new ReportDtos.ReportDto(UUID.randomUUID(), "MONTHLY_SPEND", "Monthly spend",
                LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 31), "CSV", Instant.now());

        String result = new ScheduledReportMailer(provider, new StubReportService(), "reports@example.com")
                .deliver(schedule, report);

        assertEquals("Emailed to finance@example.com, ops@example.com", result);
        assertNotNull(sender.sent);
        assertEquals("reports@example.com", sender.sent.getFrom()[0].toString());
        assertTrue(sender.sent.getSubject().contains("Monthly spend"));
        assertEquals(2, sender.sent.getAllRecipients().length);
    }

    private static final class CapturingMailSender extends JavaMailSenderImpl {
        private MimeMessage sent;

        @Override
        public void send(MimeMessage mimeMessage) {
            this.sent = mimeMessage;
        }
    }

    private static final class StubReportService extends ReportService {
        StubReportService() {
            super(null, null, null, null, null, null, null);
        }

        @Override
        public byte[] renderForDelivery(UUID reportId) {
            return "section,key,value\n".getBytes(StandardCharsets.UTF_8);
        }
    }
}
