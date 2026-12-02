package com.cloudcostx.identity.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RegisterOrganizationRequest(
        @NotBlank @Size(min = 2, max = 190) String organizationName,
        @NotBlank @Size(min = 2, max = 120) String slug,
        @NotBlank @Email String adminEmail,
        @NotBlank @Size(min = 8, max = 128) String adminPassword,
        @NotBlank @Size(min = 2, max = 190) String adminFullName,
        String description,
        String defaultCurrency
) {}
