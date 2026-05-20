package com.sh8tel5msa.crud.apps.controller;

import static net.logstash.logback.argument.StructuredArguments.kv;

import com.sh8tel5msa.crud.apps.AppMapper;
import com.sh8tel5msa.crud.apps.AppService;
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
        log.debug(
            "Fetching application deployments",
            kv("action", "get_app_deployments"),
            kv("app_id", appId),
            kv("page", pageable.getPageNumber()),
            kv("size", pageable.getPageSize())
        );
        var deployments = PaginatedResponse.from(
            deploymentService
                .getAppDeployments(appId, pageable)
                .map(appMapper::toDto)
        );
        log.info(
            "Successfully retrieved application deployments",
            kv("action", "get_app_deployments_success"),
            kv("app_id", appId),
            kv("count", deployments.content().size())
        );

        return deployments;
    }

    @GetMapping("/latest")
    public DeploymentDto getLatestDeployment(@PathVariable Integer appId) {
        log.debug(
            "Fetching latest deployment",
            kv("action", "get_latest_deployment"),
            kv("app_id", appId)
        );
        var deployment = appMapper.toDto(
            deploymentService.getLatestDeployment(appId)
        );
        log.info(
            "Successfully retrieved latest deployment",
            kv("action", "get_latest_deployment_success"),
            kv("app_id", appId),
            kv("deployment_id", deployment.id())
        );
        return deployment;
    }

    @PostMapping
    @ResponseStatus(code = HttpStatus.CREATED)
    public ResponseEntity<DeploymentDto> redeployApp(
        @PathVariable Integer appId
    ) {
        log.info(
            "Starting application redeployment",
            kv("action", "redeploy_app"),
            kv("app_id", appId)
        );
        var app = appService.getApp(appId);
        var deployment = deploymentOrchestrator.startDeployment(
            app,
            TriggerType.MANUAL,
            app.getCurrentSha()
        );
        log.info(
            "Successfully started application redeployment",
            kv("action", "redeploy_app_success"),
            kv("app_id", appId),
            kv("job_name", deployment.getJobName()),
            kv("status", deployment.getStatus())
        );

        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
            .path("/{id}/deployments/latest")
            .buildAndExpand(app.getId())
            .toUri();

        return ResponseEntity.created(location).body(
            appMapper.toDto(deployment)
        );
    }
}
