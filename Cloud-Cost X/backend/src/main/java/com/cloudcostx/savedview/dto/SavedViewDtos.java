package com.cloudcostx.savedview.dto;

import java.time.Instant;
import java.util.UUID;

public final class SavedViewDtos {
    private SavedViewDtos() {}

    public record SavedViewRequest(String name, String resourceType, String filters, Boolean shared,
                                   Boolean isDefault) {}

    public record SavedViewDto(UUID id, String name, String resourceType, String filters, boolean shared,
                               boolean isDefault, boolean owned, Instant createdAt) {}
}
