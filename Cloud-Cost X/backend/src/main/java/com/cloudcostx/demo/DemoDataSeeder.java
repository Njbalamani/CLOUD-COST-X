package com.cloudcostx.demo;

import com.cloudcostx.allocation.domain.AllocationRule;
import com.cloudcostx.allocation.repository.AllocationRuleRepository;
import com.cloudcostx.budget.domain.ApprovalStatus;
import com.cloudcostx.budget.domain.Budget;
import com.cloudcostx.budget.domain.BudgetPeriod;
import com.cloudcostx.budget.domain.BudgetScope;
import com.cloudcostx.budget.repository.BudgetRepository;
import com.cloudcostx.cloudaccount.domain.AccountStatus;
import com.cloudcostx.cloudaccount.domain.CloudAccount;
import com.cloudcostx.cloudaccount.domain.ProviderCode;
import com.cloudcostx.cloudaccount.repository.CloudAccountRepository;
import com.cloudcostx.identity.domain.PlatformRole;
import com.cloudcostx.identity.domain.User;
import com.cloudcostx.identity.repository.UserRepository;
import com.cloudcostx.ingestion.domain.BillingRecord;
import com.cloudcostx.ingestion.repository.BillingRecordRepository;
import com.cloudcostx.inventory.domain.CloudResource;
import com.cloudcostx.inventory.domain.ResourceTag;
import com.cloudcostx.inventory.repository.CloudResourceRepository;
import com.cloudcostx.organization.domain.Department;
import com.cloudcostx.organization.domain.Organization;
import com.cloudcostx.organization.domain.OrganizationMembership;
import com.cloudcostx.organization.domain.Project;
import com.cloudcostx.organization.repository.DepartmentRepository;
import com.cloudcostx.organization.repository.OrganizationMembershipRepository;
import com.cloudcostx.organization.repository.OrganizationRepository;
import com.cloudcostx.organization.repository.ProjectRepository;
import com.cloudcostx.savedview.domain.SavedView;
import com.cloudcostx.savedview.repository.SavedViewRepository;
import com.cloudcostx.schedule.domain.ReportSchedule;
import com.cloudcostx.schedule.repository.ReportScheduleRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Component
@ConditionalOnProperty(name = "app.demo-data", havingValue = "true")
public class DemoDataSeeder implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(DemoDataSeeder.class);
    private static final String ORG_SLUG = "cloudcostx-demo";
    private static final String DEMO_EMAIL = "demo@cloudcostx.local";

    private final OrganizationRepository organizationRepository;
    private final UserRepository userRepository;
    private final OrganizationMembershipRepository membershipRepository;
    private final DepartmentRepository departmentRepository;
    private final ProjectRepository projectRepository;
    private final CloudAccountRepository accountRepository;
    private final CloudResourceRepository resourceRepository;
    private final BillingRecordRepository billingRecordRepository;
    private final BudgetRepository budgetRepository;
    private final AllocationRuleRepository allocationRuleRepository;
    private final SavedViewRepository savedViewRepository;
    private final ReportScheduleRepository reportScheduleRepository;
    private final PasswordEncoder passwordEncoder;

    public DemoDataSeeder(OrganizationRepository organizationRepository, UserRepository userRepository,
                          OrganizationMembershipRepository membershipRepository,
                          DepartmentRepository departmentRepository, ProjectRepository projectRepository,
                          CloudAccountRepository accountRepository, CloudResourceRepository resourceRepository,
                          BillingRecordRepository billingRecordRepository, BudgetRepository budgetRepository,
                          AllocationRuleRepository allocationRuleRepository, SavedViewRepository savedViewRepository,
                          ReportScheduleRepository reportScheduleRepository, PasswordEncoder passwordEncoder) {
        this.organizationRepository = organizationRepository;
        this.userRepository = userRepository;
        this.membershipRepository = membershipRepository;
        this.departmentRepository = departmentRepository;
        this.projectRepository = projectRepository;
        this.accountRepository = accountRepository;
        this.resourceRepository = resourceRepository;
        this.billingRecordRepository = billingRecordRepository;
        this.budgetRepository = budgetRepository;
        this.allocationRuleRepository = allocationRuleRepository;
        this.savedViewRepository = savedViewRepository;
        this.reportScheduleRepository = reportScheduleRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (organizationRepository.existsBySlug(ORG_SLUG)) {
            log.info("CloudCostX demo organization already exists; synthetic data seeding skipped");
            return;
        }
        Organization org = new Organization();
        org.name = "CloudCostX Demo Organization";
        org.slug = ORG_SLUG;
        org.description = "Synthetic demonstration environment. All billing data is generated and is not live cloud billing.";
        org.defaultCurrency = "USD";
        org = organizationRepository.save(org);

        User user = userRepository.findByEmailIgnoreCase(DEMO_EMAIL).orElseGet(() -> {
            User created = new User();
            created.email = DEMO_EMAIL;
            created.passwordHash = passwordEncoder.encode("Demo@12345");
            created.fullName = "CloudCostX Demo User";
            return userRepository.save(created);
        });
        OrganizationMembership membership = new OrganizationMembership();
        membership.organization = org;
        membership.user = user;
        membership.role = PlatformRole.ORG_ADMIN;
        membershipRepository.save(membership);

        Department engineering = department(org, "Engineering", "ENG");
        Department data = department(org, "Data Platform", "DATA");
        Project atlas = project(org, engineering, "Atlas Platform", "ATLAS");
        Project warehouse = project(org, data, "Warehouse Modernization", "WAREHOUSE");

        Map<ProviderCode, CloudAccount> accounts = new LinkedHashMap<>();
        accounts.put(ProviderCode.AWS, account(org, ProviderCode.AWS, "demo-aws-000000000000", "Demo AWS (synthetic)"));
        accounts.put(ProviderCode.AZURE, account(org, ProviderCode.AZURE, "demo-azure-subscription", "Demo Azure (synthetic)"));
        accounts.put(ProviderCode.GCP, account(org, ProviderCode.GCP, "demo-gcp-project", "Demo GCP (synthetic)"));

        createResource(org, accounts.get(ProviderCode.AWS), ProviderCode.AWS, "i-demo-api-01", "demo-api-server",
                "virtual_machine", "COMPUTE", "us-east-1", atlas.id, user.id, "RUNNING", "12");
        createResource(org, accounts.get(ProviderCode.AWS), ProviderCode.AWS, "i-demo-idle-02", "demo-idle-worker",
                "virtual_machine", "COMPUTE", "us-east-1", atlas.id, user.id, "IDLE", "2");
        createResource(org, accounts.get(ProviderCode.AWS), ProviderCode.AWS, "bucket-demo-logs", "demo-log-bucket",
                "object_storage", "STORAGE", "us-east-1", warehouse.id, user.id, "ACTIVE", null);
        createResource(org, accounts.get(ProviderCode.AZURE), ProviderCode.AZURE, "/subscriptions/demo/vm-data-01",
                "demo-data-vm", "virtual_machine", "COMPUTE", "eastus", warehouse.id, user.id, "RUNNING", "15");
        createResource(org, accounts.get(ProviderCode.GCP), ProviderCode.GCP, "projects/demo/instances/gke-node-01",
                "demo-gke-node", "virtual_machine", "COMPUTE", "us-central1", atlas.id, user.id, "RUNNING", "18");

        BigDecimal total = seedBilling(org, accounts, List.of(atlas, warehouse), List.of(engineering, data));
        Budget budget = new Budget();
        budget.organizationId = org.id;
        budget.name = "Demo Organization Monthly Budget";
        budget.scope = BudgetScope.ORGANIZATION;
        budget.period = BudgetPeriod.MONTHLY;
        budget.amount = total.multiply(BigDecimal.valueOf(1.2)).setScale(2, RoundingMode.HALF_UP);
        budget.periodStart = LocalDate.now().minusDays(89);
        budget.periodEnd = LocalDate.now();
        budget.thresholds = "50,75,90,100";
        budget.approvalStatus = ApprovalStatus.APPROVED;
        budget.approvedBy = user.id;
        budget.notes = "Synthetic demo budget derived from generated 90-day spend.";
        budgetRepository.save(budget);
        seedFeaturePack(org, user, engineering);
        log.info("CloudCostX synthetic demo data seeded for organization '{}' with 810 generated billing records",
                org.slug);
    }

    private void seedFeaturePack(Organization org, User user, Department engineering) {
        AllocationRule rule = new AllocationRule();
        rule.organizationId = org.id;
        rule.name = "Demo AWS compute to Engineering";
        rule.description = "Synthetic demo rule: allocate AWS spend to Engineering.";
        rule.provider = "AWS";
        rule.targetDepartmentId = engineering.id;
        rule.priority = 100;
        rule.active = true;
        allocationRuleRepository.save(rule);

        SavedView resourcesView = new SavedView();
        resourcesView.organizationId = org.id;
        resourcesView.userId = user.id;
        resourcesView.name = "AWS resources";
        resourcesView.resourceType = "RESOURCES";
        resourcesView.filters = "{\"provider\":\"AWS\"}";
        resourcesView.shared = false;
        resourcesView.isDefault = true;
        savedViewRepository.save(resourcesView);

        SavedView analyticsView = new SavedView();
        analyticsView.organizationId = org.id;
        analyticsView.userId = user.id;
        analyticsView.name = "Azure analytics";
        analyticsView.resourceType = "ANALYTICS";
        analyticsView.filters = "{\"provider\":\"AZURE\"}";
        analyticsView.shared = true;
        analyticsView.isDefault = false;
        savedViewRepository.save(analyticsView);

        SavedView budgetView = new SavedView();
        budgetView.organizationId = org.id;
        budgetView.userId = user.id;
        budgetView.name = "Approved budgets";
        budgetView.resourceType = "BUDGETS";
        budgetView.filters = "{\"status\":\"APPROVED\"}";
        budgetView.shared = true;
        budgetView.isDefault = true;
        savedViewRepository.save(budgetView);

        ReportSchedule schedule = new ReportSchedule();
        schedule.organizationId = org.id;
        schedule.name = "Demo monthly FinOps report";
        schedule.reportType = "MONTHLY_SPEND";
        schedule.format = "CSV";
        schedule.frequency = "MONTHLY";
        schedule.dayOfMonth = 1;
        schedule.deliveryChannel = "NOTIFICATION";
        schedule.active = true;
        schedule.createdBy = user.id;
        schedule.nextRunAt = Instant.now().plusSeconds(7L * 24 * 3600);
        reportScheduleRepository.save(schedule);
    }

    private Department department(Organization org, String name, String code) {
        Department department = new Department();
        department.organization = org;
        department.name = name;
        department.code = code;
        department.description = "Synthetic demo department";
        return departmentRepository.save(department);
    }

    private Project project(Organization org, Department department, String name, String code) {
        Project project = new Project();
        project.organization = org;
        project.department = department;
        project.name = name;
        project.code = code;
        return projectRepository.save(project);
    }

    private CloudAccount account(Organization org, ProviderCode provider, String identifier, String displayName) {
        CloudAccount account = new CloudAccount();
        account.organization = org;
        account.provider = provider;
        account.accountIdentifier = identifier;
        account.displayName = displayName;
        account.accountType = "SYNTHETIC";
        account.status = AccountStatus.IMPORT_ONLY;
        account.integrationMode = "CSV_IMPORT";
        account.healthMessage = "Synthetic demo account; no live provider connection configured.";
        account.lastHealthCheckAt = Instant.now();
        return accountRepository.save(account);
    }

    private void createResource(Organization org, CloudAccount account, ProviderCode provider, String providerId,
                                String name, String resourceType, String category, String region, UUID projectId,
                                UUID ownerId, String status, String utilization) {
        CloudResource resource = new CloudResource();
        resource.organizationId = org.id;
        resource.cloudAccount = account;
        resource.provider = provider;
        resource.providerResourceId = providerId;
        resource.name = name;
        resource.resourceType = resourceType;
        resource.resourceCategory = category;
        resource.region = region;
        resource.projectId = projectId;
        resource.ownerUserId = ownerId;
        resource.status = status;
        resource.source = "SYNTHETIC";
        resource.lastSeenAt = Instant.now();
        addTag(resource, "environment", "demo");
        addTag(resource, "data_mode", "DEMO");
        if (utilization != null) addTag(resource, "utilization", utilization);
        resourceRepository.save(resource);
    }

    private void addTag(CloudResource resource, String key, String value) {
        ResourceTag tag = new ResourceTag();
        tag.resource = resource;
        tag.tagKey = key;
        tag.tagValue = value;
        resource.tags.add(tag);
    }

    private BigDecimal seedBilling(Organization org, Map<ProviderCode, CloudAccount> accounts,
                                   List<Project> projects, List<Department> departments) {
        BigDecimal total = BigDecimal.ZERO;
        LocalDate start = LocalDate.now().minusDays(89);
        for (int dayIndex = 0; dayIndex < 90; dayIndex++) {
            LocalDate date = start.plusDays(dayIndex);
            for (int providerIndex = 0; providerIndex < 3; providerIndex++) {
                ProviderCode provider = ProviderCode.values()[providerIndex];
                for (int serviceIndex = 0; serviceIndex < 3; serviceIndex++) {
                    String service = service(provider, serviceIndex);
                    double seasonal = 1 + 0.15 * Math.sin(dayIndex / 5.0 + providerIndex + serviceIndex);
                    double base = baseCost(provider, serviceIndex);
                    if (provider == ProviderCode.AWS && serviceIndex == 0 && dayIndex >= 86) {
                        seasonal *= 3.4;
                    }
                    BigDecimal amount = BigDecimal.valueOf(base * seasonal).setScale(2, RoundingMode.HALF_UP);
                    BillingRecord record = new BillingRecord();
                    record.organizationId = org.id;
                    record.cloudAccountId = accounts.get(provider).id;
                    record.externalId = "DEMO-" + date + "-" + provider + "-" + serviceIndex;
                    record.billingDate = date;
                    record.provider = provider.name();
                    record.serviceName = service;
                    record.region = region(provider);
                    record.resourceId = serviceIndex == 0 ? "i-demo-" + provider.name().toLowerCase() + "-compute"
                            : "demo-" + provider.name().toLowerCase() + "-" + service.toLowerCase();
                    record.projectId = projects.get((dayIndex + serviceIndex) % projects.size()).id;
                    record.departmentId = departments.get((dayIndex + serviceIndex) % departments.size()).id;
                    record.amount = amount;
                    record.currency = "USD";
                    record.amountUsd = amount;
                    record.exchangeRate = BigDecimal.ONE;
                    record.usageQuantity = BigDecimal.ONE;
                    record.usageUnit = "day";
                    record.source = "SYNTHETIC";
                    record.dataMode = "DEMO";
                    record.description = "Synthetic demo billing record; not live cloud billing.";
                    billingRecordRepository.save(record);
                    total = total.add(amount);
                }
            }
        }
        return total;
    }

    private String service(ProviderCode provider, int index) {
        return switch (provider) {
            case AWS -> switch (index) {
                case 0 -> "AmazonEC2";
                case 1 -> "AmazonS3";
                default -> "AmazonRDS";
            };
            case AZURE -> switch (index) {
                case 0 -> "Virtual Machines";
                case 1 -> "Blob Storage";
                default -> "Azure SQL";
            };
            case GCP -> switch (index) {
                case 0 -> "Compute Engine";
                case 1 -> "Cloud Storage";
                default -> "Cloud SQL";
            };
        };
    }

    private double baseCost(ProviderCode provider, int index) {
        double multiplier = provider == ProviderCode.AWS ? 1.0 : provider == ProviderCode.AZURE ? 0.8 : 0.65;
        return new double[]{38.0, 14.0, 22.0}[index] * multiplier;
    }

    private String region(ProviderCode provider) {
        return switch (provider) {
            case AWS -> "us-east-1";
            case AZURE -> "eastus";
            case GCP -> "us-central1";
        };
    }
}
