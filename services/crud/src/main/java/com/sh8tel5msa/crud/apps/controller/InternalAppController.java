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
    public DeploymentDto deploy(@RequestBody InternalDeployRequestDto request) {
        log.atInfo()
            .setMessage("Starting internal deployment")
            .addKeyValue("action", "internal_deploy")
            .addKeyValue("repo_url", request.repoUrl())
            .addKeyValue("branch", request.branch())
            .addKeyValue("commit_sha", request.commitSha())
            .log();
        var app = appService.getApp(request.repoUrl(), request.branch());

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
    }
}
