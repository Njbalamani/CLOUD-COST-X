package com.cloudcostx.api;

import com.cloudcostx.support.AbstractApiTest;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

class CloudAccountApiTest extends AbstractApiTest {

    @Test
    void listsProviderCatalogAndRegistersAccount() throws Exception {
        TestOrganization org = organizationWithAdmin("accounts-org");

        JsonNode providers = jsonResult(get("/v1/cloud-accounts/providers")
                .header("Authorization", bearer(org.adminToken()))
                .header("X-Organization-Id", org.id().toString()), HttpStatus.OK);

        Set<String> codes = new HashSet<>();
        providers.forEach(p -> codes.add(p.path("code").asText()));
        assertEquals(Set.of("AWS", "AZURE", "GCP"), codes);

        JsonNode created = jsonResult(post("/v1/cloud-accounts")
                .header("Authorization", bearer(org.adminToken()))
                .header("X-Organization-Id", org.id().toString())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of(
                        "provider", "AWS",
                        "accountIdentifier", "111122223333",
                        "displayName", "Primary AWS",
                        "accountType", "PRODUCTION",
                        "integrationMode", "CSV_IMPORT"
                ))), HttpStatus.OK);

        assertEquals("AWS", created.path("provider").asText());
        assertEquals("IMPORT_ONLY", created.path("status").asText());
        assertTrue(created.path("active").asBoolean());

        JsonNode accounts = jsonResult(get("/v1/cloud-accounts")
                .header("Authorization", bearer(org.adminToken()))
                .header("X-Organization-Id", org.id().toString()), HttpStatus.OK);
        assertEquals(1, accounts.size());
        assertEquals("111122223333", accounts.get(0).path("accountIdentifier").asText());
    }
}
