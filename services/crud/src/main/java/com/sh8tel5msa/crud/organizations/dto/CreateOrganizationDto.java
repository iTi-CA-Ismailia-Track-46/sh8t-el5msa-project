package com.sh8tel5msa.crud.organizations.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateOrganizationDto(
    @NotBlank(message = "Organization name is required")
    @Size(min = 2, max = 50, message = "Name must be between 2 and 50 characters")
    String name
) {}
