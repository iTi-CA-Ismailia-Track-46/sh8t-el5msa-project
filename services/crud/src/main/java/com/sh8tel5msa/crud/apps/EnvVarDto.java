package com.sh8tel5msa.crud.apps;

import jakarta.validation.constraints.NotBlank;

public record EnvVarDto(@NotBlank String name, @NotBlank String value) {}
