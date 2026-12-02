package com.cloudcostx.cloudaccount.adapter;

import com.cloudcostx.cloudaccount.domain.CloudAccount;
import com.cloudcostx.cloudaccount.domain.CloudCredentialReference;
import com.cloudcostx.cloudaccount.domain.ProviderCode;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Component
public class AzureCostAdapter implements CloudProviderAdapter {
    private final ObjectMapper objectMapper;

    public AzureCostAdapter(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public ProviderCode provider() {
        return ProviderCode.AZURE;
    }

    @Override
    public AdapterHealth checkHealth(CloudAccount account, List<CloudCredentialReference> references) {
        if (!configured()) {
            return new AdapterHealth(false,
                    "Azure Cost Management is not configured. Set AZURE_COST_MANAGEMENT_ENDPOINT and AZURE_API_TOKEN.",
                    Instant.now().toString());
        }
        try {
            HttpResponse<String> response = request();
            boolean ok = response.statusCode() >= 200 && response.statusCode() < 300;
            return new AdapterHealth(ok, ok ? "Azure Cost Management responded successfully"
                    : "Azure returned HTTP " + response.statusCode(), Instant.now().toString());
        } catch (Exception ex) {
            return new AdapterHealth(false, "Azure check failed: " + ex.getClass().getSimpleName(),
                    Instant.now().toString());
        }
    }

    @Override
    public List<NormalizedBillingRow> fetchCosts(CloudAccount account, LocalDate from, LocalDate to,
                                                 List<CloudCredentialReference> references) {
        if (!configured()) throw new IllegalStateException("Azure Cost Management integration is not configured");
        try {
            HttpResponse<String> response = request();
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new IllegalStateException("Azure Cost Management returned HTTP " + response.statusCode());
            }
            JsonNode root = objectMapper.readTree(response.body());
            JsonNode rows = root.path("properties").path("rows");
            List<NormalizedBillingRow> result = new ArrayList<>();
            if (rows.isArray()) {
                for (JsonNode row : rows) {
                    String dateText = row.path("BillingDate").asText(row.path("UsageDate").asText(""));
                    if (dateText.length() >= 10) dateText = dateText.substring(0, 10);
                    if (dateText.isBlank()) continue;
                    LocalDate date = LocalDate.parse(dateText);
                    if (date.isBefore(from) || date.isAfter(to)) continue;
                    String service = row.path("ServiceName").asText("UNKNOWN");
                    String region = row.path("ResourceLocation").asText("GLOBAL");
                    BigDecimal amount = row.path("PreTaxCost").decimalValue();
                    String currency = row.path("Currency").asText("USD");
                    String resourceId = row.path("ResourceId").asText(null);
                    String externalId = "AZURE|" + account.accountIdentifier + "|" + date + "|"
                            + service + "|" + region + "|" + (resourceId == null ? "" : resourceId.hashCode());
                    result.add(new NormalizedBillingRow(date, service, region, resourceId, amount, currency,
                            BigDecimal.ZERO, "USD", externalId, "Azure Cost Management export", null, null, null));
                }
            }
            return result;
        } catch (IllegalStateException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new IllegalStateException("Azure ingestion failed: " + ex.getMessage(), ex);
        }
    }

    private boolean configured() {
        return System.getenv("AZURE_COST_MANAGEMENT_ENDPOINT") != null
                && System.getenv("AZURE_API_TOKEN") != null;
    }

    private HttpResponse<String> request() throws Exception {
        HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(System.getenv("AZURE_COST_MANAGEMENT_ENDPOINT")))
                .header("Authorization", "Bearer " + System.getenv("AZURE_API_TOKEN"))
                .header("Accept", "application/json")
                .timeout(Duration.ofSeconds(30))
                .GET().build();
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }
}

