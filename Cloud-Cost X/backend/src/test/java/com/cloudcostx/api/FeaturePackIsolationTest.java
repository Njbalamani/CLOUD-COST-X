package com.cloudcostx.api;

import com.cloudcostx.identity.domain.PlatformRole;
import com.cloudcostx.identity.domain.User;
import com.cloudcostx.organization.domain.OrganizationMembership;
import com.cloudcostx.organization.repository.OrganizationMembershipRepository;
import com.cloudcostx.support.AbstractApiTest;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;

import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

class FeaturePackIsolationTest extends AbstractApiTest {

    @Autowired
    private OrganizationMembershipRepository membershipRepository;

    private String addMember(UUID organizationId, String email) throws Exception {
        User user = new User();
        user.email = email.toLowerCase();
        user.passwordHash = passwordEncoder.encode("MemberPass123!");
        user.fullName = "View Member";
        user.active = true;
        user = userRepository.saveAndFlush(user);
        OrganizationMembership membership = new OrganizationMembership();
        membership.organization = organizationRepository.getReferenceById(organizationId);
        membership.user = user;
        membership.role = PlatformRole.VIEWER;
        membershipRepository.saveAndFlush(membership);
        return login(email, "MemberPass123!");
    }


    @Test
    void allocationRulesAndChargebackAreTenantScoped() throws Exception {
        TestOrganization orgA = organizationWithAdmin("iso-alloc-a");
        TestOrganization orgB = organizationWithAdmin("iso-alloc-b");

        String ruleId = jsonResult(post("/v1/allocations/rules")
                .header("Authorization", bearer(orgA.adminToken()))
                .header("X-Organization-Id", orgA.id().toString())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of(
                        "name", "Org A rule",
                        "provider", "AWS",
                        "targetDepartmentId", UUID.randomUUID().toString()
                ))), HttpStatus.OK).path("id").asText();

        JsonNode orgBRules = jsonResult(get("/v1/allocations/rules")
                .header("Authorization", bearer(orgB.adminToken()))
                .header("X-Organization-Id", orgB.id().toString()), HttpStatus.OK);
        assertEquals(0, orgBRules.size());

        jsonResult(delete("/v1/allocations/rules/" + ruleId)
                .header("Authorization", bearer(orgB.adminToken()))
                .header("X-Organization-Id", orgB.id().toString()), HttpStatus.FORBIDDEN);

        String statementId = jsonResult(post("/v1/chargeback/statements")
                .header("Authorization", bearer(orgA.adminToken()))
                .header("X-Organization-Id", orgA.id().toString())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("title", "Org A showback", "dimension", "DEPARTMENT"))),
                HttpStatus.OK).path("id").asText();

        JsonNode orgBStatements = jsonResult(get("/v1/chargeback/statements")
                .header("Authorization", bearer(orgB.adminToken()))
                .header("X-Organization-Id", orgB.id().toString()), HttpStatus.OK);
        assertEquals(0, orgBStatements.size());

        jsonResult(get("/v1/chargeback/statements/" + statementId + "/download")
                .header("Authorization", bearer(orgB.adminToken()))
                .header("X-Organization-Id", orgB.id().toString()), HttpStatus.FORBIDDEN);
    }

    @Test
    void schedulesAndExportsAreTenantScoped() throws Exception {
        TestOrganization orgA = organizationWithAdmin("iso-sched-a");
        TestOrganization orgB = organizationWithAdmin("iso-sched-b");

        String scheduleId = jsonResult(post("/v1/report-schedules")
                .header("Authorization", bearer(orgA.adminToken()))
                .header("X-Organization-Id", orgA.id().toString())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of(
                        "name", "Org A schedule",
                        "reportType", "MONTHLY_SPEND",
                        "format", "CSV",
                        "frequency", "MONTHLY"
                ))), HttpStatus.OK).path("id").asText();

        JsonNode orgBSchedules = jsonResult(get("/v1/report-schedules")
                .header("Authorization", bearer(orgB.adminToken()))
                .header("X-Organization-Id", orgB.id().toString()), HttpStatus.OK);
        assertEquals(0, orgBSchedules.size());

        jsonResult(post("/v1/report-schedules/" + scheduleId + "/run")
                .header("Authorization", bearer(orgB.adminToken()))
                .header("X-Organization-Id", orgB.id().toString()), HttpStatus.FORBIDDEN);

        String exportId = jsonResult(post("/v1/exports")
                .header("Authorization", bearer(orgA.adminToken()))
                .header("X-Organization-Id", orgA.id().toString())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("dataset", "ACCOUNTS", "format", "CSV"))), HttpStatus.OK)
                .path("id").asText();

        JsonNode orgBExports = jsonResult(get("/v1/exports")
                .header("Authorization", bearer(orgB.adminToken()))
                .header("X-Organization-Id", orgB.id().toString()), HttpStatus.OK);
        assertEquals(0, orgBExports.size());

        jsonResult(get("/v1/exports/" + exportId + "/download")
                .header("Authorization", bearer(orgB.adminToken()))
                .header("X-Organization-Id", orgB.id().toString()), HttpStatus.FORBIDDEN);
    }

    @Test
    void savedViewsAreTenantScoped() throws Exception {
        TestOrganization orgA = organizationWithAdmin("iso-view-a");
        TestOrganization orgB = organizationWithAdmin("iso-view-b");

        String viewId = jsonResult(post("/v1/saved-views")
                .header("Authorization", bearer(orgA.adminToken()))
                .header("X-Organization-Id", orgA.id().toString())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of(
                        "name", "Org A shared view",
                        "resourceType", "RESOURCES",
                        "filters", "{\"provider\":\"AWS\"}",
                        "shared", true
                ))), HttpStatus.OK).path("id").asText();

        JsonNode orgBViews = jsonResult(get("/v1/saved-views?resourceType=RESOURCES")
                .header("Authorization", bearer(orgB.adminToken()))
                .header("X-Organization-Id", orgB.id().toString()), HttpStatus.OK);
        assertEquals(0, orgBViews.size());

        jsonResult(delete("/v1/saved-views/" + viewId)
                .header("Authorization", bearer(orgB.adminToken()))
                .header("X-Organization-Id", orgB.id().toString()), HttpStatus.FORBIDDEN);
    }

    @Test
    void sharedSavedViewsAreVisibleToSameOrganizationMembers() throws Exception {
        TestOrganization org = organizationWithAdmin("view-share-org");
        String memberToken = addMember(org.id(), "viewer-view-share@test.local");

        jsonResult(post("/v1/saved-views")
                .header("Authorization", bearer(org.adminToken()))
                .header("X-Organization-Id", org.id().toString())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of(
                        "name", "Shared AWS view",
                        "resourceType", "RESOURCES",
                        "filters", "{\"provider\":\"AWS\"}",
                        "shared", true
                ))), HttpStatus.OK);
        jsonResult(post("/v1/saved-views")
                .header("Authorization", bearer(org.adminToken()))
                .header("X-Organization-Id", org.id().toString())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of(
                        "name", "Private AWS view",
                        "resourceType", "RESOURCES",
                        "filters", "{\"provider\":\"AWS\"}",
                        "shared", false
                ))), HttpStatus.OK);

        JsonNode memberViews = jsonResult(get("/v1/saved-views?resourceType=RESOURCES")
                .header("Authorization", bearer(memberToken))
                .header("X-Organization-Id", org.id().toString()), HttpStatus.OK);
        assertEquals(1, memberViews.size());
        assertEquals("Shared AWS view", memberViews.get(0).path("name").asText());
        assertFalse(memberViews.get(0).path("owned").asBoolean());
    }
}
