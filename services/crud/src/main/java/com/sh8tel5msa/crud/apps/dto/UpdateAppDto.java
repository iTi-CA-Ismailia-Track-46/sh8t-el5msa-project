package com.sh8tel5msa.crud.apps.dto;

import jakarta.validation.constraints.Positive;

public record UpdateAppDto(
    String branch,
    String rootDirectory,
    String imageRef,

    // For server type
    @Positive Integer port,
    String dockerfilePath,

    // For static type
    String buildCommand,
    String outDir
) {}
