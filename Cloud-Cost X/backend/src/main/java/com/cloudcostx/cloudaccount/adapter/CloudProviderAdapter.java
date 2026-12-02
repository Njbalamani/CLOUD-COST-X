package com.cloudcostx.cloudaccount.adapter;

import com.cloudcostx.cloudaccount.domain.CloudAccount;
import com.cloudcostx.cloudaccount.domain.CloudCredentialReference;
import com.cloudcostx.cloudaccount.domain.ProviderCode;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public interface CloudProviderAdapter {
    ProviderCode provider();

    AdapterHealth checkHealth(CloudAccount account, List<CloudCredentialReference> references);

    List<NormalizedBillingRow> fetchCosts(CloudAccount account, LocalDate from, LocalDate to,
                                          List<CloudCredentialReference> references);

    record AdapterHealth(boolean connected, String message, String checkedAt) {}

    record NormalizedBillingRow(
            LocalDate date,
            String service,
            String region,
            String resourceId,
            BigDecimal amount,
            String currency,
            BigDecimal usageQuantity,
            String usageUnit,
            String externalId,
            String description,
            String projectCode,
            String departmentCode,
            String costCenterCode
    ) {}
}
