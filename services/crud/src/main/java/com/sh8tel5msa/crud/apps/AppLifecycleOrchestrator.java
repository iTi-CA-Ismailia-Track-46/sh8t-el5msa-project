package com.sh8tel5msa.crud.apps;

import com.sh8tel5msa.crud.apps.deployments.DeploymentOrchestrator;
import com.sh8tel5msa.crud.apps.deployments.TriggerType;
import com.sh8tel5msa.crud.apps.envvars.EnvVar;
import com.sh8tel5msa.crud.common.errors.GitHubValidationException;
import com.sh8tel5msa.crud.common.errors.ResourceNotFoundException;
import com.sh8tel5msa.crud.common.github.GitHubService;
import com.sh8tel5msa.crud.common.github.VerifyRequest;
import com.sh8tel5msa.crud.common.github.VerifyResponse;
import com.sh8tel5msa.crud.common.kube.KubeService;
import com.sh8tel5msa.crud.common.logging.CorrelationIdContext;
import com.sh8tel5msa.crud.common.storage.StorageService;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.reactive.function.client.WebClientResponseException;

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
        log.atInfo()
            .setMessage("Deleting application resources")
            .addKeyValue("action", "delete_app_resources")
            .addKeyValue("app_id", appId)
            .addKeyValue("app_name", app.getAppName())
            .addKeyValue("app_type", app.getAppType())
            .log();

        switch (app.getAppType()) {
            case SERVER -> {
                try {
                    kubeService.deleteAppFromCluster("apps", app.getAppName());
                    log.atInfo()
                        .setMessage("Deleted Kubernetes resources")
                        .addKeyValue("action", "delete_kube_resources_success")
                        .addKeyValue("app_name", app.getAppName())
                        .log();
                } catch (ResourceNotFoundException e) {
                    log.atWarn()
                        .setMessage("Kubernetes resources not found")
                        .addKeyValue(
                            "action",
                            "delete_kube_resources_not_found"
                        )
                        .addKeyValue("app_name", app.getAppName())
                        .addKeyValue("error", e.getMessage())
                        .log();
                }
            }
            case STATIC -> {
                storageService.deleteBucket(app.getAppName());
                log.atInfo()
                    .setMessage("Deleted static bucket")
                    .addKeyValue("action", "delete_static_bucket_success")
                    .addKeyValue("app_name", app.getAppName())
                    .log();
            }
        }

        appService.deleteAppFromDb(appId);
        log.atInfo()
            .setMessage("Deleted application record")
            .addKeyValue("action", "delete_app_db_record_success")
            .addKeyValue("app_id", appId)
            .log();
        return app;
    }

    @Transactional
    public AppProvisionResult provisionNewApp(
        App app,
        List<EnvVar> envVars,
        String repoUrl,
        String branch
    ) {
        log.atInfo()
            .setMessage("Starting application provisioning")
            .addKeyValue("action", "provision_app")
            .addKeyValue("app_name", app.getAppName())
            .addKeyValue("repo_url", repoUrl)
            .addKeyValue("branch", branch)
            .log();

        try {
            // WebClient throws on error, need to catch and handle manually
            var verifyResponse = gitHubService.verify(
                CorrelationIdContext.getOrCreate(),
                new VerifyRequest(app.getRepoUrl(), app.getBranch())
            );

            var successBody = verifyResponse.getBody();

            log.atInfo()
                .setMessage("GitHub verification succeeded")
                .addKeyValue("action", "provision_app_github_verify_success")
                .addKeyValue("app_name", app.getAppName())
                .addKeyValue("commit_sha", successBody.commitSha())
                .log();

            var newApp = appService.createApp(app, envVars);
            log.atInfo()
                .setMessage("Created application record")
                .addKeyValue("action", "provision_app_db_record_created")
                .addKeyValue("app_id", newApp.getId())
                .addKeyValue("app_name", newApp.getAppName())
                .log();

            var deployment = deploymentOrchestrator.startDeployment(
                newApp,
                TriggerType.INITIAL,
                successBody.commitSha(),
                successBody.commitMessage(),
                successBody.authorName(),
                successBody.authorAvatarUrl()
            );

            log.atInfo()
                .setMessage("Provisioned application")
                .addKeyValue("action", "provision_app_success")
                .addKeyValue("app_id", newApp.getId())
                .addKeyValue("deployment_id", deployment.getId())
                .log();
            return new AppProvisionResult(app, deployment);
        } catch (WebClientResponseException e) {
            if (e.getStatusCode().is4xxClientError()) {
                var errorBody = e.getResponseBodyAs(VerifyResponse.class);

                log.atWarn()
                    .setMessage("GitHub verification failed")
                    .addKeyValue("action", "provision_app_github_verify_failed")
                    .addKeyValue("app_name", app.getAppName())
                    .addKeyValue("error", errorBody.error())
                    .log();
                throw new GitHubValidationException(errorBody.error());
            }

            throw e;
        }
    }
}
