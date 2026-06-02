package com.sh8tel5msa.crud.apps.deployments;

import com.sh8tel5msa.crud.apps.App;
import com.sh8tel5msa.crud.apps.AppMapper;
import com.sh8tel5msa.crud.apps.AppService;
import com.sh8tel5msa.crud.apps.envvars.EnvVar;
import com.sh8tel5msa.crud.common.kube.KubeService;
import com.sh8tel5msa.crud.common.logging.CorrelationIdContext;
import com.sh8tel5msa.crud.common.pipeline.AppConfig;
import com.sh8tel5msa.crud.common.pipeline.AppConfig.ServerConfig;
import com.sh8tel5msa.crud.common.pipeline.AppConfig.StaticConfig;
import com.sh8tel5msa.crud.common.pipeline.DeployRequest;
import com.sh8tel5msa.crud.common.pipeline.DeployStatus;
import com.sh8tel5msa.crud.common.pipeline.PipelineService;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

@Slf4j
@Service
@RequiredArgsConstructor
public class DeploymentOrchestrator {

    // Must use as we communicate with external services
    private final KubeService kubeService;
    private final AppMapper appMapper;
    private final PipelineService pipelineService;
    private final DeploymentService deploymentService;
    private ObjectMapper objectMapper = new ObjectMapper();
    private final AppService appService;

    public Deployment startDeployment(
        App app,
        TriggerType triggerType,
        String commitSha,
        String commitMessage,
        String authorName,
        String authorAvatarUrl
    ) {
        log.atInfo()
            .setMessage("Starting deployment")
            .addKeyValue("action", "start_deployment")
            .addKeyValue("app_id", app.getId())
            .addKeyValue("app_name", app.getAppName())
            .addKeyValue("trigger", triggerType)
            .addKeyValue("commit_sha", commitSha)
            .log();

        AppConfig config = switch (app.getAppType()) {
            case SERVER -> new ServerConfig(
                app.getPort(),
                app.getDockerfilePath()
            );
            case STATIC -> new StaticConfig(
                app.getBuildCommand(),
                app.getOutDir()
            );
        };

        var nonSecretEnvVars = app
            .getEnvVars()
            .stream()
            .filter(e -> !e.getIsSecret())
            .map(appMapper::toDto)
            .toList();

        var fullEnvVars = app
            .getEnvVars()
            .stream()
            .map(appMapper::toDto)
            .toList();

        var deployRequest = new DeployRequest(
            app.getRepoUrl(),
            app.getBranch(),
            commitSha,
            app.getAppName(),
            app.getRootDirectory(),
            fullEnvVars,
            config
        );

        var resp = pipelineService.deploy(
            CorrelationIdContext.getOrCreate(),
            deployRequest
        );
        log.atInfo()
            .setMessage("Pipeline deploy accepted")
            .addKeyValue("action", "pipeline_deploy_accepted")
            .addKeyValue("app_id", app.getId())
            .addKeyValue("job_name", resp.jobName())
            .addKeyValue(
                "initial_status",
                resp.status().getClass().getSimpleName()
            )
            .log();

        var initialStatus = switch (resp.status()) {
            case DeployStatus.Building _ -> BuildStatus.BUILDING;
            case DeployStatus.Deploying _ -> BuildStatus.DEPLOYING;
            case DeployStatus.Running _ -> BuildStatus.SUCCESS;
            case DeployStatus.Failed _ -> BuildStatus.FAILED;
        };

        String envSnapshot = objectMapper.writeValueAsString(nonSecretEnvVars);
        var deployment = deploymentService.createDeployment(
            app.getId(),
            commitSha,
            resp.jobName(),
            null,
            initialStatus,
            envSnapshot,
            triggerType,
            commitMessage,
            authorName,
            authorAvatarUrl
        );

        log.atInfo()
            .setMessage("Deployment started")
            .addKeyValue("action", "start_deployment_success")
            .addKeyValue("app_id", app.getId())
            .addKeyValue("deployment_id", deployment.getId())
            .addKeyValue("job_name", deployment.getJobName())
            .log();
        return deployment;
    }

    public Deployment rollbackDeployment(Integer appId, Integer deploymentId) {
        log.atInfo()
            .setMessage("Starting rollback operation in orchestrator")
            .addKeyValue("action", "orchestrator_rollback")
            .addKeyValue("app_id", appId)
            .addKeyValue("deployment_id", deploymentId)
            .log();

        Deployment targetDeployment = deploymentService.getDeployment(
            appId,
            deploymentId
        );
        App app = appService.getApp(appId);

        List<EnvVar> snapshotVars = objectMapper.readValue(
            targetDeployment.getEnvSnapshot(),
            new TypeReference<List<EnvVar>>() {}
        );

        List<EnvVar> currentSecretVars = app
            .getEnvVars()
            .stream()
            .filter(EnvVar::getIsSecret)
            .toList();

        List<EnvVar> fullEnvVars = new ArrayList<>(snapshotVars);
        fullEnvVars.addAll(currentSecretVars);

        log.atInfo()
            .setMessage("Patching deployment image in Kubernetes cluster")
            .addKeyValue("action", "kube_patch_image")
            .addKeyValue("app_id", appId)
            .addKeyValue("app_name", app.getAppName())
            .addKeyValue("image_tag", targetDeployment.getImageTag())
            .log();
        kubeService.patchDeploymentImageInCluster(
            "apps",
            app.getAppName(),
            targetDeployment.getImageTag(),
            fullEnvVars
        );
        log.atInfo()
            .setMessage("Deployment image patched in Kubernetes cluster")
            .addKeyValue("action", "kube_patch_image_success")
            .addKeyValue("app_id", appId)
            .addKeyValue("app_name", app.getAppName())
            .log();

        Deployment deployment = deploymentService.createDeployment(
            appId,
            targetDeployment.getCommitSha(),
            null,
            targetDeployment.getImageTag(),
            BuildStatus.SUCCESS, // Rollback deployments are considered successful in terms of triggering
            targetDeployment.getEnvSnapshot(),
            TriggerType.ROLLBACK,
            targetDeployment.getCommitMessage(),
            targetDeployment.getAuthorName(),
            targetDeployment.getAuthorAvatarUrl()
        );
        log.atInfo()
            .setMessage("New deployment record created for rollback")
            .addKeyValue("action", "create_rollback_deployment_record")
            .addKeyValue("app_id", appId)
            .addKeyValue("deployment_id", deployment.getId())
            .log();

        log.atInfo()
            .setMessage("Applying environment variable snapshot for rollback")
            .addKeyValue("action", "apply_env_snapshot")
            .addKeyValue("app_id", appId)
            .log();
        appService.applyEnvVarSnapshot(app, fullEnvVars);
        log.atInfo()
            .setMessage("Environment variable snapshot applied for rollback")
            .addKeyValue("action", "apply_env_snapshot_success")
            .addKeyValue("app_id", appId)
            .log();

        log.atInfo()
            .setMessage(
                "Rollback operation completed successfully in orchestrator"
            )
            .addKeyValue("action", "orchestrator_rollback_success")
            .addKeyValue("app_id", appId)
            .addKeyValue("deployment_id", deployment.getId())
            .log();
        return deployment;
    }
}
