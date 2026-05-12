package com.sh8tel5msa.crud.apps;

import jakarta.validation.constraints.NotBlank;

public record InternalDeployRequestDto(
    @NotBlank String repoUrl,
    @NotBlank String branch,
    @NotBlank String commitSha
) {}
