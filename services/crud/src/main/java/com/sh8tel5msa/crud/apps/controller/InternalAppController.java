package com.sh8tel5msa.crud.apps.controller;

import com.sh8tel5msa.crud.apps.AppMapper;
import com.sh8tel5msa.crud.apps.AppService;
import com.sh8tel5msa.crud.apps.deployments.DeploymentOrchestrator;
import com.sh8tel5msa.crud.apps.deployments.DeploymentService;
import com.sh8tel5msa.crud.apps.deployments.TriggerType;
import com.sh8tel5msa.crud.apps.dto.DeploymentDto;
import com.sh8tel5msa.crud.apps.dto.InternalDeployRequestDto;
import com.sh8tel5msa.crud.apps.dto.UpdateDeploymentStatusDto;
import com.sh8tel5msa.crud.common.errors.ErrorResponses.ProblemDetailResponse;
import com.sh8tel5msa.crud.common.errors.ErrorResponses.ValidationErrorResponse;
import io.swagger.v3.oas.annotations.Hidden;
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
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

// NOTE: Should be hidden behind a proxy or adding some shared secret later
@Slf4j
@Hidden
@RestController
@RequestMapping(
    value = "/internal/apps",
    produces = MediaType.APPLICATION_JSON_VALUE
)
@RequiredArgsConstructor
@Tag(
    name = "Internal Applications",
    description = "Internal management of applications and deployments"
)
public class InternalAppController {

    private final AppService appService;
    private final DeploymentService deploymentService;
    private final DeploymentOrchestrator deploymentOrchestrator;
    private final AppMapper appMapper;

    @PutMapping("/deployments/status")
    @Operation(
        summary = "Update deployment status",
        description = "Internal endpoint to update the status of a deployment job."
    )
    @ApiResponses(
        value = {
            @ApiResponse(
                responseCode = "200",
                description = "Deployment status successfully updated"
            ),
            @ApiResponse(
                responseCode = "404",
                description = "Deployment not found",
                content = @Content(
                    schema = @Schema(
                        implementation = ProblemDetailResponse.class
                    )
                )
            ),
            @ApiResponse(
                responseCode = "422",
                description = "Invalid status data",
                content = @Content(
                    schema = @Schema(
                        implementation = ValidationErrorResponse.class
                    )
                )
            ),
        }
    )
    public void updateDeploymentStatus(
        @RequestBody @Valid UpdateDeploymentStatusDto request
    ) {
        log.atInfo()
            .setMessage("Updating deployment status")
            .addKeyValue("action", "internal_update_deployment_status")
            .addKeyValue("job_name", request.jobName())
            .addKeyValue(
                "status_type",
                request.status().getClass().getSimpleName()
            )
            .addKeyValue("has_image_tag", request.imageTag() != null)
            .log();
        // TODO: Workaround, fix later
        var tag = request.imageTag();

        if (tag == null) {
            deploymentService.updateDeploymentStatus(
                request.jobName(),
                request.status(),
                null,
                request.imageTag()
            );
        } else {
            var parts = tag.split(":");
            deploymentService.updateDeploymentStatus(
                request.jobName(),
                request.status(),
                parts[parts.length - 1],
                request.imageTag()
            );
        }
        log.atInfo()
            .setMessage("Updated deployment status")
            .addKeyValue("action", "internal_update_deployment_status_success")
            .addKeyValue("job_name", request.jobName())
            .log();
    }

    @PostMapping("/deploy")
    @Operation(
        summary = "Trigger internal deployment",
        description = "Internal endpoint to trigger a deployment for an application."
    )
    @ApiResponses(
        value = {
            @ApiResponse(
                responseCode = "200",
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
        }
    )
    public List<DeploymentDto> deploy(
        @RequestBody InternalDeployRequestDto request
    ) {
        log.atInfo()
            .setMessage("Starting internal deployment")
            .addKeyValue("action", "internal_deploy")
            .addKeyValue("repo_url", request.repoUrl())
            .addKeyValue("branch", request.branch())
            .addKeyValue("commit_sha", request.commitSha())
            .log();

        // NOTE: A repoUrl + branch combo might contain multiple apps, on PUSH event we'd need to deploy all of them
        var apps = appService.getApps(request.repoUrl(), request.branch());

        var deployments = apps
            .stream()
            .map(app -> {
                var deployment = deploymentOrchestrator.startDeployment(
                    app,
                    TriggerType.PUSH,
                    request.commitSha(),
                    request.commitMessage(),
                    request.authorName(),
                    request.authorAvatarUrl()
                );

                log.atInfo()
                    .setMessage("Started internal deployment")
                    .addKeyValue("action", "internal_deploy_success")
                    .addKeyValue("app_id", app.getId())
                    .addKeyValue("deployment_id", deployment.getId())
                    .addKeyValue("job_name", deployment.getJobName())
                    .log();

                return appMapper.toDto(deployment);
            })
            .toList();

        return deployments;
    }
}
