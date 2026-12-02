package com.cloudcostx.cloudaccount.dto;

import com.cloudcostx.cloudaccount.domain.AccountStatus;
import com.cloudcostx.cloudaccount.domain.ProviderCode;
import java.time.Instant;
import java.util.UUID;

public final class CloudAccountDtos {
    private CloudAccountDtos() {}

    public record RegisterRequest(ProviderCode provider, String accountIdentifier, String displayName,
                                  String accountType, String integrationMode, String secretReference,
                                  String credentialType, String externalId, String scopeDescription) {}

    public record StatusRequest(AccountStatus status) {}

    public record CredentialDto(UUID id, String secretReference, String credentialType,
                                String externalId, String scopeDescription, boolean active) {}

    public record AccountDto(UUID id, ProviderCode provider, String accountIdentifier, String displayName,
                             String accountType, AccountStatus status, String integrationMode,
                             Instant lastHealthCheckAt, String healthMessage, boolean active) {}

    public record HealthDto(boolean connected, String message, String checkedAt) {}

    public record ProviderDto(ProviderCode code, String displayName, String capabilities, boolean active) {}
}
