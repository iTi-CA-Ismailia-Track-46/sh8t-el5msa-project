package com.sh8tel5msa.crud.common.pipeline;

import com.fasterxml.jackson.annotation.JsonSubTypes;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

@JsonSubTypes({
    @JsonSubTypes.Type(value = AppConfig.ServerConfig.class, name = "SERVER"),
    @JsonSubTypes.Type(value = AppConfig.StaticConfig.class, name = "STATIC"),
    @JsonSubTypes.Type(
        value = AppConfig.DockerImageConfig.class,
        name = "DOCKER_IMAGE"
    ),
})
public sealed interface AppConfig {
    public record ServerConfig(
        @NotNull @Positive Integer port,
        @NotBlank String dockerfilePath,
        @NotBlank
        @org.hibernate.validator.constraints.URL(
            regexp = "https:?//github\\.com/.*"
        )
        String gitUrl,
        @NotBlank String gitBranch,
        String commitSha,
        @NotBlank String rootDirectory
    ) implements AppConfig {
        public ServerConfig {
            if (gitUrl != null) {
                gitUrl = gitUrl
                    .trim()
                    .replaceAll("/$", "")
                    .replaceAll("(?i)\\.git$", "");
            }
        }
    }

    public record StaticConfig(
        @NotBlank String buildCommand,
        @NotBlank String outputDir,
        @NotBlank
        @org.hibernate.validator.constraints.URL(
            regexp = "https:?//github\\.com/.*"
        )
        String gitUrl,
        @NotBlank String gitBranch,
        String commitSha,
        @NotBlank String rootDirectory
    ) implements AppConfig {
        public StaticConfig {
            if (gitUrl != null) {
                gitUrl = gitUrl
                    .trim()
                    .replaceAll("/$", "")
                    .replaceAll("(?i)\\.git$", "");
            }
        }
    }

    public record DockerImageConfig(
        @NotNull @Positive Integer port,
        @NotBlank String imageRef
    ) implements AppConfig {}
}
