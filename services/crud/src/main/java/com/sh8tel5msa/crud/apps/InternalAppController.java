package com.sh8tel5msa.crud.apps;

import com.sh8tel5msa.crud.apps.deployments.BuildStatus;
import com.sh8tel5msa.crud.apps.deployments.TriggerType;
import com.sh8tel5msa.crud.apps.pipeline.AppConfig;
import com.sh8tel5msa.crud.apps.pipeline.AppConfig.ServerConfig;
import com.sh8tel5msa.crud.apps.pipeline.AppConfig.StaticConfig;
import com.sh8tel5msa.crud.apps.pipeline.DeployRequest;
import com.sh8tel5msa.crud.apps.pipeline.DeployStatus;
import com.sh8tel5msa.crud.apps.pipeline.PipelineService;
import com.sh8tel5msa.crud.common.logging.CorrelationIdContext;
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
@RestController
@RequestMapping("/internal/apps")
@RequiredArgsConstructor
public class InternalAppController {

    private final AppService appService;
    private final PipelineService pipelineService;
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
            appService.updateDeploymentStatus(
                request.jobName(),
                request.status(),
                null,
                request.imageTag()
            );
        } else {
            var parts = tag.split(":");
            appService.updateDeploymentStatus(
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

        AppConfig config = switch (app.getAppType()) {
            case SERVER -> new ServerConfig(app.getPort());
            case STATIC -> new StaticConfig(
                app.getBuildCommand(),
                app.getOutDir()
            );
        };

        var deployRequest = new DeployRequest(
            app.getRepoUrl(),
            app.getBranch(),
            request.commitSha(),
            app.getAppName(),
            app.getEnvVars().stream().map(appMapper::toDto).toList(),
            config
        );

        var resp = pipelineService.deploy(
            CorrelationIdContext.getOrCreate(),
            deployRequest
        );
        log.info(
            "internal_deploy_pipeline_accepted appId={} jobName={} statusType={}",
            app.getId(),
            resp.jobName(),
            resp.status().getClass().getSimpleName()
        );

        var initialStatus =
            resp.status() instanceof DeployStatus.Building
                ? BuildStatus.BUILDING
                : BuildStatus.FAILED;

        var deployment = appService.createDeployment(
            app.getId(),
            request.commitSha(),
            resp.jobName(),
            null,
            initialStatus,
            TriggerType.PUSH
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
