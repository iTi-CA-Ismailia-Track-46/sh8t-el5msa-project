package com.sh8tel5msa.crud.apps.dto;

import com.sh8tel5msa.crud.apps.AppStatus;
import com.sh8tel5msa.crud.apps.AppType;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;

public record AppDto(
    @NotNull Integer id,
    @NotNull String appName,
    @NotNull AppType appType,
    @NotNull AppStatus status,
    String url,
    @NotNull String repoUrl,
    @NotNull String branch,
    @NotNull String rootDirectory,
    @NotNull Instant createdAt,
    @NotNull Instant updatedAt
) {}
