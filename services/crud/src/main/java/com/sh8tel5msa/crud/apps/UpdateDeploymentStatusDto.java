package com.sh8tel5msa.crud.apps;

import com.sh8tel5msa.crud.apps.pipeline.DeployStatus;
import jakarta.validation.constraints.NotNull;

public record UpdateDeploymentStatusDto(
    @NotNull String jobName,
    @NotNull DeployStatus status,
    // Optional
    String imageTag
) {}
