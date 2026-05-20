package com.sh8tel5msa.crud.apps.deployments;

import com.sh8tel5msa.crud.apps.App;
import com.sh8tel5msa.crud.apps.AppMapper;
import com.sh8tel5msa.crud.common.logging.CorrelationIdContext;
import com.sh8tel5msa.crud.common.pipeline.AppConfig;
import com.sh8tel5msa.crud.common.pipeline.AppConfig.ServerConfig;
import com.sh8tel5msa.crud.common.pipeline.AppConfig.StaticConfig;
import com.sh8tel5msa.crud.common.pipeline.DeployRequest;
import com.sh8tel5msa.crud.common.pipeline.DeployStatus;
import com.sh8tel5msa.crud.common.pipeline.PipelineService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;

@Slf4j
@Service
@RequiredArgsConstructor
public class DeploymentOrchestrator {

    // Must use as we communicate with external services
    private final AppMapper appMapper;
    private final PipelineService pipelineService;
    private final DeploymentService deploymentService;
    private ObjectMapper objectMapper = new ObjectMapper();

    public Deployment startDeployment(
        App app,
        TriggerType triggerType,
        String commitSha
    ) {
        log.info(
            "action=start_deployment app_id={} app_name={} trigger={} commit_sha={}",
            app.getId(),
            app.getAppName(),
            triggerType,
            commitSha
        );

        AppConfig config = switch (app.getAppType()) {
            case SERVER -> new ServerConfig(app.getPort());
            case STATIC -> new StaticConfig(
                app.getBuildCommand(),
                app.getOutDir()
            );
        };

        var envVars = app.getEnvVars().stream().map(appMapper::toDto).toList();
        var deployRequest = new DeployRequest(
            app.getRepoUrl(),
            app.getBranch(),
            commitSha,
            app.getAppName(),
            envVars,
            config
        );

        var resp = pipelineService.deploy(
            CorrelationIdContext.getOrCreate(),
            deployRequest
        );
        log.info(
            "action=pipeline_deploy_accepted app_id={} job_name={} initial_status={}",
            app.getId(),
            resp.jobName(),
            resp.status().getClass().getSimpleName()
        );

        var initialStatus = switch (resp.status()) {
            case DeployStatus.Building _ -> BuildStatus.BUILDING;
            case DeployStatus.Running _ -> BuildStatus.SUCCESS;
            case DeployStatus.Failed _ -> BuildStatus.FAILED;
        };

        String envSnapshot = objectMapper.writeValueAsString(envVars);
        var deployment = deploymentService.createDeployment(
            app.getId(),
            commitSha,
            resp.jobName(),
            null,
            initialStatus,
            envSnapshot,
            triggerType
        );

        log.info(
            "action=start_deployment_success app_id={} deployment_id={} job_name={}",
            app.getId(),
            deployment.getId(),
            deployment.getJobName()
        );
        return deployment;
    }
}
