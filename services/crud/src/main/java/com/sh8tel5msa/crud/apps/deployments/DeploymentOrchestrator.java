package com.sh8tel5msa.crud.apps.deployments;

import static net.logstash.logback.argument.StructuredArguments.kv;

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

@Slf4j
@Service
@RequiredArgsConstructor
public class DeploymentOrchestrator {

    // Must use as we communicate with external services
    private final AppMapper appMapper;
    private final PipelineService pipelineService;
    private final DeploymentService deploymentService;

    public Deployment startDeployment(
        App app,
        TriggerType triggerType,
        String commitSha
    ) {
        log.info(
            "Starting deployment",
            kv("action", "start_deployment"),
            kv("app_id", app.getId()),
            kv("app_name", app.getAppName()),
            kv("trigger", triggerType),
            kv("commit_sha", commitSha)
        );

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
            commitSha,
            app.getAppName(),
            app.getEnvVars().stream().map(appMapper::toDto).toList(),
            config
        );

        var resp = pipelineService.deploy(
            CorrelationIdContext.getOrCreate(),
            deployRequest
        );
        log.info(
            "Pipeline deploy accepted",
            kv("action", "pipeline_deploy_accepted"),
            kv("app_id", app.getId()),
            kv("job_name", resp.jobName()),
            kv("initial_status", resp.status().getClass().getSimpleName())
        );

        var initialStatus = switch (resp.status()) {
            case DeployStatus.Building _ -> BuildStatus.BUILDING;
            case DeployStatus.Running _ -> BuildStatus.SUCCESS;
            case DeployStatus.Failed _ -> BuildStatus.FAILED;
        };

        var deployment = deploymentService.createDeployment(
            app.getId(),
            commitSha,
            resp.jobName(),
            null,
            initialStatus,
            triggerType
        );

        log.info(
            "Deployment started",
            kv("action", "start_deployment_success"),
            kv("app_id", app.getId()),
            kv("deployment_id", deployment.getId()),
            kv("job_name", deployment.getJobName())
        );
        return deployment;
    }
}
