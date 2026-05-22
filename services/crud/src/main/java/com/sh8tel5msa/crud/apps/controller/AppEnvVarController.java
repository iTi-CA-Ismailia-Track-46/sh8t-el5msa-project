package com.sh8tel5msa.crud.apps.controller;

import com.sh8tel5msa.crud.apps.AppMapper;
import com.sh8tel5msa.crud.apps.AppService;
import com.sh8tel5msa.crud.apps.dto.EnvVarDto;
import com.sh8tel5msa.crud.common.errors.ErrorResponses.ProblemDetailResponse;
import com.sh8tel5msa.crud.common.errors.ErrorResponses.ValidationErrorResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Slf4j
@RestController
@RequestMapping(
    value = "/apps/{appId}/env",
    produces = MediaType.APPLICATION_JSON_VALUE
)
@RequiredArgsConstructor
@Tag(
    name = "Environment Variables",
    description = "Management of application-specific environment variables"
)
public class AppEnvVarController {

    private final AppService appService;
    private final AppMapper appMapper;

    @GetMapping
    @Operation(
        summary = "Get application environment variables",
        description = "Retrieves a list of all environment variables configured for a specific application."
    )
    @ApiResponses(
        value = {
            @ApiResponse(
                responseCode = "200",
                description = "Successfully retrieved environment variables"
            ),
            @ApiResponse(
                responseCode = "404",
                description = "Application not found",
                content = @Content(
                    schema = @Schema(
                        implementation = ProblemDetailResponse.class
                    )
                )
            ),
            @ApiResponse(
                responseCode = "401",
                description = "Unauthorized",
                content = @Content
            ),
        }
    )
    public List<EnvVarDto> getEnvVars(@PathVariable Integer appId) {
        log.atDebug()
            .setMessage("Fetching environment variables")
            .addKeyValue("action", "get_env_vars")
            .addKeyValue("app_id", appId)
            .log();
        var envVars = appService
            .getEnvVarsForApp(appId)
            .stream()
            .map(appMapper::toDto)
            .toList();
        log.atInfo()
            .setMessage("Fetched environment variables")
            .addKeyValue("action", "get_env_vars_success")
            .addKeyValue("app_id", appId)
            .addKeyValue("count", envVars.size())
            .log();
        return envVars;
    }

    @PutMapping
    @Operation(
        summary = "Set environment variable",
        description = "Creates or updates an environment variable for a specific application."
    )
    @ApiResponses(
        value = {
            @ApiResponse(
                responseCode = "200",
                description = "Environment variable successfully set"
            ),
            @ApiResponse(
                responseCode = "404",
                description = "Application not found",
                content = @Content(
                    schema = @Schema(
                        implementation = ProblemDetailResponse.class
                    )
                )
            ),
            @ApiResponse(
                responseCode = "422",
                description = "Invalid environment variable data",
                content = @Content(
                    schema = @Schema(
                        implementation = ValidationErrorResponse.class
                    )
                )
            ),
            @ApiResponse(
                responseCode = "401",
                description = "Unauthorized",
                content = @Content
            ),
        }
    )
    public void setEnvVar(
        @PathVariable Integer appId,
        @RequestBody @Valid EnvVarDto envVar
    ) {
        log.atInfo()
            .setMessage("Setting environment variable")
            .addKeyValue("action", "set_env_var")
            .addKeyValue("app_id", appId)
            .addKeyValue("key", envVar.name())
            .log();
        appService.addEnvVar(appId, appMapper.fromDto(envVar));
        log.atInfo()
            .setMessage("Set environment variable")
            .addKeyValue("action", "set_env_var_success")
            .addKeyValue("app_id", appId)
            .addKeyValue("key", envVar.name())
            .log();
    }

    @DeleteMapping("/{key}")
    @ResponseStatus(code = HttpStatus.NO_CONTENT)
    @Operation(
        summary = "Delete environment variable",
        description = "Removes an environment variable from a specific application."
    )
    @ApiResponses(
        value = {
            @ApiResponse(
                responseCode = "204",
                description = "Environment variable successfully deleted"
            ),
            @ApiResponse(
                responseCode = "404",
                description = "Application or environment variable not found",
                content = @Content(
                    schema = @Schema(
                        implementation = ProblemDetailResponse.class
                    )
                )
            ),
            @ApiResponse(
                responseCode = "401",
                description = "Unauthorized",
                content = @Content
            ),
        }
    )
    public void deleteEnvVar(
        @PathVariable Integer appId,
        @PathVariable String key
    ) {
        log.atInfo()
            .setMessage("Deleting environment variable")
            .addKeyValue("action", "delete_env_var")
            .addKeyValue("app_id", appId)
            .addKeyValue("key", key)
            .log();
        appService.deleteEnvVar(appId, key);
        log.atInfo()
            .setMessage("Deleted environment variable")
            .addKeyValue("action", "delete_env_var_success")
            .addKeyValue("app_id", appId)
            .addKeyValue("key", key)
            .log();
    }
}
