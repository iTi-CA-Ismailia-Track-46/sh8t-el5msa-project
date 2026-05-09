package com.sh8tel5msa.crud.apps;

import com.sh8tel5msa.crud.apps.deployments.BuildStatus;

public record AppCreatedDto(AppDto app, DeploymentInfo deployment) {}

record DeploymentInfo(String jobName, BuildStatus initialStatus) {}
