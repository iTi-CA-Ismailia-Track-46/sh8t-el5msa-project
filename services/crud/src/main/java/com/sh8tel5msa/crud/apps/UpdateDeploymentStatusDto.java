package com.sh8tel5msa.crud.apps;

import com.sh8tel5msa.crud.apps.deployments.BuildStatus;
import jakarta.validation.constraints.NotNull;

public record UpdateDeploymentStatusDto(
    @NotNull String jobName,
    @NotNull BuildStatus status,
    @NotNull String imageTag,
    @NotNull String appUrl
) {}
