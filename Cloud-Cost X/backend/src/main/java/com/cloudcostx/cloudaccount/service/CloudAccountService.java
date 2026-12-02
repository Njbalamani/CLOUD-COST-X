package com.cloudcostx.cloudaccount.service;

import com.cloudcostx.cloudaccount.adapter.CloudProviderAdapter;
import com.cloudcostx.cloudaccount.domain.*;
import com.cloudcostx.cloudaccount.dto.CloudAccountDtos;
import com.cloudcostx.cloudaccount.repository.CloudAccountRepository;
import com.cloudcostx.cloudaccount.repository.CloudCredentialReferenceRepository;
import com.cloudcostx.cloudaccount.repository.CloudProviderRepository;
import com.cloudcostx.common.audit.AuditService;
import com.cloudcostx.common.exception.ApiException;
import com.cloudcostx.ingestion.service.BillingImportService;
import com.cloudcostx.security.CurrentUser;
import com.cloudcostx.security.TenantService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class CloudAccountService {
    private final CloudAccountRepository accountRepository;
    private final CloudCredentialReferenceRepository credentialRepository;
    private final CloudProviderRepository providerRepository;
    private final com.cloudcostx.organization.repository.OrganizationRepository organizationRepository;
    private final BillingImportService billingImportService;
    private final TenantService tenantService;
    private final AuditService auditService;
    private final Map<ProviderCode, CloudProviderAdapter> adapters = new EnumMap<>(ProviderCode.class);

    public CloudAccountService(CloudAccountRepository accountRepository,
                               CloudCredentialReferenceRepository credentialRepository,
                               CloudProviderRepository providerRepository,
                               com.cloudcostx.organization.repository.OrganizationRepository organizationRepository,
                               BillingImportService billingImportService, TenantService tenantService,
                               AuditService auditService, List<CloudProviderAdapter> adapterList) {
        this.accountRepository = accountRepository;
        this.credentialRepository = credentialRepository;
        this.providerRepository = providerRepository;
        this.organizationRepository = organizationRepository;
        this.billingImportService = billingImportService;
        this.tenantService = tenantService;
        this.auditService = auditService;
        adapterList.forEach(adapter -> adapters.put(adapter.provider(), adapter));
    }

    public List<CloudAccountDtos.AccountDto> list(UUID requestedOrgId) {
        UUID orgId = tenantService.resolve(requestedOrgId);
        return accountRepository.findByOrganizationId(orgId).stream().map(this::toDto).toList();
    }

    public List<CloudAccountDtos.ProviderDto> providers() {
        return providerRepository.findAll().stream()
                .sorted(java.util.Comparator.comparing(p -> p.code))
                .map(p -> new CloudAccountDtos.ProviderDto(p.code, p.displayName, p.capabilities, p.active))
                .toList();
    }

    public CloudAccountDtos.AccountDto get(UUID requestedOrgId, UUID accountId) {
        UUID orgId = tenantService.resolve(requestedOrgId);
        return accountRepository.findByOrganizationIdAndId(orgId, accountId).map(this::toDto)
                .orElseThrow(() -> new ApiException("Cloud account not found", HttpStatus.NOT_FOUND));
    }

    @Transactional
    public CloudAccountDtos.AccountDto register(UUID requestedOrgId, CloudAccountDtos.RegisterRequest request) {
        UUID orgId = tenantService.resolve(requestedOrgId);
        require(request.provider() != null, "Provider is required");
        require(request.accountIdentifier() != null && !request.accountIdentifier().isBlank(), "Account identifier is required");
        require(request.displayName() != null && !request.displayName().isBlank(), "Display name is required");
        if (accountRepository.existsByOrganizationIdAndProviderAndAccountIdentifier(
                orgId, request.provider(), request.accountIdentifier())) {
            throw new ApiException("Cloud account already registered", HttpStatus.CONFLICT);
        }
        providerRepository.findByCode(request.provider())
                .orElseThrow(() -> new ApiException("Provider is not supported", HttpStatus.BAD_REQUEST));

        CloudAccount account = new CloudAccount();
        account.organization = organizationRepository.getReferenceById(orgId);
        account.provider = request.provider();
        account.accountIdentifier = request.accountIdentifier();
        account.displayName = request.displayName();
        account.accountType = request.accountType();
        String mode = request.integrationMode() == null ? "CSV_IMPORT" : request.integrationMode().toUpperCase();
        if (!mode.equals("CSV_IMPORT") && !mode.equals("PROVIDER_API")) {
            throw new ApiException("integrationMode must be CSV_IMPORT or PROVIDER_API", HttpStatus.BAD_REQUEST);
        }
        account.integrationMode = mode;
        account.status = mode.equals("PROVIDER_API") ? AccountStatus.DISCONNECTED : AccountStatus.IMPORT_ONLY;
        account.active = true;
        account = accountRepository.save(account);

        if (request.secretReference() != null && !request.secretReference().isBlank()) {
            CloudCredentialReference reference = new CloudCredentialReference();
            reference.cloudAccount = account;
            reference.secretReference = request.secretReference();
            reference.credentialType = request.credentialType() == null ? "ENVIRONMENT_REFERENCE" : request.credentialType();
            reference.externalId = request.externalId();
            reference.scopeDescription = request.scopeDescription();
            reference.active = true;
            credentialRepository.save(reference);
        }
        auditService.log(orgId, CurrentUser.userId(), CurrentUser.get().email(), "CLOUD_ACCOUNT_REGISTERED",
                "CLOUD_ACCOUNT", account.id.toString(), request.provider() + "/" + request.accountIdentifier(), null);
        return toDto(account);
    }

    public List<CloudAccountDtos.CredentialDto> credentials(UUID requestedOrgId, UUID accountId) {
        UUID orgId = tenantService.resolve(requestedOrgId);
        CloudAccount account = accountRepository.findByOrganizationIdAndId(orgId, accountId)
                .orElseThrow(() -> new ApiException("Cloud account not found", HttpStatus.NOT_FOUND));
        return credentialRepository.findByCloudAccountId(account.id).stream().map(ref ->
                new CloudAccountDtos.CredentialDto(ref.id, ref.secretReference, ref.credentialType,
                        ref.externalId, ref.scopeDescription, ref.active)).toList();
    }

    @Transactional
    public CloudAccountDtos.HealthDto checkHealth(UUID requestedOrgId, UUID accountId) {
        UUID orgId = tenantService.resolve(requestedOrgId);
        CloudAccount account = accountRepository.findByOrganizationIdAndId(orgId, accountId)
                .orElseThrow(() -> new ApiException("Cloud account not found", HttpStatus.NOT_FOUND));
        CloudProviderAdapter adapter = adapters.get(account.provider);
        CloudProviderAdapter.AdapterHealth health;
        if (adapter == null) {
            health = new CloudProviderAdapter.AdapterHealth(false, "No adapter registered for provider",
                    java.time.Instant.now().toString());
        } else {
            health = adapter.checkHealth(account, credentialRepository.findByCloudAccountId(account.id));
        }
        account.lastHealthCheckAt = java.time.Instant.now();
        account.healthMessage = health.message();
        if (!account.integrationMode.equals("CSV_IMPORT")) {
            account.status = health.connected() ? AccountStatus.CONNECTED : AccountStatus.ERROR;
        }
        accountRepository.save(account);
        auditService.log(orgId, CurrentUser.userId(), CurrentUser.get().email(), "INTEGRATION_HEALTH_CHECK",
                "CLOUD_ACCOUNT", account.id.toString(), health.message(), null);
        return new CloudAccountDtos.HealthDto(health.connected(), health.message(), health.checkedAt());
    }

    @Transactional
    public CloudAccountDtos.AccountDto updateStatus(UUID requestedOrgId, UUID accountId, AccountStatus status) {
        UUID orgId = tenantService.resolve(requestedOrgId);
        CloudAccount account = accountRepository.findByOrganizationIdAndId(orgId, accountId)
                .orElseThrow(() -> new ApiException("Cloud account not found", HttpStatus.NOT_FOUND));
        account.status = status;
        accountRepository.save(account);
        return toDto(account);
    }

    @Transactional
    public void deactivate(UUID requestedOrgId, UUID accountId) {
        UUID orgId = tenantService.resolve(requestedOrgId);
        CloudAccount account = accountRepository.findByOrganizationIdAndId(orgId, accountId)
                .orElseThrow(() -> new ApiException("Cloud account not found", HttpStatus.NOT_FOUND));
        account.active = false;
        account.status = AccountStatus.DISCONNECTED;
        accountRepository.save(account);
        auditService.log("CLOUD_ACCOUNT_DEACTIVATED", "CLOUD_ACCOUNT", account.id.toString(), account.accountIdentifier);
    }

    @Transactional
    public Object ingestProvider(UUID requestedOrgId, UUID accountId, LocalDate from, LocalDate to) {
        UUID orgId = tenantService.resolve(requestedOrgId);
        CloudAccount account = accountRepository.findByOrganizationIdAndId(orgId, accountId)
                .orElseThrow(() -> new ApiException("Cloud account not found", HttpStatus.NOT_FOUND));
        if (!account.integrationMode.equals("PROVIDER_API")) {
            throw new ApiException("Account is configured for CSV import only", HttpStatus.BAD_REQUEST);
        }
        if (from == null || to == null || from.isAfter(to)) {
            throw new ApiException("Valid date range is required", HttpStatus.BAD_REQUEST);
        }
        CloudProviderAdapter adapter = adapters.get(account.provider);
        if (adapter == null) throw new ApiException("No adapter for provider", HttpStatus.BAD_REQUEST);
        var rows = adapter.fetchCosts(account, from, to, credentialRepository.findByCloudAccountId(account.id));
        return billingImportService.importProviderRows(orgId, accountId, rows, from, to, CurrentUser.userId());
    }

    public Object importHistory(UUID requestedOrgId, UUID accountId, org.springframework.data.domain.Pageable pageable) {
        UUID orgId = tenantService.resolve(requestedOrgId);
        accountRepository.findByOrganizationIdAndId(orgId, accountId)
                .orElseThrow(() -> new ApiException("Cloud account not found", HttpStatus.NOT_FOUND));
        return billingImportService.history(orgId, pageable);
    }

    private CloudAccountDtos.AccountDto toDto(CloudAccount account) {
        return new CloudAccountDtos.AccountDto(account.id, account.provider, account.accountIdentifier,
                account.displayName, account.accountType, account.status, account.integrationMode,
                account.lastHealthCheckAt, account.healthMessage, account.active);
    }

    private void require(boolean condition, String message) {
        if (!condition) throw new ApiException(message, HttpStatus.BAD_REQUEST);
    }
}
