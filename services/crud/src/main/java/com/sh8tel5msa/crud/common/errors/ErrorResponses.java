package com.sh8tel5msa.crud.common.errors;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.Map;

public class ErrorResponses {

    @Schema(description = "Standard Problem Detail response")
    public record ProblemDetailResponse(
        @Schema(example = "about:blank") String type,
        @Schema(example = "Not Found") String title,
        @Schema(example = "404") int status,
        @Schema(example = "Resource not found") String detail,
        @Schema(example = "/api/resource/1") String path,
        @Schema(example = "550e8400-e29b-41d4-a716-446655440000")
        String correlationId
    ) {}

    @Schema(description = "Error response for validation failures")
    public record ValidationErrorResponse(
        @Schema(example = "about:blank") String type,
        @Schema(example = "Unprocessable Content") String title,
        @Schema(example = "422") int status,
        @Schema(example = "Validation failed") String detail,
        @Schema(example = "/apps") String path,
        @Schema(example = "550e8400-e29b-41d4-a716-446655440000")
        String correlationId,
        @Schema(description = "Map of field names to error messages")
        Map<String, String> fieldErrors
    ) {}

    @Schema(description = "Error response when GitHub validation fails")
    public record GitHubValidationErrorResponse(
        @Schema(example = "about:blank") String type,
        @Schema(example = "Bad Request") String title,
        @Schema(example = "400") int status,
        @Schema(example = "GitHub validation failed") String detail,
        @Schema(example = "/apps") String path,
        @Schema(example = "550e8400-e29b-41d4-a716-446655440000")
        String correlationId,
        @Schema(example = "https://github.com/apps/my-app/installations/new")
        String installationUrl
    ) {}
}
