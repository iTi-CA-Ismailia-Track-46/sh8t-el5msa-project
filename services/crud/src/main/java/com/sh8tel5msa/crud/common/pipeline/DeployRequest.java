package com.sh8tel5msa.crud.common.pipeline;

import com.fasterxml.jackson.annotation.JsonTypeInfo;
import com.sh8tel5msa.crud.apps.dto.EnvVarDto;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.List;

public record DeployRequest(
    @NotBlank String gitUrl,
    @NotBlank String gitBranch,
    String commitSha,
    @NotBlank String appName,
    @NotBlank String rootDirectory,
    List<EnvVarDto> envVars,

    @JsonTypeInfo(
        use = JsonTypeInfo.Id.NAME,
        include = JsonTypeInfo.As.PROPERTY,
        property = "appType"
    )
    @NotNull
    @Valid
    AppConfig appConfig,
    @NotNull
    DeployStrategy strategy
) {}
