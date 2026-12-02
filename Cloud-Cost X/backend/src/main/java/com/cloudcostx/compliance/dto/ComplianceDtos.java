package com.cloudcostx.compliance.dto;

import java.util.List;

public final class ComplianceDtos {
    private ComplianceDtos() {}

    public record CheckDto(String code, String status, String evidence, String remediation) {}

    public record ComplianceDto(long billingRecords, long demoRecords, long credentialReferences,
                                List<CheckDto> checks) {}
}
