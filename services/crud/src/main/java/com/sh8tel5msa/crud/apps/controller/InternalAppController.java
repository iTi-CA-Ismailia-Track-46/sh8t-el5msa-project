package com.sh8tel5msa.crud.apps.controller;

import com.sh8tel5msa.crud.apps.AppMapper;
import com.sh8tel5msa.crud.apps.AppService;
import com.sh8tel5msa.crud.apps.deployments.DeploymentOrchestrator;
import com.sh8tel5msa.crud.apps.deployments.DeploymentService;
import com.sh8tel5msa.crud.apps.deployments.TriggerType;
import com.sh8tel5msa.crud.apps.dto.DeploymentDto;
import com.sh8tel5msa.crud.apps.dto.InternalDeployRequestDto;
import com.sh8tel5msa.crud.apps.dto.UpdateDeploymentStatusDto;
import io.swagger.v3.oas.annotations.Hidden;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

// NOTE: Should be hidden behind a proxy or adding some shared secret later
@Slf4j
@Hidden
@RestController
@RequestMapping("/internal/apps")
@RequiredArgsConstructor
public class InternalAppController {

    private final AppService appService;
    private final DeploymentService deploymentService;
    private final DeploymentOrchestrator deploymentOrchestrator;
    private final AppMapper appMapper;

    @PutMapping("/deployments/status")
    public void updateDeploymentStatus(
        @RequestBody @Valid UpdateDeploymentStatusDto request
    ) {
        log.info(
            "internal_deployment_status_update_received jobName={} statusType={} hasImageTag={}",
            request.jobName(),
            request.status().getClass().getSimpleName(),
            request.imageTag() != null
        );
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
    }

    @PostMapping("/deploy")
    public DeploymentDto deploy(@RequestBody InternalDeployRequestDto request) {
        log.info(
            "internal_deploy_requested repoUrl={} branch={} commitSha={}",
            request.repoUrl(),
            request.branch(),
            request.commitSha()
        );
        var app = appService.getApp(request.repoUrl(), request.branch());

        var deployment = deploymentOrchestrator.startDeployment(
            app,
            TriggerType.PUSH,
            request.commitSha()
        );

        log.info(
            "internal_deploy_deployment_created appId={} deploymentId={} jobName={}",
            app.getId(),
            deployment.getId(),
            deployment.getJobName()
        );
        return appMapper.toDto(deployment);
    }
}
