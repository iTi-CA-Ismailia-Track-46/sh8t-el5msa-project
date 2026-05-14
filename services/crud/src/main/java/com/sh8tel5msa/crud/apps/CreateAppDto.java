package com.sh8tel5msa.crud.apps;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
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
    @NotNull @Positive Integer port,
    @NotNull List<EnvVarDto> envVars
) {
    public CreateAppDto {
        if (repoUrl != null) {
            // Trim whitespace
            // Remove trailing slash
            // Remove .git (case-insensitive)
            repoUrl = repoUrl
                .trim()
                .replaceAll("/$", "")
                .replaceAll("(?i)\\.git$", "");
        }
    }
}
