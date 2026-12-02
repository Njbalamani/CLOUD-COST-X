package com.cloudcostx.inventory.dto;

import com.cloudcostx.cloudaccount.domain.ProviderCode;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class InventoryDtos {
    private InventoryDtos() {}

    public record ResourceRequest(ProviderCode provider, UUID cloudAccountId, String providerResourceId,
                                  String name, String resourceType, String resourceCategory, String region,
                                  UUID projectId, UUID ownerUserId, String status, Map<String, String> tags) {}

    public record ResourceDto(UUID id, ProviderCode provider, String providerResourceId, String name,
                              String resourceType, String resourceCategory, String region, UUID projectId,
                              UUID ownerUserId, String status, String source, Instant lastSeenAt,
                              List<TagDto> tags) {}

    public record TagDto(String key, String value) {}

    public record HistoryDto(UUID id, String changeType, String details, Instant createdAt) {}
}
