package com.sh8tel5msa.crud.apps.dto;

import com.sh8tel5msa.crud.apps.AppStatus;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;

public record AppDto(
    @NotNull Integer id,
    @NotNull String appName,
    @NotNull AppStatus status,
    String url,
    @NotNull String repoUrl,
    @NotNull String branch,
    @NotNull Instant createdAt,
    @NotNull Instant updatedAt
) {}
