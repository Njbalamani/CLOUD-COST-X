package com.cloudcostx.support;

import com.cloudcostx.anomaly.domain.AnomalySeverity;
import com.cloudcostx.anomaly.domain.CostAnomaly;
import com.cloudcostx.budget.domain.ApprovalStatus;
import com.cloudcostx.budget.domain.Budget;
import com.cloudcostx.budget.domain.BudgetPeriod;
import com.cloudcostx.budget.domain.BudgetScope;
import com.cloudcostx.cloudaccount.domain.AccountStatus;
import com.cloudcostx.cloudaccount.domain.CloudAccount;
import com.cloudcostx.cloudaccount.domain.ProviderCode;
import com.cloudcostx.cloudaccount.repository.CloudAccountRepository;
import com.cloudcostx.identity.domain.User;
import com.cloudcostx.identity.repository.UserRepository;
import com.cloudcostx.ingestion.domain.BillingRecord;
import com.cloudcostx.ingestion.repository.BillingRecordRepository;
import com.cloudcostx.organization.domain.Organization;
import com.cloudcostx.organization.repository.OrganizationRepository;
import com.cloudcostx.reporting.domain.FinancialReport;
import com.cloudcostx.reporting.repository.FinancialReportRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
public abstract class AbstractApiTest {
    protected static final String ROOT_PASSWORD = "RootPass123!";

    @Autowired
    protected MockMvc mockMvc;
    @Autowired
    protected ObjectMapper objectMapper;
    @Autowired
    protected UserRepository userRepository;
    @Autowired
    protected OrganizationRepository organizationRepository;
    @Autowired
    protected CloudAccountRepository cloudAccountRepository;
    @Autowired
    protected BillingRecordRepository billingRecordRepository;
    @Autowired
    protected FinancialReportRepository financialReportRepository;
    @Autowired
    protected PasswordEncoder passwordEncoder;

    protected User seedSuperAdmin(String email) {
        User user = new User();
        user.email = email.toLowerCase();
        user.passwordHash = passwordEncoder.encode(ROOT_PASSWORD);
        user.fullName = "Test Root";
        user.superAdmin = true;
        user.active = true;
        return userRepository.saveAndFlush(user);
    }

    protected String login(String email, String password) throws Exception {
        JsonNode body = jsonResult(post("/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("email", email, "password", password))), HttpStatus.OK);
        String token = body.path("accessToken").asText();
        assertEquals("Bearer", body.path("tokenType").asText());
        assertEquals(true, body.path("expiresIn").asInt() > 0);
        return token;
    }

    protected TestOrganization registerOrganization(String superToken, String slug,
                                                    String adminEmail, String adminPassword) throws Exception {
        JsonNode body = jsonResult(post("/v1/auth/register-organization")
                .header("Authorization", bearer(superToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of(
                        "organizationName", "Test " + slug,
                        "slug", slug,
                        "adminEmail", adminEmail,
                        "adminPassword", adminPassword,
                        "adminFullName", "Test Admin",
                        "description", "Test organization",
                        "defaultCurrency", "USD"))), HttpStatus.OK);
        UUID organizationId = UUID.fromString(body.path("activeOrganizationId").asText());
        UUID adminUserId = UUID.fromString(body.path("user").path("id").asText());
        String adminToken = login(adminEmail, adminPassword);
        return new TestOrganization(organizationId, adminUserId, adminEmail, adminPassword, adminToken);
    }

    protected TestOrganization organizationWithAdmin(String slug) throws Exception {
        String rootEmail = "root-" + slug + "@test.local";
        seedSuperAdmin(rootEmail);
        String rootToken = login(rootEmail, ROOT_PASSWORD);
        String adminEmail = "admin-" + slug + "@test.local";
        String adminPassword = "AdminPass123!";
        return registerOrganization(rootToken, slug, adminEmail, adminPassword);
    }

    protected JsonNode jsonResult(MockHttpServletRequestBuilder builder, HttpStatus expected) throws Exception {
        MvcResult result = mockMvc.perform(builder).andExpect(status().is(expected.value())).andReturn();
        String content = result.getResponse().getContentAsString(StandardCharsets.UTF_8);
        return objectMapper.readTree(content);
    }

    protected String json(Object value) throws Exception {
        return objectMapper.writeValueAsString(value);
    }

    protected String bearer(String token) {
        return "Bearer " + token;
    }

    protected CloudAccount seedCloudAccount(UUID organizationId, ProviderCode provider, String identifier) {
        CloudAccount account = new CloudAccount();
        account.organization = organizationRepository.getReferenceById(organizationId);
        account.provider = provider;
        account.accountIdentifier = identifier;
        account.displayName = "Test " + provider + " account";
        account.accountType = "TEST";
        account.status = AccountStatus.IMPORT_ONLY;
        account.integrationMode = "CSV_IMPORT";
        return cloudAccountRepository.saveAndFlush(account);
    }

    protected BillingRecord seedBilling(UUID organizationId, String externalId, LocalDate date,
                                        String provider, String service, BigDecimal amount) {
        BillingRecord record = new BillingRecord();
        record.organizationId = organizationId;
        record.externalId = externalId;
        record.billingDate = date;
        record.provider = provider;
        record.serviceName = service;
        record.region = "us-east-1";
        record.resourceId = "resource-" + externalId;
        record.amount = amount;
        record.currency = "USD";
        record.amountUsd = amount;
        record.exchangeRate = BigDecimal.ONE;
        record.usageQuantity = BigDecimal.ONE;
        record.usageUnit = "day";
        record.source = "TEST";
        record.dataMode = "PROVIDER";
        record.description = "Test billing record";
        return billingRecordRepository.saveAndFlush(record);
    }

    protected Budget seedBudget(UUID organizationId, String name, BigDecimal amount,
                                LocalDate start, LocalDate end) {
        Budget budget = new Budget();
        budget.organizationId = organizationId;
        budget.name = name;
        budget.scope = BudgetScope.ORGANIZATION;
        budget.period = BudgetPeriod.MONTHLY;
        budget.amount = amount;
        budget.currency = "USD";
        budget.periodStart = start;
        budget.periodEnd = end;
        budget.thresholds = "50,75,90,100";
        budget.approvalStatus = ApprovalStatus.APPROVED;
        budget.notes = "Test budget";
        return budget;
    }

    protected CostAnomaly seedAnomaly(UUID organizationId, LocalDate date, BigDecimal expected,
                                      BigDecimal actual) {
        CostAnomaly anomaly = new CostAnomaly();
        anomaly.organizationId = organizationId;
        anomaly.detectionDate = date;
        anomaly.scopeType = "OVERALL";
        anomaly.scopeKey = "ALL";
        anomaly.provider = "AWS";
        anomaly.serviceName = "AmazonEC2";
        anomaly.region = "us-east-1";
        anomaly.expectedAmount = expected;
        anomaly.actualAmount = actual;
        anomaly.deviationPct = actual.subtract(expected).multiply(BigDecimal.valueOf(100))
                .divide(expected, 2, java.math.RoundingMode.HALF_UP);
        anomaly.severity = AnomalySeverity.HIGH;
        anomaly.method = "rolling_mean_sigma";
        anomaly.explanation = "Test anomaly explanation";
        anomaly.status = "OPEN";
        return anomaly;
    }

    protected FinancialReport seedReport(UUID organizationId, String title) {
        FinancialReport report = new FinancialReport();
        report.organizationId = organizationId;
        report.reportType = "MONTHLY_SPEND";
        report.title = title;
        report.periodStart = LocalDate.of(2026, 1, 1);
        report.periodEnd = LocalDate.of(2026, 1, 31);
        report.format = "CSV";
        report.content = "section,key,value,currency\nsummary,total_cost,1.00,USD\n";
        report.parameters = "{}";
        report.generatedAt = Instant.now();
        return financialReportRepository.saveAndFlush(report);
    }

    protected MockMultipartFile csvFile(String filename, String content) {
        return new MockMultipartFile("file", filename, "text/csv", content.getBytes(StandardCharsets.UTF_8));
    }

    public record TestOrganization(UUID id, UUID adminUserId, String adminEmail,
                                    String adminPassword, String adminToken) {}
}
