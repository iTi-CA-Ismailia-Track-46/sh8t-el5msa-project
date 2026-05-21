package com.sh8tel5msa.crud.apps.dto;

import com.sh8tel5msa.crud.apps.deployments.BuildStatus;
import com.sh8tel5msa.crud.apps.deployments.TriggerType;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;

public record DeploymentDto(
    @NotNull Integer id,
    @NotNull String commitSha,
    String imageTag,
    @NotNull BuildStatus status,
    @NotNull TriggerType triggeredBy,
    @NotNull Instant createdAt,
    String commitMessage,
    String authorName,
    String authorAvatarUrl
) {}
