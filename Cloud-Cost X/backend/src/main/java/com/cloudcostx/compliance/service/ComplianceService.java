package com.cloudcostx.compliance.service;

import com.cloudcostx.budget.domain.ApprovalStatus;
import com.cloudcostx.budget.repository.BudgetAlertRepository;
import com.cloudcostx.budget.repository.BudgetRepository;
import com.cloudcostx.cloudaccount.domain.CloudAccount;
import com.cloudcostx.cloudaccount.repository.CloudAccountRepository;
import com.cloudcostx.cloudaccount.repository.CloudCredentialReferenceRepository;
import com.cloudcostx.compliance.dto.ComplianceDtos;
import com.cloudcostx.ingestion.domain.BillingRecord;
import com.cloudcostx.ingestion.repository.BillingRecordRepository;
import com.cloudcostx.inventory.repository.CloudResourceRepository;
import com.cloudcostx.security.TenantService;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
public class ComplianceService {
    private final BillingRecordRepository recordRepository;
    private final CloudAccountRepository accountRepository;
    private final CloudCredentialReferenceRepository credentialRepository;
    private final CloudResourceRepository resourceRepository;
    private final BudgetRepository budgetRepository;
    private final BudgetAlertRepository alertRepository;
    private final TenantService tenantService;

    public ComplianceService(BillingRecordRepository recordRepository, CloudAccountRepository accountRepository,
                             CloudCredentialReferenceRepository credentialRepository,
                             CloudResourceRepository resourceRepository, BudgetRepository budgetRepository,
                             BudgetAlertRepository alertRepository, TenantService tenantService) {
        this.recordRepository = recordRepository;
        this.accountRepository = accountRepository;
        this.credentialRepository = credentialRepository;
        this.resourceRepository = resourceRepository;
        this.budgetRepository = budgetRepository;
        this.alertRepository = alertRepository;
        this.tenantService = tenantService;
    }

    public ComplianceDtos.ComplianceDto status(UUID requestedOrgId) {
        UUID orgId = tenantService.resolve(requestedOrgId);
        List<BillingRecord> records = recordRepository.findAll((root, query, cb) ->
                cb.equal(root.get("organizationId"), orgId));
        long demoRecords = records.stream().filter(r -> "DEMO".equalsIgnoreCase(r.dataMode)).count();
        long unallocatedRecords = records.stream().filter(r -> r.projectId == null && r.departmentId == null).count();

        List<CloudAccount> accounts = accountRepository.findByOrganizationId(orgId);
        long credentialCount = 0;
        long suspiciousCredentialCount = 0;
        for (CloudAccount account : accounts) {
            var references = credentialRepository.findByCloudAccountId(account.id);
            credentialCount += references.size();
            suspiciousCredentialCount += references.stream()
                    .filter(r -> looksLikeRawSecret(r.secretReference)).count();
        }

        long resourcesWithoutOwner = resourceRepository.findByOrganizationId(orgId).stream()
                .filter(r -> r.ownerUserId == null).count();
        long budgetsAwaitingApproval = budgetRepository.findByOrganizationId(orgId).stream()
                .filter(b -> b.approvalStatus == ApprovalStatus.DRAFT || b.approvalStatus == ApprovalStatus.PENDING).count();
        long unacknowledgedAlerts = alertRepository.findByOrganizationIdOrderByTriggeredAtDesc(
                orgId, org.springframework.data.domain.Pageable.unpaged()).getContent().stream()
                .filter(a -> a.acknowledgedAt == null).count();

        List<ComplianceDtos.CheckDto> checks = new ArrayList<>();
        checks.add(new ComplianceDtos.CheckDto("SECRET_REFERENCE_SAFETY",
                suspiciousCredentialCount == 0 ? "PASS" : "WARN",
                credentialCount + " stored reference(s); " + suspiciousCredentialCount + " appear to contain raw secret material.",
                "Store only ENV:, VAULT: or SECRETS_MANAGER: references; rotate any raw secret immediately."));
        checks.add(new ComplianceDtos.CheckDto("COST_ALLOCATION_COVERAGE",
                unallocatedRecords == 0 ? "PASS" : "WARN",
                unallocatedRecords + " of " + records.size() + " billing records lack a project and department.",
                "Assign project and department cost allocation to unallocated billing records."));
        checks.add(new ComplianceDtos.CheckDto("DEMO_DATA_SEGREGATION",
                demoRecords > 0 ? "INFO" : "PASS",
                demoRecords + " synthetic billing record(s) present; provider-mode records are "
                        + (records.size() - demoRecords) + ".",
                "Keep DEMO_DATA enabled only in demo environments and never mix synthetic records into production reporting."));
        checks.add(new ComplianceDtos.CheckDto("RESOURCE_OWNERSHIP",
                resourcesWithoutOwner == 0 ? "PASS" : "WARN",
                resourcesWithoutOwner + " cloud resource(s) have no owner assigned.",
                "Assign an owner to every tracked cloud resource."));
        checks.add(new ComplianceDtos.CheckDto("BUDGET_APPROVAL",
                budgetsAwaitingApproval == 0 ? "PASS" : "WARN",
                budgetsAwaitingApproval + " budget(s) are awaiting approval.",
                "Review and approve or reject drafts and pending budgets."));
        checks.add(new ComplianceDtos.CheckDto("ALERT_ACKNOWLEDGEMENT",
                unacknowledgedAlerts == 0 ? "PASS" : "WARN",
                unacknowledgedAlerts + " budget alert(s) are unacknowledged.",
                "Acknowledge alerts after investigation."));
        return new ComplianceDtos.ComplianceDto(records.size(), demoRecords, credentialCount, checks);
    }

    private boolean looksLikeRawSecret(String reference) {
        if (reference == null || reference.isBlank()) return true;
        String value = reference.trim();
        if (value.startsWith("ENV:") || value.startsWith("VAULT:") || value.startsWith("SECRETS_MANAGER:")) return false;
        if (value.startsWith("AKIA") || value.startsWith("-----BEGIN") || value.startsWith("sk-")
                || value.startsWith("ghp_")) return true;
        String lower = value.toLowerCase();
        return (lower.contains("secret") || lower.contains("password") || lower.contains("accesskey"))
                && !value.contains(":");
    }
}
