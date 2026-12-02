package com.cloudcostx.cloudaccount.adapter;

import com.cloudcostx.cloudaccount.domain.CloudAccount;
import com.cloudcostx.cloudaccount.domain.CloudCredentialReference;
import com.cloudcostx.cloudaccount.domain.ProviderCode;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.DefaultCredentialsProvider;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.costexplorer.CostExplorerClient;
import software.amazon.awssdk.services.costexplorer.model.DateInterval;
import software.amazon.awssdk.services.costexplorer.model.GetCostAndUsageRequest;
import software.amazon.awssdk.services.costexplorer.model.GetCostAndUsageResponse;
import software.amazon.awssdk.services.costexplorer.model.Granularity;
import software.amazon.awssdk.services.costexplorer.model.Group;
import software.amazon.awssdk.services.costexplorer.model.GroupDefinition;
import software.amazon.awssdk.services.costexplorer.model.GroupDefinitionType;
import software.amazon.awssdk.services.costexplorer.model.MetricValue;
import software.amazon.awssdk.services.costexplorer.model.ResultByTime;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Component
public class AwsCostExplorerAdapter implements CloudProviderAdapter {
    @Override
    public ProviderCode provider() {
        return ProviderCode.AWS;
    }

    @Override
    public AdapterHealth checkHealth(CloudAccount account, List<CloudCredentialReference> references) {
        try (CostExplorerClient client = client()) {
            LocalDate to = LocalDate.now().minusDays(1);
            client.getCostAndUsage(request(to.minusDays(6), to));
            return new AdapterHealth(true, "AWS Cost Explorer responded successfully", Instant.now().toString());
        } catch (Exception ex) {
            return new AdapterHealth(false,
                    "AWS Cost Explorer check failed: " + ex.getClass().getSimpleName(), Instant.now().toString());
        }
    }

    @Override
    public List<NormalizedBillingRow> fetchCosts(CloudAccount account, LocalDate from, LocalDate to,
                                                 List<CloudCredentialReference> references) {
        try (CostExplorerClient client = client()) {
            GetCostAndUsageResponse response = client.getCostAndUsage(request(from, to));
            List<NormalizedBillingRow> rows = new ArrayList<>();
            for (ResultByTime result : response.resultsByTime()) {
                if (Boolean.TRUE.equals(result.estimated())) continue;
                if (result.timePeriod() == null || result.timePeriod().start() == null) continue;
                LocalDate date = LocalDate.parse(result.timePeriod().start());
                for (Group group : result.groups()) {
                    List<String> keys = group.keys();
                    String service = keys.size() > 0 ? keys.get(0) : "UNKNOWN";
                    String region = keys.size() > 1 ? keys.get(1) : "GLOBAL";
                    MetricValue metric = group.metrics().get("UNBLENDED_COST");
                    BigDecimal amount = metric == null || metric.amount() == null
                            ? BigDecimal.ZERO : new BigDecimal(metric.amount());
                    String currency = metric == null || metric.unit() == null ? "USD" : metric.unit();
                    String externalId = "AWS-CE|" + account.accountIdentifier + "|" + date + "|" + service + "|" + region;
                    rows.add(new NormalizedBillingRow(date, service, region, null, amount, currency,
                            BigDecimal.ZERO, "USD", externalId, "AWS Cost Explorer UNBLENDED_COST",
                            null, null, null));
                }
            }
            return rows;
        } catch (Exception ex) {
            throw new IllegalStateException("AWS Cost Explorer ingestion failed: " + ex.getMessage(), ex);
        }
    }

    private GetCostAndUsageRequest request(LocalDate from, LocalDate to) {
        return GetCostAndUsageRequest.builder()
                .timePeriod(DateInterval.builder().start(from.toString()).end(to.plusDays(1).toString()).build())
                .granularity(Granularity.DAILY)
                .metrics("UNBLENDED_COST")
                .groupBy(GroupDefinition.builder().type(GroupDefinitionType.DIMENSION).key("SERVICE").build(),
                        GroupDefinition.builder().type(GroupDefinitionType.DIMENSION).key("REGION").build())
                .build();
    }

    private CostExplorerClient client() {
        String accessKey = System.getenv("AWS_ACCESS_KEY_ID");
        String secretKey = System.getenv("AWS_SECRET_ACCESS_KEY");
        var credentials = accessKey != null && secretKey != null
                ? StaticCredentialsProvider.create(AwsBasicCredentials.create(accessKey, secretKey))
                : DefaultCredentialsProvider.create();
        String region = System.getenv().getOrDefault("AWS_REGION", "us-east-1");
        return CostExplorerClient.builder()
                .region(Region.of(region))
                .credentialsProvider(credentials)
                .build();
    }
}
