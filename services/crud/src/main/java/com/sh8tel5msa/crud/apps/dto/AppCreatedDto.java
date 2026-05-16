package com.sh8tel5msa.crud.apps.dto;

import com.sh8tel5msa.crud.apps.deployments.BuildStatus;
import jakarta.validation.constraints.NotNull;

public record AppCreatedDto(@NotNull AppDto app, @NotNull DeploymentInfo deployment) {
    public record DeploymentInfo(@NotNull String jobName, @NotNull BuildStatus initialStatus) {}
}
