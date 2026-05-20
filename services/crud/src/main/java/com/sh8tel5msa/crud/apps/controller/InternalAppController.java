package com.sh8tel5msa.crud.apps.controller;

import static net.logstash.logback.argument.StructuredArguments.kv;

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
            "Updating deployment status",
            kv("action", "internal_update_deployment_status"),
            kv("job_name", request.jobName()),
            kv("status_type", request.status().getClass().getSimpleName()),
            kv("has_image_tag", request.imageTag() != null)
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
        log.info(
            "Updated deployment status",
            kv("action", "internal_update_deployment_status_success"),
            kv("job_name", request.jobName())
        );
    }

    @PostMapping("/deploy")
    public DeploymentDto deploy(@RequestBody InternalDeployRequestDto request) {
        log.info(
            "Starting internal deployment",
            kv("action", "internal_deploy"),
            kv("repo_url", request.repoUrl()),
            kv("branch", request.branch()),
            kv("commit_sha", request.commitSha())
        );
        var app = appService.getApp(request.repoUrl(), request.branch());

        var deployment = deploymentOrchestrator.startDeployment(
            app,
            TriggerType.PUSH,
            request.commitSha()
        );

        log.info(
            "Started internal deployment",
            kv("action", "internal_deploy_success"),
            kv("app_id", app.getId()),
            kv("deployment_id", deployment.getId()),
            kv("job_name", deployment.getJobName())
        );
        return appMapper.toDto(deployment);
    }
}
