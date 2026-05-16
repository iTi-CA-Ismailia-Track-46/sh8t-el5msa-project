package com.sh8tel5msa.crud.common.pipeline;

import com.fasterxml.jackson.annotation.JsonSubTypes;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

@JsonSubTypes(
    {
        @JsonSubTypes.Type(
            value = AppConfig.ServerConfig.class,
            name = "SERVER"
        ),
        @JsonSubTypes.Type(
            value = AppConfig.StaticConfig.class,
            name = "STATIC"
        ),
    }
)
public sealed interface AppConfig {
    public record ServerConfig(
        @NotNull @Positive Integer port
    ) implements AppConfig {}

    public record StaticConfig(
        @NotBlank String buildCommand,
        @NotBlank String outputDir
    ) implements AppConfig {}
}
