package com.cloudcostx.identity.dto;

import com.cloudcostx.identity.domain.PlatformRole;
import java.util.UUID;

public record OrganizationSummary(UUID id, String name, String slug, PlatformRole role) {
}
