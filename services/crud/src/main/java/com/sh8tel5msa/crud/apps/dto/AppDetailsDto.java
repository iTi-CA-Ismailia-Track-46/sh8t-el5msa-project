package com.sh8tel5msa.crud.apps.dto;

import jakarta.validation.constraints.NotNull;

public record AppDetailsDto(@NotNull AppDto app, @NotNull DeploymentDto deployment) {}
