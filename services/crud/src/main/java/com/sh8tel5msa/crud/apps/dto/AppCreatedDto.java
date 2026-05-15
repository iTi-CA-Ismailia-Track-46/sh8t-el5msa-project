package com.sh8tel5msa.crud.apps.dto;

import com.sh8tel5msa.crud.apps.deployments.BuildStatus;

public record AppCreatedDto(AppDto app, DeploymentInfo deployment) {
    public record DeploymentInfo(String jobName, BuildStatus initialStatus) {}
}
