package com.cloudcostx.api;

import com.cloudcostx.support.AbstractApiTest;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

class AnomalyAndForecastApiTest extends AbstractApiTest {

    @Test
    void detectAnomalyAndGenerateForecast() throws Exception {
        TestOrganization org = organizationWithAdmin("anomaly-org");
        LocalDate start = LocalDate.of(2026, 1, 1);
        for (int i = 0; i < 14; i++) {
            seedBilling(org.id(), "base-" + i, start.plusDays(i), "AWS", "AmazonEC2", new BigDecimal("10.00"));
        }
        seedBilling(org.id(), "spike", start.plusDays(14), "AWS", "AmazonEC2", new BigDecimal("120.00"));

        JsonNode anomalies = jsonResult(post("/v1/anomalies/detect")
                .header("Authorization", bearer(org.adminToken()))
                .header("X-Organization-Id", org.id().toString())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("from", "2026-01-01", "to", "2026-01-15"))), HttpStatus.OK);
        assertTrue(anomalies.isArray());
        assertTrue(anomalies.size() > 0);
        JsonNode first = anomalies.get(0);
        assertNotNull(first.path("explanation").asText());
        assertFalse(first.path("explanation").asText().isBlank());
        assertNotNull(first.path("method").asText());

        for (int m = 1; m <= 4; m++) {
            for (int d = 0; d < 5; d++) {
                seedBilling(org.id(), "f-" + m + "-" + d, LocalDate.of(2025, m, 1).plusDays(d),
                        "AWS", "AmazonEC2", new BigDecimal(100 * m));
            }
        }
        JsonNode forecast = jsonResult(post("/v1/forecasts/generate")
                .header("Authorization", bearer(org.adminToken()))
                .header("X-Organization-Id", org.id().toString())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("scopeType", "ORGANIZATION", "period", "MONTHLY", "monthsAhead", 1))), HttpStatus.OK);
        assertTrue(forecast.path("forecastAmount").decimalValue().compareTo(BigDecimal.ZERO) >= 0);
        assertEquals("ordinary_least_squares_linear_trend", forecast.path("method").asText());
        assertFalse(forecast.path("assumptions").asText().isBlank());
    }

    @Test
    void anomalyDetectionHandlesNonTerminatingStandardDeviation() throws Exception {
        TestOrganization org = organizationWithAdmin("anomaly-precision-org");
        LocalDate start = LocalDate.of(2026, 2, 1);
        BigDecimal[] baseline = {new BigDecimal("10.03"), new BigDecimal("10.11"), new BigDecimal("9.87"),
                new BigDecimal("10.29"), new BigDecimal("9.93"), new BigDecimal("10.41"), new BigDecimal("9.77"),
                new BigDecimal("10.19"), new BigDecimal("9.99"), new BigDecimal("10.07"), new BigDecimal("9.91"),
                new BigDecimal("10.23"), new BigDecimal("9.83"), new BigDecimal("10.13")};
        for (int i = 0; i < baseline.length; i++) {
            seedBilling(org.id(), "pbase-" + i, start.plusDays(i), "AWS", "AmazonEC2", baseline[i]);
        }
        seedBilling(org.id(), "pspike", start.plusDays(14), "AWS", "AmazonEC2", new BigDecimal("125.00"));

        JsonNode anomalies = jsonResult(post("/v1/anomalies/detect")
                .header("Authorization", bearer(org.adminToken()))
                .header("X-Organization-Id", org.id().toString())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("from", "2026-02-01", "to", "2026-02-15"))), HttpStatus.OK);
        assertTrue(anomalies.size() > 0);
        assertTrue(anomalies.get(0).path("explanation").asText().contains("standard deviation"));
    }
}
