package com.sh8tel5msa.crud.apps.dto;

import com.sh8tel5msa.crud.apps.deployments.BuildStatus;
import com.sh8tel5msa.crud.apps.deployments.TriggerType;

public record DeploymentDto(
    Integer id,
    String commitSha,
    String imageTag,
    BuildStatus status,
    TriggerType triggeredBy
) {}
