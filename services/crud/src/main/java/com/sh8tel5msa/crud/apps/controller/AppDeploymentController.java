package com.sh8tel5msa.crud.apps.controller;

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
            "action=get_app_deployments app_id={} page={} size={}",
            appId,
            pageable.getPageNumber(),
            pageable.getPageSize()
        );
        var deployments = PaginatedResponse.from(
            deploymentService
                .getAppDeployments(appId, pageable)
                .map(appMapper::toDto)
        );
        log.info(
            "action=get_app_deployments_success app_id={} count={}",
            appId,
            deployments.content().size()
        );

        return deployments;
    }

    @GetMapping("/latest")
    public DeploymentDto getLatestDeployment(@PathVariable Integer appId) {
        log.debug("action=get_latest_deployment app_id={}", appId);
        var deployment = appMapper.toDto(
            deploymentService.getLatestDeployment(appId)
        );
        log.info(
            "action=get_latest_deployment_success app_id={} deployment_id={}",
            appId,
            deployment.id()
        );
        return deployment;
    }

    @PostMapping
    @ResponseStatus(code = HttpStatus.CREATED)
    public ResponseEntity<DeploymentDto> redeployApp(
        @PathVariable Integer appId
    ) {
        log.info("action=redeploy_app app_id={}", appId);
        var app = appService.getApp(appId);
        var deployment = deploymentOrchestrator.startDeployment(
            app,
            TriggerType.MANUAL,
            app.getCurrentSha()
        );
        log.info(
            "action=redeploy_app_success app_id={} job_name={} status={}",
            appId,
            deployment.getJobName(),
            deployment.getStatus()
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
