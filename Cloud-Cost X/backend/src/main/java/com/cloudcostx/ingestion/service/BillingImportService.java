package com.cloudcostx.ingestion.service;

import com.cloudcostx.cloudaccount.adapter.CloudProviderAdapter;
import com.cloudcostx.cloudaccount.domain.CloudAccount;
import com.cloudcostx.cloudaccount.repository.CloudAccountRepository;
import com.cloudcostx.common.dto.PageResponse;
import com.cloudcostx.common.exception.ApiException;
import com.cloudcostx.ingestion.domain.BillingImportJob;
import com.cloudcostx.ingestion.domain.BillingRecord;
import com.cloudcostx.ingestion.domain.CostAllocation;
import com.cloudcostx.ingestion.domain.ImportJobStatus;
import com.cloudcostx.ingestion.dto.BillingImportDtos;
import com.cloudcostx.ingestion.repository.BillingImportJobRepository;
import com.cloudcostx.ingestion.repository.BillingRecordRepository;
import com.cloudcostx.ingestion.repository.CostAllocationRepository;
import com.cloudcostx.notification.domain.NotificationType;
import com.cloudcostx.notification.service.NotificationService;
import com.cloudcostx.organization.repository.CostCenterRepository;
import com.cloudcostx.organization.repository.DepartmentRepository;
import com.cloudcostx.organization.repository.ProjectRepository;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
public class BillingImportService {
    private final BillingImportJobRepository jobRepository;
    private final BillingRecordRepository recordRepository;
    private final CostAllocationRepository allocationRepository;
    private final CloudAccountRepository accountRepository;
    private final ProjectRepository projectRepository;
    private final DepartmentRepository departmentRepository;
    private final CostCenterRepository costCenterRepository;
    private final CurrencyService currencyService;
    private final NotificationService notificationService;
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;

    public BillingImportService(BillingImportJobRepository jobRepository, BillingRecordRepository recordRepository,
                                CostAllocationRepository allocationRepository, CloudAccountRepository accountRepository,
                                ProjectRepository projectRepository, DepartmentRepository departmentRepository,
                                CostCenterRepository costCenterRepository, CurrencyService currencyService,
                                NotificationService notificationService, KafkaTemplate<String, String> kafkaTemplate,
                                ObjectMapper objectMapper) {
        this.jobRepository = jobRepository;
        this.recordRepository = recordRepository;
        this.allocationRepository = allocationRepository;
        this.accountRepository = accountRepository;
        this.projectRepository = projectRepository;
        this.departmentRepository = departmentRepository;
        this.costCenterRepository = costCenterRepository;
        this.currencyService = currencyService;
        this.notificationService = notificationService;
        this.kafkaTemplate = kafkaTemplate;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public BillingImportJob importCsv(UUID organizationId, UUID accountId, MultipartFile file,
                                      String dataMode, UUID createdBy) {
        CloudAccount account = accountRepository.findByOrganizationIdAndId(organizationId, accountId)
                .orElseThrow(() -> new ApiException("Cloud account not found", HttpStatus.NOT_FOUND));
        if (file == null || file.isEmpty()) throw new ApiException("CSV file is empty", HttpStatus.BAD_REQUEST);
        String idempotencyKey = "CSV|" + organizationId + "|" + accountId + "|" + file.getOriginalFilename()
                + "|" + file.getSize();
        var existing = jobRepository.findByIdempotencyKey(idempotencyKey);
        if (existing.isPresent()) return existing.get();

        List<CloudProviderAdapter.NormalizedBillingRow> rows;
        try (var input = file.getInputStream()) {
            rows = com.cloudcostx.cloudaccount.adapter.CsvBillingParser.parse(input, account.provider,
                    account.accountIdentifier, "CSV_IMPORT");
        } catch (IOException ex) {
            throw new ApiException("Unable to read CSV file", HttpStatus.BAD_REQUEST);
        }
        BillingImportJob job = newJob(organizationId, account, file.getOriginalFilename(), "CSV_IMPORT",
                dataMode, idempotencyKey, createdBy, rows);
        return process(job, rows);
    }

    @Transactional
    public BillingImportJob importProviderRows(UUID organizationId, UUID accountId,
                                               List<CloudProviderAdapter.NormalizedBillingRow> rows,
                                               LocalDate from, LocalDate to, UUID createdBy) {
        CloudAccount account = accountRepository.findByOrganizationIdAndId(organizationId, accountId)
                .orElseThrow(() -> new ApiException("Cloud account not found", HttpStatus.NOT_FOUND));
        String idempotencyKey = "API|" + accountId + "|" + from + "|" + to;
        var existing = jobRepository.findByIdempotencyKey(idempotencyKey);
        if (existing.isPresent()) return existing.get();
        BillingImportJob job = newJob(organizationId, account, "PROVIDER_API", "PROVIDER_API", "PROVIDER",
                idempotencyKey, createdBy, rows);
        job.dateFrom = from;
        job.dateTo = to;
        jobRepository.save(job);
        return process(job, rows);
    }

    public PageResponse<BillingImportDtos.ImportJobDto> history(UUID organizationId, Pageable pageable) {
        return PageResponse.of(jobRepository.findByOrganizationIdOrderByCreatedAtDesc(organizationId, pageable)
                .map(this::toDto));
    }

    @Transactional
    public BillingImportJob retry(UUID organizationId, UUID jobId) {
        BillingImportJob job = jobRepository.findById(jobId)
                .orElseThrow(() -> new ApiException("Import job not found", HttpStatus.NOT_FOUND));
        if (!job.organizationId.equals(organizationId)) {
            throw new ApiException("Import job is outside your organization", HttpStatus.FORBIDDEN);
        }
        if (job.status != ImportJobStatus.FAILED && job.status != ImportJobStatus.PARTIAL) {
            throw new ApiException("Only failed or partial imports can be retried", HttpStatus.BAD_REQUEST);
        }
        if (job.payload == null) throw new ApiException("Import payload is unavailable", HttpStatus.BAD_REQUEST);
        try {
            List<CloudProviderAdapter.NormalizedBillingRow> rows = objectMapper.readValue(job.payload,
                    new TypeReference<List<CloudProviderAdapter.NormalizedBillingRow>>() {});
            job.attempt++;
            job.status = ImportJobStatus.PROCESSING;
            job.importedRows = 0;
            job.duplicateRows = 0;
            job.failedRows = 0;
            job.message = null;
            jobRepository.save(job);
            return process(job, rows);
        } catch (IOException ex) {
            throw new ApiException("Unable to decode import payload", HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    @KafkaListener(topics = "billing.import.retry", groupId = "cloudcostx-import-retry")
    @Transactional
    public void consumeRetry(String message) {
        try {
            var node = objectMapper.readTree(message);
            retry(UUID.fromString(node.get("organizationId").asText()), UUID.fromString(node.get("jobId").asText()));
        } catch (Exception ignored) {
            // Invalid retry events are skipped.
        }
    }

    private BillingImportJob newJob(UUID orgId, CloudAccount account, String fileName, String source,
                                    String dataMode, String idempotencyKey, UUID createdBy,
                                    List<CloudProviderAdapter.NormalizedBillingRow> rows) {
        BillingImportJob job = new BillingImportJob();
        job.organizationId = orgId;
        job.cloudAccount = account;
        job.fileName = fileName;
        job.source = source;
        job.dataMode = dataMode;
        job.status = ImportJobStatus.PROCESSING;
        job.totalRows = rows.size();
        job.idempotencyKey = idempotencyKey;
        job.createdBy = createdBy;
        job.startedAt = Instant.now();
        job.attempt = 1;
        try {
            job.payload = objectMapper.writeValueAsString(rows);
        } catch (IOException ex) {
            job.payload = "[]";
        }
        return jobRepository.save(job);
    }

    private BillingImportJob process(BillingImportJob job, List<CloudProviderAdapter.NormalizedBillingRow> rows) {
        List<String> errors = new ArrayList<>();
        int imported = 0;
        int duplicates = 0;
        int failed = 0;
        for (CloudProviderAdapter.NormalizedBillingRow row : rows) {
            try {
                validate(row);
                if (recordRepository.existsByOrganizationIdAndExternalId(job.organizationId, row.externalId())) {
                    duplicates++;
                    continue;
                }
                BillingRecord record = new BillingRecord();
                record.organizationId = job.organizationId;
                record.cloudAccountId = job.cloudAccount == null ? null : job.cloudAccount.id;
                record.externalId = row.externalId();
                record.billingDate = row.date();
                record.provider = job.cloudAccount == null ? "UNKNOWN" : job.cloudAccount.provider.name();
                record.serviceName = row.service();
                record.region = row.region();
                record.resourceId = row.resourceId();
                record.amount = row.amount();
                record.currency = row.currency() == null ? "USD" : row.currency().toUpperCase();
                record.exchangeRate = currencyService.rate(record.currency);
                record.amountUsd = currencyService.toUsd(row.amount(), record.currency);
                record.usageQuantity = row.usageQuantity() == null ? BigDecimal.ZERO : row.usageQuantity();
                record.usageUnit = row.usageUnit();
                record.source = job.source;
                record.dataMode = job.dataMode;
                record.importJobId = job.id;
                record.description = row.description();
                record.projectId = resolveProject(job.organizationId, row.projectCode());
                record.departmentId = resolveDepartment(job.organizationId, row.departmentCode());
                record.costCenterId = resolveCostCenter(job.organizationId, row.costCenterCode());
                BillingRecord saved = recordRepository.save(record);

                if (record.projectId != null || record.departmentId != null || record.costCenterId != null) {
                    CostAllocation allocation = new CostAllocation();
                    allocation.organizationId = job.organizationId;
                    allocation.billingRecordId = saved.id;
                    allocation.projectId = record.projectId;
                    allocation.departmentId = record.departmentId;
                    allocation.costCenterId = record.costCenterId;
                    allocation.percentage = BigDecimal.ONE;
                    allocation.allocatedAmount = record.amountUsd;
                    allocation.allocatedBy = job.createdBy;
                    allocationRepository.save(allocation);
                }
                imported++;
            } catch (Exception ex) {
                failed++;
                if (errors.size() < 10) errors.add("Row " + row.externalId() + ": " + ex.getMessage());
            }
        }
        job.importedRows = imported;
        job.duplicateRows = duplicates;
        job.failedRows = failed;
        job.status = failed == 0 ? ImportJobStatus.COMPLETED : (imported > 0 ? ImportJobStatus.PARTIAL : ImportJobStatus.FAILED);
        job.completedAt = Instant.now();
        job.message = errors.isEmpty() ? "Import processed" : String.join("; ", errors);
        jobRepository.save(job);

        publishEvent(job);
        notificationService.create(job.organizationId, job.createdBy,
                job.status == ImportJobStatus.FAILED ? NotificationType.PROVIDER_FAILURE : NotificationType.IMPORT_COMPLETE,
                "Billing import " + job.status.name().toLowerCase(),
                "Imported " + imported + " records, " + duplicates + " duplicates, " + failed + " failures from "
                        + job.fileName,
                job.status == ImportJobStatus.FAILED ? "ERROR" : "INFO",
                "{\"jobId\":\"" + job.id + "\",\"imported\":" + imported + ",\"duplicates\":" + duplicates
                        + ",\"failed\":" + failed + "}");
        return job;
    }

    private void validate(CloudProviderAdapter.NormalizedBillingRow row) {
        if (row.externalId() == null || row.externalId().isBlank()) throw new IllegalArgumentException("Missing external id");
        if (row.date() == null) throw new IllegalArgumentException("Missing billing date");
        if (row.amount() == null) throw new IllegalArgumentException("Missing amount");
    }

    private UUID resolveProject(UUID orgId, String code) {
        if (code == null || code.isBlank()) return null;
        return projectRepository.findByOrganizationId(orgId).stream()
                .filter(p -> p.code.equalsIgnoreCase(code.trim())).findFirst().map(p -> p.id).orElse(null);
    }

    private UUID resolveDepartment(UUID orgId, String code) {
        if (code == null || code.isBlank()) return null;
        return departmentRepository.findByOrganizationId(orgId).stream()
                .filter(d -> d.code.equalsIgnoreCase(code.trim())).findFirst().map(d -> d.id).orElse(null);
    }

    private UUID resolveCostCenter(UUID orgId, String code) {
        if (code == null || code.isBlank()) return null;
        return costCenterRepository.findByOrganizationId(orgId).stream()
                .filter(c -> c.code.equalsIgnoreCase(code.trim())).findFirst().map(c -> c.id).orElse(null);
    }

    private void publishEvent(BillingImportJob job) {
        try {
            kafkaTemplate.send("billing.import.completed", job.id.toString(),
                    "{\"jobId\":\"" + job.id + "\",\"organizationId\":\"" + job.organizationId
                            + "\",\"status\":\"" + job.status.name() + "\",\"imported\":" + job.importedRows
                            + ",\"duplicates\":" + job.duplicateRows + ",\"failed\":" + job.failedRows + "}");
        } catch (Exception ignored) {
            // Kafka is optional for runtime operation; the import result is persisted regardless.
        }
    }

    private BillingImportDtos.ImportJobDto toDto(BillingImportJob job) {
        return new BillingImportDtos.ImportJobDto(job.id, job.cloudAccount == null ? null : job.cloudAccount.id,
                job.fileName, job.source, job.dataMode, job.status, job.totalRows, job.importedRows,
                job.duplicateRows, job.failedRows, job.startedAt, job.completedAt, job.message,
                job.attempt, job.dateFrom, job.dateTo);
    }
}
