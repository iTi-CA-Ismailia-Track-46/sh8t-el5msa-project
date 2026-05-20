package com.sh8tel5msa.crud.apps;

import static net.logstash.logback.argument.StructuredArguments.kv;

import com.sh8tel5msa.crud.apps.deployments.DeploymentOrchestrator;
import com.sh8tel5msa.crud.apps.deployments.TriggerType;
import com.sh8tel5msa.crud.apps.envvars.EnvVar;
import com.sh8tel5msa.crud.common.errors.GitHubValidationException;
import com.sh8tel5msa.crud.common.errors.ResourceNotFoundException;
import com.sh8tel5msa.crud.common.github.GitHubService;
import com.sh8tel5msa.crud.common.github.VerifyRequest;
import com.sh8tel5msa.crud.common.kube.KubeService;
import com.sh8tel5msa.crud.common.logging.CorrelationIdContext;
import com.sh8tel5msa.crud.common.storage.StorageService;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@RequiredArgsConstructor
@Service
public class AppLifecycleOrchestrator {

    private final AppService appService;
    private final StorageService storageService;
    private final KubeService kubeService;
    private final GitHubService gitHubService;
    private final DeploymentOrchestrator deploymentOrchestrator;

    @Transactional
    public App deleteApplication(Integer appId) {
        App app = appService.getApp(appId);
        log.info(
            "Deleting application resources",
            kv("action", "delete_app_resources"),
            kv("app_id", appId),
            kv("app_name", app.getAppName()),
            kv("app_type", app.getAppType())
        );

        switch (app.getAppType()) {
            case SERVER -> {
                try {
                    kubeService.deleteAppFromCluster("apps", app.getAppName());
                    log.info(
                        "Deleted Kubernetes resources",
                        kv("action", "delete_kube_resources_success"),
                        kv("app_name", app.getAppName())
                    );
                } catch (ResourceNotFoundException e) {
                    log.warn(
                        "Kubernetes resources not found",
                        kv("action", "delete_kube_resources_not_found"),
                        kv("app_name", app.getAppName()),
                        kv("error", e.getMessage())
                    );
                }
            }
            case STATIC -> {
                storageService.deleteBucket(app.getAppName());
                log.info(
                    "Deleted static bucket",
                    kv("action", "delete_static_bucket_success"),
                    kv("app_name", app.getAppName())
                );
            }
        }

        appService.deleteAppFromDb(appId);
        log.info(
            "Deleted application record",
            kv("action", "delete_app_db_record_success"),
            kv("app_id", appId)
        );
        return app;
    }

    @Transactional
    public AppProvisionResult provisionNewApp(
        App app,
        List<EnvVar> envVars,
        String repoUrl,
        String branch
    ) {
        log.info(
            "Starting application provisioning",
            kv("action", "provision_app"),
            kv("app_name", app.getAppName()),
            kv("repo_url", repoUrl),
            kv("branch", branch)
        );

        var verifyResponse = gitHubService.verify(
            CorrelationIdContext.getOrCreate(),
            new VerifyRequest(app.getRepoUrl(), app.getBranch())
        );

        if (!verifyResponse.success()) {
            log.warn(
                "GitHub verification failed",
                kv("action", "provision_app_github_verify_failed"),
                kv("app_name", app.getAppName()),
                kv("error", verifyResponse.error())
            );
            throw new GitHubValidationException(verifyResponse.error());
        }
        log.info(
            "GitHub verification succeeded",
            kv("action", "provision_app_github_verify_success"),
            kv("app_name", app.getAppName()),
            kv("commit_sha", verifyResponse.commitSha())
        );

        var newApp = appService.createApp(app, envVars);
        log.info(
            "Created application record",
            kv("action", "provision_app_db_record_created"),
            kv("app_id", newApp.getId()),
            kv("app_name", newApp.getAppName())
        );

        var deployment = deploymentOrchestrator.startDeployment(
            newApp,
            TriggerType.INITIAL,
            verifyResponse.commitSha()
        );

        log.info(
            "Provisioned application",
            kv("action", "provision_app_success"),
            kv("app_id", newApp.getId()),
            kv("deployment_id", deployment.getId())
        );
        return new AppProvisionResult(app, deployment);
    }
}
