package com.sh8tel5msa.crud.apps.dto;

import com.fasterxml.jackson.annotation.JsonTypeInfo;
import com.sh8tel5msa.crud.apps.AppStatus;
import com.sh8tel5msa.crud.apps.AppType;
import com.sh8tel5msa.crud.common.momiji.AppConfig;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;

public record AppDto(
    @NotNull Integer id,
    @NotNull String appName,
    @NotNull AppType appType,
    @NotNull AppStatus status,
    String url,
    @JsonTypeInfo(
        use = JsonTypeInfo.Id.NAME,
        include = JsonTypeInfo.As.EXTERNAL_PROPERTY,
        property = "appType"
    )
    @Schema(
        description = "Application configuration. Shape depends on outer appType (SERVER => { port, dockerfilePath, gitUrl, gitBranch, rootDirectory }, STATIC => { buildCommand, outputDir, gitUrl, gitBranch, rootDirectory }, DOCKER_IMAGE => { imageRef, port }).",
        oneOf = {
            AppConfig.ServerConfig.class,
            AppConfig.StaticConfig.class,
            AppConfig.DockerImageConfig.class,
        }
    )
    @NotNull
    @Valid
    AppConfig appConfig,
    @NotNull Instant createdAt,
    @NotNull Instant updatedAt,
    Integer organizationId,
    String organizationName
) {
    public AppDto(
        Integer id,
        String appName,
        AppType appType,
        AppStatus status,
        String url,
        AppConfig appConfig,
        Instant createdAt,
        Instant updatedAt
    ) {
        this(
            id,
            appName,
            appType,
            status,
            url,
            appConfig,
            createdAt,
            updatedAt,
            null,
            null
        );
    }
}
