package com.sh8tel5msa.crud.apps.controller;

import com.sh8tel5msa.crud.apps.AppMapper;
import com.sh8tel5msa.crud.apps.AppService;
import com.sh8tel5msa.crud.apps.deployments.Deployment;
import com.sh8tel5msa.crud.apps.deployments.DeploymentOrchestrator;
import com.sh8tel5msa.crud.apps.deployments.DeploymentService;
import com.sh8tel5msa.crud.apps.deployments.TriggerType;
import com.sh8tel5msa.crud.apps.dto.AppStatusDto;
import com.sh8tel5msa.crud.apps.dto.DeploymentDto;
import com.sh8tel5msa.crud.common.dto.PaginatedResponse;
import com.sh8tel5msa.crud.common.errors.ErrorResponses.ProblemDetailResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.net.URI;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@RestController
@RequestMapping("/apps/{appId}/deployments")
@RequiredArgsConstructor
@Slf4j
@Tag(
    name = "Deployments",
    description = "Management of application deployments and history"
)
public class AppDeploymentController {

    private final AppService appService;
    private final DeploymentService deploymentService;
    private final DeploymentOrchestrator deploymentOrchestrator;
    private final AppMapper appMapper;

    @GetMapping
    @Operation(
        summary = "List application deployments",
        description = "Retrieves a paginated list of deployments for a specific application."
    )
    @ApiResponses(
        value = {
            @ApiResponse(
                responseCode = "200",
                description = "Successfully retrieved deployments"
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
    public PaginatedResponse<DeploymentDto> getAppDeployments(
        @PathVariable Integer appId,
        @PageableDefault Pageable pageable
    ) {
        log.atDebug()
            .setMessage("Fetching application deployments")
            .addKeyValue("action", "get_app_deployments")
            .addKeyValue("app_id", appId)
            .addKeyValue("page", pageable.getPageNumber())
            .addKeyValue("size", pageable.getPageSize())
            .log();
        var deployments = PaginatedResponse.from(
            deploymentService
                .getAppDeployments(appId, pageable)
                .map(appMapper::toDto)
        );
        log.atInfo()
            .setMessage("Successfully retrieved application deployments")
            .addKeyValue("action", "get_app_deployments_success")
            .addKeyValue("app_id", appId)
            .addKeyValue("count", deployments.content().size())
            .log();

        return deployments;
    }

    @GetMapping("/status")
    @Operation(
        summary = "Get deployment and app status for polling",
        description = "Lightweight endpoint optimized for frequent polling. Returns current deployment status (BUILDING, DEPLOYING, SUCCESS, FAILED) and app health status (RUNNING, STOPPED, ERRORED) with minimal payload."
    )
    @ApiResponses(
        value = {
            @ApiResponse(
                responseCode = "200",
                description = "Successfully retrieved status",
                content = @Content(
                    schema = @Schema(implementation = AppStatusDto.class)
                )
            ),
            @ApiResponse(
                responseCode = "404",
                description = "Application not found or no deployments exist",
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
    public AppStatusDto getAppStatus(@PathVariable Integer appId) {
        log.atDebug()
            .setMessage("Fetching app and deployment status")
            .addKeyValue("action", "get_app_status")
            .addKeyValue("app_id", appId)
            .log();

        var app = appService.getApp(appId);
        var latestDeployment = deploymentService.getLatestDeployment(appId);

        var status = new AppStatusDto(
            new AppStatusDto.AppInfo(app.getStatus(), app.getUrl()),
            new AppStatusDto.DeploymentInfo(
                latestDeployment.getId(),
                latestDeployment.getStatus(),
                latestDeployment.getCreatedAt()
            )
        );

        log.atDebug()
            .setMessage("Successfully retrieved app and deployment status")
            .addKeyValue("action", "get_app_status_success")
            .addKeyValue("app_id", appId)
            .addKeyValue("deployment_id", status.deployment().id())
            .addKeyValue("deployment_status", status.deployment().status())
            .addKeyValue("app_status", status.app().status())
            .log();

        return status;
    }

    @PostMapping
    @ResponseStatus(code = HttpStatus.CREATED)
    @Operation(
        summary = "Redeploy application",
        description = "Triggers a new deployment for the application using its current source code state."
    )
    @ApiResponses(
        value = {
            @ApiResponse(
                responseCode = "201",
                description = "Deployment successfully triggered",
                content = @Content(
                    schema = @Schema(implementation = DeploymentDto.class)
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
                responseCode = "401",
                description = "Unauthorized",
                content = @Content
            ),
        }
    )
    public ResponseEntity<DeploymentDto> redeployApp(
        @PathVariable Integer appId
    ) {
        log.atInfo()
            .setMessage("Starting application redeployment")
            .addKeyValue("action", "redeploy_app")
            .addKeyValue("app_id", appId)
            .log();
        var app = appService.getApp(appId);
        // TODO: Refactor to reduce DB calls
        var latestDeployment = deploymentService.getLatestDeployment(appId);
        var deployment = deploymentOrchestrator.startDeployment(
            app,
            TriggerType.MANUAL,
            latestDeployment.getCommitSha(),
            latestDeployment.getCommitMessage(),
            latestDeployment.getAuthorName(),
            latestDeployment.getAuthorAvatarUrl()
        );
        log.atInfo()
            .setMessage("Successfully started application redeployment")
            .addKeyValue("action", "redeploy_app_success")
            .addKeyValue("app_id", appId)
            .addKeyValue("job_name", deployment.getJobName())
            .addKeyValue("status", deployment.getStatus())
            .log();

        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
            .path("/{id}/deployments/latest")
            .buildAndExpand(app.getId())
            .toUri();

        return ResponseEntity.created(location).body(
            appMapper.toDto(deployment)
        );
    }

    @PatchMapping("/{deploymentId}/rollback")
    public ResponseEntity<DeploymentDto> rollbackDeployment(
        @PathVariable Integer appId,
        @PathVariable Integer deploymentId
    ) {
        log.atInfo()
            .setMessage("Initiating rollback for deployment")
            .addKeyValue("action", "rollback_deployment")
            .addKeyValue("app_id", appId)
            .addKeyValue("deployment_id", deploymentId)
            .log();

        Deployment deployment = deploymentOrchestrator.rollbackDeployment(
            appId,
            deploymentId
        );

        log.atInfo()
            .setMessage("Successfully rolled back deployment")
            .addKeyValue("action", "rollback_deployment_success")
            .addKeyValue("app_id", appId)
            .addKeyValue("deployment_id", deployment.getId())
            .log();

        return ResponseEntity.ok(appMapper.toDto(deployment));
    }
}
