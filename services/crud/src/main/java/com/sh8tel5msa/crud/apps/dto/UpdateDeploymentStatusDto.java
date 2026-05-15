package com.sh8tel5msa.crud.apps.dto;

import com.sh8tel5msa.crud.common.pipeline.DeployStatus;

import jakarta.validation.constraints.NotNull;

public record UpdateDeploymentStatusDto(
    @NotNull String jobName,
    @NotNull DeployStatus status,
    // Optional
    String imageTag
) {}
