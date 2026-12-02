package com.cloudcostx.api;

import com.cloudcostx.support.AbstractApiTest;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;

import java.time.LocalDate;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

class AuthFlowTest extends AbstractApiTest {

    @Test
    void registersOrganizationLogsInAndAccessesProtectedEndpoint() throws Exception {
        TestOrganization organization = organizationWithAdmin("auth-org");

        JsonNode me = jsonResult(get("/v1/auth/me")
                .header(HttpHeaders.AUTHORIZATION, bearer(organization.adminToken())), HttpStatus.OK);

        assertEquals(organization.adminUserId().toString(), me.path("userId").asText());
        assertEquals(organization.adminEmail(), me.path("email").asText());
        assertEquals(organization.id().toString(), me.path("organizationId").asText());
        assertTrue(me.path("permissions").toString().contains("COST_READ"));

        JsonNode summary = jsonResult(get("/v1/analytics/summary")
                .header(HttpHeaders.AUTHORIZATION, bearer(organization.adminToken()))
                .param("from", LocalDate.of(2026, 1, 1).toString())
                .param("to", LocalDate.of(2026, 1, 31).toString()), HttpStatus.OK);

        assertEquals("USD", summary.path("currency").asText());
        assertEquals(0, summary.path("recordCount").asInt());
    }

    @Test
    void rejectsInvalidCredentials() throws Exception {
        organizationWithAdmin("auth-invalid-org");

        mockMvc.perform(post("/v1/auth/login")
                        .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                        .content(json(Map.of("email", "admin-auth-invalid-org@test.local",
                                "password", "WrongPass123!"))))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status()
                        .isUnauthorized());
    }
}
