package com.sh8tel5msa.crud.apps;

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
            "action=delete_app_resources app_id={} app_name={} app_type={}",
            appId,
            app.getAppName(),
            app.getAppType()
        );

        switch (app.getAppType()) {
            case SERVER -> {
                try {
                    kubeService.deleteAppFromCluster("apps", app.getAppName());
                    log.info(
                        "action=delete_kube_resources_success app_name={}",
                        app.getAppName()
                    );
                } catch (ResourceNotFoundException e) {
                    log.warn(
                        "action=delete_kube_resources_not_found app_name={} error={}",
                        app.getAppName(),
                        e.getMessage()
                    );
                }
            }
            case STATIC -> {
                storageService.deleteBucket(app.getAppName());
                log.info(
                    "action=delete_static_bucket_success app_name={}",
                    app.getAppName()
                );
            }
        }

        appService.deleteAppFromDb(appId);
        log.info("action=delete_app_db_record_success app_id={}", appId);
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
            "action=provision_app app_name={} repo_url={} branch={}",
            app.getAppName(),
            repoUrl,
            branch
        );

        var verifyResponse = gitHubService.verify(
            CorrelationIdContext.getOrCreate(),
            new VerifyRequest(app.getRepoUrl(), app.getBranch())
        );

        if (!verifyResponse.success()) {
            log.warn(
                "action=provision_app_github_verify_failed app_name={} error={}",
                app.getAppName(),
                verifyResponse.error()
            );
            throw new GitHubValidationException(verifyResponse.error());
        }
        log.info(
            "action=provision_app_github_verify_success app_name={} commit_sha={}",
            app.getAppName(),
            verifyResponse.commitSha()
        );

        var newApp = appService.createApp(app, envVars);
        log.info(
            "action=provision_app_db_record_created app_id={} app_name={}",
            newApp.getId(),
            newApp.getAppName()
        );

        var deployment = deploymentOrchestrator.startDeployment(
            newApp,
            TriggerType.INITIAL,
            verifyResponse.commitSha()
        );

        log.info(
            "action=provision_app_success app_id={} deployment_id={}",
            newApp.getId(),
            deployment.getId()
        );
        return new AppProvisionResult(app, deployment);
    }
}
