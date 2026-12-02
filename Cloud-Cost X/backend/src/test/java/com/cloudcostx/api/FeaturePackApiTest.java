package com.cloudcostx.api;

import com.cloudcostx.schedule.repository.ReportScheduleRepository;
import com.cloudcostx.schedule.service.ReportScheduleScheduler;
import com.cloudcostx.schedule.service.ReportScheduleService;
import com.cloudcostx.support.AbstractApiTest;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.context.SecurityContextHolder;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class FeaturePackApiTest extends AbstractApiTest {

    @Autowired
    private ReportScheduleService reportScheduleService;
    @Autowired
    private ReportScheduleRepository reportScheduleRepository;

    @Test
    void allocationRulesApplyToBilling() throws Exception {
        TestOrganization org = organizationWithAdmin("alloc-org");
        seedBilling(org.id(), "a1", LocalDate.of(2026, 1, 5), "AWS", "AmazonEC2", new BigDecimal("50.00"));

        JsonNode rule = jsonResult(post("/v1/allocations/rules")
                .header("Authorization", bearer(org.adminToken()))
                .header("X-Organization-Id", org.id().toString())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of(
                        "name", "AWS to platform",
                        "provider", "AWS",
                        "targetDepartmentId", UUID.randomUUID().toString(),
                        "priority", 10
                ))), HttpStatus.OK);
        assertEquals("AWS to platform", rule.path("name").asText());

        JsonNode applied = jsonResult(post("/v1/allocations/apply")
                .header("Authorization", bearer(org.adminToken()))
                .header("X-Organization-Id", org.id().toString())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("from", "2026-01-01", "to", "2026-01-31", "overwrite", true))),
                HttpStatus.OK);
        assertEquals(1, applied.path("matched").asInt());

        JsonNode allocations = jsonResult(get("/v1/allocations")
                .header("Authorization", bearer(org.adminToken()))
                .header("X-Organization-Id", org.id().toString()), HttpStatus.OK);
        assertEquals(1, allocations.size());
    }

    @Test
    void chargebackStatementGenerationAndIssue() throws Exception {
        TestOrganization org = organizationWithAdmin("cb-org");
        UUID departmentId = UUID.randomUUID();
        var record = seedBilling(org.id(), "cb1", LocalDate.of(2026, 1, 5), "AWS", "AmazonEC2",
                new BigDecimal("75.00"));
        record.departmentId = departmentId;
        billingRecordRepository.saveAndFlush(record);

        JsonNode statement = jsonResult(post("/v1/chargeback/statements")
                .header("Authorization", bearer(org.adminToken()))
                .header("X-Organization-Id", org.id().toString())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of(
                        "title", "January chargeback",
                        "dimension", "DEPARTMENT",
                        "from", "2026-01-01",
                        "to", "2026-01-31"
                ))), HttpStatus.OK);
        assertEquals("DRAFT", statement.path("status").asText());
        assertTrue(statement.path("totalAmount").decimalValue().compareTo(BigDecimal.ZERO) > 0);
        String statementId = statement.path("id").asText();

        JsonNode issued = jsonResult(post("/v1/chargeback/statements/" + statementId + "/issue")
                .header("Authorization", bearer(org.adminToken()))
                .header("X-Organization-Id", org.id().toString()), HttpStatus.OK);
        assertEquals("ISSUED", issued.path("status").asText());
    }

    @Test
    void scheduledReportCanRunOnDemand() throws Exception {
        TestOrganization org = organizationWithAdmin("sched-org");

        JsonNode schedule = jsonResult(post("/v1/report-schedules")
                .header("Authorization", bearer(org.adminToken()))
                .header("X-Organization-Id", org.id().toString())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of(
                        "name", "Monthly finance report",
                        "reportType", "MONTHLY_SPEND",
                        "format", "CSV",
                        "frequency", "MONTHLY",
                        "dayOfMonth", 1,
                        "deliveryChannel", "NOTIFICATION",
                        "active", true
                ))), HttpStatus.OK);
        assertEquals("MONTHLY", schedule.path("frequency").asText());
        String scheduleId = schedule.path("id").asText();

        JsonNode run = jsonResult(post("/v1/report-schedules/" + scheduleId + "/run")
                .header("Authorization", bearer(org.adminToken()))
                .header("X-Organization-Id", org.id().toString()), HttpStatus.OK);
        assertEquals("COMPLETED", run.path("status").asText());

        JsonNode list = jsonResult(get("/v1/report-schedules")
                .header("Authorization", bearer(org.adminToken()))
                .header("X-Organization-Id", org.id().toString()), HttpStatus.OK);
        assertEquals(1, list.size());
        assertTrue(list.get(0).path("lastReportId").asText().length() > 0);
    }

    @Test
    void emailScheduleReportsMailConfigurationStatus() throws Exception {
        TestOrganization org = organizationWithAdmin("sched-email-org");

        JsonNode schedule = jsonResult(post("/v1/report-schedules")
                .header("Authorization", bearer(org.adminToken()))
                .header("X-Organization-Id", org.id().toString())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of(
                        "name", "Emailed monthly report",
                        "reportType", "MONTHLY_SPEND",
                        "format", "CSV",
                        "frequency", "MONTHLY",
                        "recipients", "finance@example.com,ops@example.com",
                        "deliveryChannel", "EMAIL",
                        "active", true
                ))), HttpStatus.OK);
        String scheduleId = schedule.path("id").asText();

        JsonNode run = jsonResult(post("/v1/report-schedules/" + scheduleId + "/run")
                .header("Authorization", bearer(org.adminToken()))
                .header("X-Organization-Id", org.id().toString()), HttpStatus.OK);
        assertEquals("COMPLETED", run.path("status").asText());
        assertTrue(run.path("message").asText().contains("mail is not configured"));

        JsonNode list = jsonResult(get("/v1/report-schedules")
                .header("Authorization", bearer(org.adminToken()))
                .header("X-Organization-Id", org.id().toString()), HttpStatus.OK);
        assertTrue(list.get(0).path("lastMessage").asText().contains("finance@example.com"));
    }

    @Test
    void emailSchedulesRequireValidRecipients() throws Exception {
        TestOrganization org = organizationWithAdmin("sched-email-validation");

        jsonResult(post("/v1/report-schedules")
                .header("Authorization", bearer(org.adminToken()))
                .header("X-Organization-Id", org.id().toString())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of(
                        "name", "Email without recipients",
                        "reportType", "MONTHLY_SPEND",
                        "frequency", "MONTHLY",
                        "deliveryChannel", "EMAIL"
                ))), HttpStatus.BAD_REQUEST);

        jsonResult(post("/v1/report-schedules")
                .header("Authorization", bearer(org.adminToken()))
                .header("X-Organization-Id", org.id().toString())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of(
                        "name", "Email with invalid recipients",
                        "reportType", "MONTHLY_SPEND",
                        "frequency", "MONTHLY",
                        "recipients", "not-an-email",
                        "deliveryChannel", "EMAIL"
                ))), HttpStatus.BAD_REQUEST);
    }

    @Test
    void schedulerExecutionWorksWithoutSecurityContext() throws Exception {
        TestOrganization org = organizationWithAdmin("cron-org");
        JsonNode schedule = jsonResult(post("/v1/report-schedules")
                .header("Authorization", bearer(org.adminToken()))
                .header("X-Organization-Id", org.id().toString())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of(
                        "name", "System monthly report",
                        "reportType", "MONTHLY_SPEND",
                        "format", "CSV",
                        "frequency", "MONTHLY",
                        "active", true
                ))), HttpStatus.OK);

        SecurityContextHolder.clearContext();
        var result = reportScheduleService.executeSchedule(UUID.fromString(schedule.path("id").asText()));
        assertEquals("COMPLETED", result.status());
        assertTrue(result.reportId() != null);
    }

    @Test
    void exportGeneratesDownloadableCsv() throws Exception {
        TestOrganization org = organizationWithAdmin("export-org");
        seedCloudAccount(org.id(), com.cloudcostx.cloudaccount.domain.ProviderCode.AWS, "acct-123");

        JsonNode export = jsonResult(post("/v1/exports")
                .header("Authorization", bearer(org.adminToken()))
                .header("X-Organization-Id", org.id().toString())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("dataset", "ACCOUNTS", "format", "CSV"))), HttpStatus.OK);
        assertEquals("ACCOUNTS", export.path("dataset").asText());
        assertEquals(1, export.path("rowCount").asInt());
        String exportId = export.path("id").asText();

        JsonNode list = jsonResult(get("/v1/exports")
                .header("Authorization", bearer(org.adminToken()))
                .header("X-Organization-Id", org.id().toString()), HttpStatus.OK);
        assertEquals(1, list.size());

        mockMvc.perform(get("/v1/exports/" + exportId + "/download")
                        .header("Authorization", bearer(org.adminToken()))
                        .header("X-Organization-Id", org.id().toString()))
                .andExpect(status().isOk());
    }

    @Test
    void schedulerProcessesDueSchedules() throws Exception {
        TestOrganization org = organizationWithAdmin("cron-due-org");
        String scheduleId = jsonResult(post("/v1/report-schedules")
                .header("Authorization", bearer(org.adminToken()))
                .header("X-Organization-Id", org.id().toString())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of(
                        "name", "Due monthly report",
                        "reportType", "MONTHLY_SPEND",
                        "format", "CSV",
                        "frequency", "MONTHLY",
                        "active", true
                ))), HttpStatus.OK).path("id").asText();

        var schedule = reportScheduleRepository.findById(UUID.fromString(scheduleId)).orElseThrow();
        schedule.nextRunAt = Instant.now().minusSeconds(60);
        reportScheduleRepository.saveAndFlush(schedule);

        SecurityContextHolder.clearContext();
        new ReportScheduleScheduler(reportScheduleRepository, reportScheduleService).runDueSchedules();

        var reloaded = reportScheduleRepository.findById(UUID.fromString(scheduleId)).orElseThrow();
        assertEquals("COMPLETED", reloaded.lastStatus);
        assertTrue(reloaded.lastReportId != null);
    }

    @Test
    void exportSupportsJsonAndSpreadsheetXml() throws Exception {
        TestOrganization org = organizationWithAdmin("export-formats");
        seedCloudAccount(org.id(), com.cloudcostx.cloudaccount.domain.ProviderCode.AWS, "acct-fmt");

        String jsonId = jsonResult(post("/v1/exports")
                .header("Authorization", bearer(org.adminToken()))
                .header("X-Organization-Id", org.id().toString())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("dataset", "ACCOUNTS", "format", "JSON"))), HttpStatus.OK)
                .path("id").asText();
        var jsonDownload = mockMvc.perform(get("/v1/exports/" + jsonId + "/download")
                        .header("Authorization", bearer(org.adminToken()))
                        .header("X-Organization-Id", org.id().toString()))
                .andExpect(status().isOk()).andReturn();
        assertTrue(jsonDownload.getResponse().getContentAsString().startsWith("["));

        String xlsId = jsonResult(post("/v1/exports")
                .header("Authorization", bearer(org.adminToken()))
                .header("X-Organization-Id", org.id().toString())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("dataset", "ACCOUNTS", "format", "XLS"))), HttpStatus.OK)
                .path("id").asText();
        var xlsDownload = mockMvc.perform(get("/v1/exports/" + xlsId + "/download")
                        .header("Authorization", bearer(org.adminToken()))
                        .header("X-Organization-Id", org.id().toString()))
                .andExpect(status().isOk()).andReturn();
        assertTrue(xlsDownload.getResponse().getContentAsString().contains("<Workbook"));
    }

    @Test
    void savedViewsAreScopedAndDefaultable() throws Exception {
        TestOrganization org = organizationWithAdmin("view-org");

        JsonNode view = jsonResult(post("/v1/saved-views")
                .header("Authorization", bearer(org.adminToken()))
                .header("X-Organization-Id", org.id().toString())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of(
                        "name", "AWS resources",
                        "resourceType", "RESOURCES",
                        "filters", "{\"provider\":\"AWS\"}",
                        "shared", true
                ))), HttpStatus.OK);
        String viewId = view.path("id").asText();
        assertTrue(view.path("owned").asBoolean());
        assertTrue(view.path("shared").asBoolean());

        JsonNode list = jsonResult(get("/v1/saved-views?resourceType=RESOURCES")
                .header("Authorization", bearer(org.adminToken()))
                .header("X-Organization-Id", org.id().toString()), HttpStatus.OK);
        assertEquals(1, list.size());

        JsonNode asDefault = jsonResult(post("/v1/saved-views/" + viewId + "/default")
                .header("Authorization", bearer(org.adminToken()))
                .header("X-Organization-Id", org.id().toString()), HttpStatus.OK);
        assertTrue(asDefault.path("isDefault").asBoolean());

        jsonResult(delete("/v1/saved-views/" + viewId)
                .header("Authorization", bearer(org.adminToken()))
                .header("X-Organization-Id", org.id().toString()), HttpStatus.OK);
    }
}
