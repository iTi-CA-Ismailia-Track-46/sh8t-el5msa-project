package com.sh8tel5msa.crud.apps.dto;

import com.sh8tel5msa.crud.common.momiji.DeployStatus;

import jakarta.validation.constraints.NotNull;

public record UpdateDeploymentStatusDto(
    String jobName,
    @NotNull DeployStatus status,
    // Optional
    String imageTag
) {}
