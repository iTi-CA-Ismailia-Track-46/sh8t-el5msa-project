package com.sh8tel5msa.crud.apps.dto;

import com.sh8tel5msa.crud.apps.AppStatus;
import com.sh8tel5msa.crud.apps.deployments.BuildStatus;
import java.time.Instant;

public record AppStatusDto(AppInfo app, DeploymentInfo deployment) {
    public record DeploymentInfo(
        Integer id,
        BuildStatus status,
        Instant createdAt
    ) {}

    public record AppInfo(AppStatus status, String url) {}
}
