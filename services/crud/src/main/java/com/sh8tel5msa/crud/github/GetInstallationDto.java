package com.sh8tel5msa.crud.github;

public record GetInstallationDto(
    String installationId,
    String username,
    String avatarUrl
) {}
