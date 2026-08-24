package com.sh8tel5msa.crud.apps.controller;

import com.sh8tel5msa.crud.apps.App;
import com.sh8tel5msa.crud.apps.AppLifecycleOrchestrator;
import com.sh8tel5msa.crud.apps.AppMapper;
import com.sh8tel5msa.crud.apps.AppProvisionResult;
import com.sh8tel5msa.crud.apps.AppService;
import com.sh8tel5msa.crud.apps.deployments.DeploymentService;
import com.sh8tel5msa.crud.apps.dto.AppCreatedDto;
import com.sh8tel5msa.crud.apps.dto.AppCreatedDto.DeploymentInfo;
import com.sh8tel5msa.crud.apps.dto.AppDetailsDto;
import com.sh8tel5msa.crud.apps.dto.AppDto;
import com.sh8tel5msa.crud.apps.dto.CreateAppDto;
import com.sh8tel5msa.crud.apps.dto.UpdateAppDto;
import com.sh8tel5msa.crud.apps.envvars.EnvVar;
import com.sh8tel5msa.crud.common.errors.ErrorResponses.GitHubValidationErrorResponse;
import com.sh8tel5msa.crud.common.errors.ErrorResponses.ProblemDetailResponse;
import com.sh8tel5msa.crud.common.errors.ErrorResponses.ValidationErrorResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@Slf4j
@RestController
@RequestMapping(value = "/apps", produces = MediaType.APPLICATION_JSON_VALUE)
@RequiredArgsConstructor
@Tag(
    name = "Applications",
    description = "Management of user applications and their lifecycles"
)
public class AppController {

    private final AppService appService;
    private final DeploymentService deploymentService;
    private final AppLifecycleOrchestrator appLifecycleOrchestrator;
    private final AppMapper appMapper;

    @PostMapping
    @ResponseStatus(code = HttpStatus.CREATED)
    @Operation(
        summary = "Create a new application",
        description = "Provisions a new application, sets up environment variables, and starts the initial deployment process."
    )
    @ApiResponses(
        value = {
            @ApiResponse(
                responseCode = "201",
                description = "Application successfully created",
                content = @Content(
                    schema = @Schema(implementation = AppCreatedDto.class)
                )
            ),
            @ApiResponse(
                responseCode = "400",
                description = "GitHub validation failed - application needs to be installed",
                content = @Content(
                    schema = @Schema(
                        implementation = GitHubValidationErrorResponse.class
                    )
                )
            ),
            @ApiResponse(
                responseCode = "409",
                description = "Application with this name already exists",
                content = @Content(
                    schema = @Schema(
                        implementation = ProblemDetailResponse.class
                    )
                )
            ),
            @ApiResponse(
                responseCode = "422",
                description = "Validation failed for request fields",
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
    public ResponseEntity<AppCreatedDto> createApp(
        @RequestBody @Valid CreateAppDto req
    ) {
        log.atInfo()
            .setMessage("Starting app creation process")
            .addKeyValue("action", "create_app")
            .addKeyValue("app_name", req.appName())
            .addKeyValue("app_type", req.appType())
            .log();

        App app = appMapper.fromDto(req);
        List<EnvVar> envVars = req
            .envVars()
            .stream()
            .map(appMapper::fromDto)
            .toList();

        AppProvisionResult result = appLifecycleOrchestrator.provisionNewApp(
            app,
            envVars,
            req.organizationId()
        );

        AppCreatedDto responseBody = new AppCreatedDto(
            appMapper.toDto(result.app()),
            new DeploymentInfo(
                result.deployment().getJobName(),
                result.deployment().getStatus()
            )
        );

        log.atInfo()
            .setMessage("Successfully created application")
            .addKeyValue("action", "create_app_success")
            .addKeyValue("app_id", result.app().getId())
            .addKeyValue("app_name", result.app().getAppName())
            .addKeyValue("job_name", result.deployment().getJobName())
            .log();

        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
            .path("/{id}")
            .buildAndExpand(responseBody.app().id())
            .toUri();

        return ResponseEntity.created(location).body(responseBody);
    }

    @GetMapping
    @Operation(
        summary = "List all applications",
        description = "Retrieves a list of all applications belonging to the authenticated user or filtered by organization."
    )
    @ApiResponses(
        value = {
            @ApiResponse(
                responseCode = "200",
                description = "Successfully retrieved applications"
            ),
            @ApiResponse(
                responseCode = "401",
                description = "Unauthorized",
                content = @Content
            ),
        }
    )
    public List<AppDto> getApps(
        @org.springframework.web.bind.annotation.RequestParam(
            required = false
        ) Integer organizationId
    ) {
        log.atDebug()
            .setMessage("Listing applications for user")
            .addKeyValue("action", "list_apps")
            .addKeyValue("organization_id", organizationId)
            .log();

        var apps = appService
            .getAppsForUser(organizationId)
            .stream()
            .map(appMapper::toDto)
            .toList();

        log.atInfo()
            .setMessage("Successfully retrieved applications")
            .addKeyValue("action", "list_apps_success")
            .addKeyValue("count", apps.size())
            .log();

        return apps;
    }

    @GetMapping("/{appId}")
    @Operation(
        summary = "Get application details",
        description = "Retrieves detailed information about a specific application, including its latest deployment status."
    )
    @ApiResponses(
        value = {
            @ApiResponse(
                responseCode = "200",
                description = "Successfully retrieved application details"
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
    public AppDetailsDto getAppDetails(@PathVariable Integer appId) {
        log.atDebug()
            .setMessage("Fetching application details")
            .addKeyValue("action", "get_app_details")
            .addKeyValue("app_id", appId)
            .log();

        var app = appService.getApp(appId);
        var deployment = deploymentService.getLatestDeployment(appId);

        log.atInfo()
            .setMessage("Successfully retrieved application details")
            .addKeyValue("action", "get_app_details_success")
            .addKeyValue("app_id", appId)
            .addKeyValue("app_name", app.getAppName())
            .log();

        return new AppDetailsDto(
            appMapper.toDto(app),
            appMapper.toDto(deployment)
        );
    }

    @DeleteMapping("/{appId}")
    @ResponseStatus(code = HttpStatus.NO_CONTENT)
    @Operation(
        summary = "Delete an application",
        description = "Permanently deletes an application and its associated resources."
    )
    @ApiResponses(
        value = {
            @ApiResponse(
                responseCode = "204",
                description = "Application successfully deleted"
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
    public void deleteApp(@PathVariable Integer appId) {
        log.atInfo()
            .setMessage("Starting application deletion")
            .addKeyValue("action", "delete_app")
            .addKeyValue("app_id", appId)
            .log();

        App app = appLifecycleOrchestrator.deleteApplication(appId);

        log.atInfo()
            .setMessage("Successfully deleted application")
            .addKeyValue("action", "delete_app_success")
            .addKeyValue("app_id", appId)
            .addKeyValue("app_name", app.getAppName())
            .log();
    }

    @PatchMapping("/{appId}")
    @Operation(
        summary = "Update an application",
        description = "Updates application settings such as branch, root directory, and app configuration fields. Only provided fields are updated."
    )
    @ApiResponses(
        value = {
            @ApiResponse(
                responseCode = "200",
                description = "Application successfully updated",
                content = @Content(
                    schema = @Schema(implementation = AppDto.class)
                )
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
                description = "Validation failed for request fields",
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
    public AppDto updateApp(
        @PathVariable Integer appId,
        @RequestBody @Valid UpdateAppDto updated
    ) {
        log.atInfo()
            .setMessage("Starting application update")
            .addKeyValue("action", "update_app")
            .addKeyValue("app_id", appId)
            .addKeyValue("branch_provided", updated.branch() != null)
            .addKeyValue(
                "root_directory_provided",
                updated.rootDirectory() != null
            )
            .addKeyValue("port_provided", updated.port() != null)
            .addKeyValue(
                "dockerfile_path_provided",
                updated.dockerfilePath() != null
            )
            .addKeyValue(
                "build_command_provided",
                updated.buildCommand() != null
            )
            .addKeyValue("out_dir_provided", updated.outDir() != null)
            .addKeyValue("image_ref_provided", updated.imageRef() != null)
            .log();

        App app = appService.updateApp(appId, appMapper.fromDto(updated));

        log.atInfo()
            .setMessage("Successfully updated application")
            .addKeyValue("action", "update_app_success")
            .addKeyValue("app_id", app.getId())
            .addKeyValue("app_name", app.getAppName())
            .log();

        return appMapper.toDto(app);
    }
}
