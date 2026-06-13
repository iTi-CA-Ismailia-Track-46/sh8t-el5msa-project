package com.sh8tel5msa.crud.apps.dto;

import jakarta.validation.constraints.NotBlank;

public record EnvVarDto(
    @NotBlank String name,
    @NotBlank String value,
    Boolean isSecret
) {}
