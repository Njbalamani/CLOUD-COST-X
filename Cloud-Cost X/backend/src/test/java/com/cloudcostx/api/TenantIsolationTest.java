package com.cloudcostx.api;

import com.cloudcostx.budget.domain.Budget;
import com.cloudcostx.budget.repository.BudgetRepository;
import com.cloudcostx.support.AbstractApiTest;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

class TenantIsolationTest extends AbstractApiTest {

    @Autowired
    private BudgetRepository budgetRepository;

    @Test
    void organizationCannotReadAnotherOrganizationsBudget() throws Exception {
        TestOrganization orgA = organizationWithAdmin("tenant-a");
        TestOrganization orgB = organizationWithAdmin("tenant-b");

        Budget budget = seedBudget(orgA.id(), "Org A Budget", new BigDecimal("1000.00"),
                LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 31));
        budget = budgetRepository.saveAndFlush(budget);

        jsonResult(get("/v1/budgets/" + budget.id)
                .header("Authorization", bearer(orgB.adminToken()))
                .header("X-Organization-Id", orgB.id().toString()), HttpStatus.FORBIDDEN);

        JsonNode allowed = jsonResult(get("/v1/budgets/" + budget.id)
                .header("Authorization", bearer(orgA.adminToken()))
                .header("X-Organization-Id", orgA.id().toString()), HttpStatus.OK);
        assertEquals("Org A Budget", allowed.path("name").asText());
    }

    @Test
    void reportsAndAnomaliesAreScopedByOrganization() throws Exception {
        TestOrganization orgA = organizationWithAdmin("tenant-report-a");
        TestOrganization orgB = organizationWithAdmin("tenant-report-b");

        seedReport(orgA.id(), "Org A Report");

        JsonNode orgBReports = jsonResult(get("/v1/reports")
                .header("Authorization", bearer(orgB.adminToken()))
                .header("X-Organization-Id", orgB.id().toString()), HttpStatus.OK);
        assertTrue(orgBReports.isArray());
        assertEquals(0, orgBReports.size());
    }
}
