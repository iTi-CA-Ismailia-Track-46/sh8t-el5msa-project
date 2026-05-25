package com.sh8tel5msa.crud.apps.dto;

import com.fasterxml.jackson.annotation.JsonTypeInfo;
import com.sh8tel5msa.crud.apps.AppType;
import com.sh8tel5msa.crud.common.pipeline.AppConfig;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.hibernate.validator.constraints.URL;

public record CreateAppDto(
    @NotBlank
    @Size(max = 63)
    @Pattern(
        regexp = "^[a-z0-9]([-a-z0-9]*[a-z0-9])?$",
        message = "must consist of lower case alphanumeric characters or '-', and must start and end with an alphanumeric character"
    )
    String appName,
    @NotBlank @URL(regexp = "https:?//github\\.com/.*") String repoUrl,
    @NotBlank String branch,
    @NotNull AppType appType,
    @NotBlank String rootDirectory,
    @NotNull List<EnvVarDto> envVars,
    @JsonTypeInfo(
        use = JsonTypeInfo.Id.NAME,
        include = JsonTypeInfo.As.EXTERNAL_PROPERTY,
        property = "appType"
    )
    @Schema(
        description = "Application configuration. Shape depends on outer appType (SERVER => { port, dockerfilePath }, STATIC => { buildCommand, outputDir }).",
        oneOf = { AppConfig.ServerConfig.class, AppConfig.StaticConfig.class }
    )
    @NotNull
    @Valid
    AppConfig appConfig
) {
    public CreateAppDto {
        if (repoUrl != null) {
            repoUrl = repoUrl
                .trim()
                .replaceAll("/$", "")
                .replaceAll("(?i)\\.git$", "");
        }
    }
}
