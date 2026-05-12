package com.sh8tel5msa.crud.apps;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.util.List;
import org.hibernate.validator.constraints.URL;

public record CreateAppDto(
    @NotBlank String appName,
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
            repoUrl = repoUrl.trim()
                .replaceAll("/$", "")
                .replaceAll("(?i)\\.git$", "");
        }
    }
}
