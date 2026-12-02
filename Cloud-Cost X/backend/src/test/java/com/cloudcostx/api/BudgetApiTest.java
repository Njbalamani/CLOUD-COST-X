package com.cloudcostx.api;

import com.cloudcostx.support.AbstractApiTest;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

class BudgetApiTest extends AbstractApiTest {

    @Test
    void createSubmitApproveAndConsumeBudget() throws Exception {
        TestOrganization org = organizationWithAdmin("budget-org");
        seedBilling(org.id(), "b1", LocalDate.of(2026, 1, 5), "AWS", "AmazonEC2", new BigDecimal("60.00"));
        seedBilling(org.id(), "b2", LocalDate.of(2026, 1, 6), "AWS", "AmazonS3", new BigDecimal("40.00"));

        JsonNode created = jsonResult(post("/v1/budgets")
                .header("Authorization", bearer(org.adminToken()))
                .header("X-Organization-Id", org.id().toString())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of(
                        "name", "January Budget",
                        "scope", "ORGANIZATION",
                        "period", "MONTHLY",
                        "amount", 100.00,
                        "currency", "USD",
                        "periodStart", "2026-01-01",
                        "periodEnd", "2026-01-31",
                        "thresholds", "50,75,90,100"
                ))), HttpStatus.OK);
        String budgetId = created.path("id").asText();
        assertEquals("DRAFT", created.path("approvalStatus").asText());

        JsonNode submitted = jsonResult(post("/v1/budgets/" + budgetId + "/submit")
                .header("Authorization", bearer(org.adminToken()))
                .header("X-Organization-Id", org.id().toString()), HttpStatus.OK);
        assertEquals("PENDING", submitted.path("approvalStatus").asText());

        JsonNode approved = jsonResult(post("/v1/budgets/" + budgetId + "/decision")
                .header("Authorization", bearer(org.adminToken()))
                .header("X-Organization-Id", org.id().toString())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("decision", "APPROVE", "notes", "ok"))), HttpStatus.OK);
        assertEquals("APPROVED", approved.path("approvalStatus").asText());

        JsonNode consumption = jsonResult(get("/v1/budgets/" + budgetId + "/consumption")
                .header("Authorization", bearer(org.adminToken()))
                .header("X-Organization-Id", org.id().toString()), HttpStatus.OK);
        assertEquals(0, new BigDecimal("100.00").compareTo(consumption.path("budgetAmount").decimalValue()));
        assertTrue(consumption.path("consumed").decimalValue().compareTo(BigDecimal.ZERO) > 0);
    }
}
