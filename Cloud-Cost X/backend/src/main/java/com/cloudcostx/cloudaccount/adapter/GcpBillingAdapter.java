package com.cloudcostx.cloudaccount.adapter;

import com.cloudcostx.cloudaccount.domain.CloudAccount;
import com.cloudcostx.cloudaccount.domain.CloudCredentialReference;
import com.cloudcostx.cloudaccount.domain.ProviderCode;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

@Component
public class GcpBillingAdapter implements CloudProviderAdapter {
    @Override
    public ProviderCode provider() {
        return ProviderCode.GCP;
    }

    @Override
    public AdapterHealth checkHealth(CloudAccount account, List<CloudCredentialReference> references) {
        boolean configured = System.getenv("GCP_BILLING_EXPORT_URI") != null
                && System.getenv("GOOGLE_API_TOKEN") != null;
        return new AdapterHealth(configured,
                configured ? "GCP billing export environment is configured"
                        : "GCP billing export is not configured. Set GCP_BILLING_EXPORT_URI and GOOGLE_API_TOKEN.",
                Instant.now().toString());
    }

    @Override
    public List<NormalizedBillingRow> fetchCosts(CloudAccount account, LocalDate from, LocalDate to,
                                                 List<CloudCredentialReference> references) {
        String uri = System.getenv("GCP_BILLING_EXPORT_URI");
        String token = System.getenv("GOOGLE_API_TOKEN");
        if (uri == null || token == null) {
            throw new IllegalStateException("GCP billing export integration is not configured");
        }
        try {
            java.net.http.HttpClient client = java.net.http.HttpClient.newHttpClient();
            var request = java.net.http.HttpRequest.newBuilder(java.net.URI.create(uri))
                    .header("Authorization", "Bearer " + token)
                    .timeout(java.time.Duration.ofSeconds(60))
                    .GET().build();
            var response = client.send(request, java.net.http.HttpResponse.BodyHandlers.ofInputStream());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new IllegalStateException("GCP billing export returned HTTP " + response.statusCode());
            }
            return CsvBillingParser.parse(response.body(), ProviderCode.GCP, account.accountIdentifier, "GCP_EXPORT");
        } catch (IllegalStateException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new IllegalStateException("GCP ingestion failed: " + ex.getMessage(), ex);
        }
    }
}
