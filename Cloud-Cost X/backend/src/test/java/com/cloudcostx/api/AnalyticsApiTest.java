package com.cloudcostx.api;

import com.cloudcostx.support.AbstractApiTest;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

class AnalyticsApiTest extends AbstractApiTest {

    @Test
    void summaryAndBreakdownReflectRealBillingRecords() throws Exception {
        TestOrganization org = organizationWithAdmin("analytics-org");
        seedBilling(org.id(), "a1", LocalDate.of(2026, 1, 10), "AWS", "AmazonEC2", new BigDecimal("100.00"));
        seedBilling(org.id(), "a2", LocalDate.of(2026, 1, 11), "AWS", "AmazonS3", new BigDecimal("50.00"));
        seedBilling(org.id(), "a3", LocalDate.of(2026, 1, 12), "AZURE", "Virtual Machines", new BigDecimal("25.00"));

        JsonNode summary = jsonResult(get("/v1/analytics/summary")
                .header("Authorization", bearer(org.adminToken()))
                .header("X-Organization-Id", org.id().toString())
                .param("from", "2026-01-01")
                .param("to", "2026-01-31"), HttpStatus.OK);
        assertEquals(0, new BigDecimal("175.00").compareTo(summary.path("totalCost").decimalValue()));
        assertEquals(3, summary.path("recordCount").asInt());

        JsonNode breakdown = jsonResult(get("/v1/analytics/breakdown/provider")
                .header("Authorization", bearer(org.adminToken()))
                .header("X-Organization-Id", org.id().toString())
                .param("from", "2026-01-01")
                .param("to", "2026-01-31"), HttpStatus.OK);
        assertTrue(breakdown.isArray());
        assertTrue(breakdown.size() >= 2);
        assertEquals("AWS", breakdown.get(0).path("key").asText());
    }
}
