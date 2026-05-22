package com.sh8tel5msa.crud.apps.controller;

import com.sh8tel5msa.crud.apps.AppMapper;
import com.sh8tel5msa.crud.apps.AppService;
import com.sh8tel5msa.crud.apps.deployments.Deployment;
import com.sh8tel5msa.crud.apps.deployments.DeploymentOrchestrator;
import com.sh8tel5msa.crud.apps.deployments.DeploymentService;
import com.sh8tel5msa.crud.apps.deployments.TriggerType;
import com.sh8tel5msa.crud.apps.dto.DeploymentDto;
import com.sh8tel5msa.crud.common.dto.PaginatedResponse;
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
public class AppDeploymentController {

    private final AppService appService;
    private final DeploymentService deploymentService;
    private final DeploymentOrchestrator deploymentOrchestrator;
    private final AppMapper appMapper;

    @GetMapping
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

    @GetMapping("/latest")
    public DeploymentDto getLatestDeployment(@PathVariable Integer appId) {
        log.atDebug()
            .setMessage("Fetching latest deployment")
            .addKeyValue("action", "get_latest_deployment")
            .addKeyValue("app_id", appId)
            .log();
        var deployment = appMapper.toDto(
            deploymentService.getLatestDeployment(appId)
        );
        log.atInfo()
            .setMessage("Successfully retrieved latest deployment")
            .addKeyValue("action", "get_latest_deployment_success")
            .addKeyValue("app_id", appId)
            .addKeyValue("deployment_id", deployment.id())
            .log();
        return deployment;
    }

    @PostMapping
    @ResponseStatus(code = HttpStatus.CREATED)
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
            app.getCurrentSha(),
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
        Deployment deployment = deploymentOrchestrator.rollbackDeployment(
            appId,
            deploymentId
        );
        return ResponseEntity.ok(appMapper.toDto(deployment));
    }
}
