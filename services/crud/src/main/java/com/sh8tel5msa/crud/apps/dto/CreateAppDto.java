package com.sh8tel5msa.crud.apps.dto;

import com.fasterxml.jackson.annotation.JsonTypeInfo;
import com.sh8tel5msa.crud.apps.AppType;
import com.sh8tel5msa.crud.common.momiji.AppConfig;
import com.sh8tel5msa.crud.common.validation.ValidName;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

public record CreateAppDto(
    @NotBlank @Size(max = 63) @ValidName String appName,
    @NotNull AppType appType,
    @NotNull List<EnvVarDto> envVars,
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
    Integer organizationId
) {
    public CreateAppDto(
        String appName,
        AppType appType,
        List<EnvVarDto> envVars,
        AppConfig appConfig
    ) {
        this(appName, appType, envVars, appConfig, null);
    }
}
