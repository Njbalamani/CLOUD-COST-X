package com.cloudcostx.cloudaccount.controller;

import com.cloudcostx.cloudaccount.domain.AccountStatus;
import com.cloudcostx.cloudaccount.dto.CloudAccountDtos;
import com.cloudcostx.cloudaccount.service.CloudAccountService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/v1/cloud-accounts")
public class CloudAccountController {
    private final CloudAccountService service;

    public CloudAccountController(CloudAccountService service) {
        this.service = service;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('ACCOUNT_READ')")
    public List<CloudAccountDtos.AccountDto> list(@RequestHeader(value = "X-Organization-Id", required = false) UUID orgId) {
        return service.list(orgId);
    }

    @GetMapping("/providers")
    @PreAuthorize("hasAuthority('ACCOUNT_READ')")
    public List<CloudAccountDtos.ProviderDto> providers() {
        return service.providers();
    }

    @PostMapping
    @PreAuthorize("hasAuthority('ACCOUNT_WRITE')")
    public CloudAccountDtos.AccountDto register(@RequestHeader(value = "X-Organization-Id", required = false) UUID orgId,
                                                @Valid @RequestBody CloudAccountDtos.RegisterRequest request) {
        return service.register(orgId, request);
    }

    @GetMapping("/{accountId}")
    @PreAuthorize("hasAuthority('ACCOUNT_READ')")
    public CloudAccountDtos.AccountDto get(@RequestHeader(value = "X-Organization-Id", required = false) UUID orgId,
                                           @PathVariable UUID accountId) {
        return service.get(orgId, accountId);
    }

    @GetMapping("/{accountId}/credentials")
    @PreAuthorize("hasAuthority('ACCOUNT_READ')")
    public List<CloudAccountDtos.CredentialDto> credentials(
            @RequestHeader(value = "X-Organization-Id", required = false) UUID orgId,
            @PathVariable UUID accountId) {
        return service.credentials(orgId, accountId);
    }

    @PostMapping("/{accountId}/health-check")
    @PreAuthorize("hasAuthority('ACCOUNT_WRITE')")
    public CloudAccountDtos.HealthDto health(@RequestHeader(value = "X-Organization-Id", required = false) UUID orgId,
                                             @PathVariable UUID accountId) {
        return service.checkHealth(orgId, accountId);
    }

    @PatchMapping("/{accountId}/status")
    @PreAuthorize("hasAuthority('ACCOUNT_WRITE')")
    public CloudAccountDtos.AccountDto status(@RequestHeader(value = "X-Organization-Id", required = false) UUID orgId,
                                              @PathVariable UUID accountId,
                                              @RequestBody CloudAccountDtos.StatusRequest request) {
        return service.updateStatus(orgId, accountId, request.status());
    }

    @PostMapping("/{accountId}/deactivate")
    @PreAuthorize("hasAuthority('ACCOUNT_WRITE')")
    public void deactivate(@RequestHeader(value = "X-Organization-Id", required = false) UUID orgId,
                           @PathVariable UUID accountId) {
        service.deactivate(orgId, accountId);
    }

    @PostMapping("/{accountId}/ingest")
    @PreAuthorize("hasAuthority('COST_WRITE')")
    public Object ingest(@RequestHeader(value = "X-Organization-Id", required = false) UUID orgId,
                         @PathVariable UUID accountId,
                         @RequestParam LocalDate from, @RequestParam LocalDate to) {
        return service.ingestProvider(orgId, accountId, from, to);
    }

    @GetMapping("/{accountId}/imports")
    @PreAuthorize("hasAuthority('ACCOUNT_READ')")
    public Object imports(@RequestHeader(value = "X-Organization-Id", required = false) UUID orgId,
                          @PathVariable UUID accountId,
                          @PageableDefault(size = 25) Pageable pageable) {
        return service.importHistory(orgId, accountId, pageable);
    }
}
