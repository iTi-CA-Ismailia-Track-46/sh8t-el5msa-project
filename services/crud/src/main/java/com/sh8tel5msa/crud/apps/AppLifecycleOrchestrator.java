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

        switch (app.getAppType()) {
            case SERVER -> {
                try {
                    kubeService.deleteAppFromCluster("apps", app.getAppName());
                } catch (ResourceNotFoundException e) {
                    log.warn(
                        "app_delete_kube_resources_not_found appName={} error={}",
                        app.getAppName(),
                        e.getMessage()
                    );
                }
            }
            case STATIC -> {
                storageService.deleteBucket(app.getAppName());
            }
        }

        appService.deleteAppFromDb(appId);
        return app;
    }

    @Transactional
    public ProvisionResult provisionNewApp(
        App app,
        List<EnvVar> envVars,
        String repoUrl,
        String branch
    ) {
        var verifyResponse = gitHubService.verify(
            CorrelationIdContext.getOrCreate(),
            new VerifyRequest(app.getRepoUrl(), app.getBranch())
        );

        if (!verifyResponse.success()) {
            throw new GitHubValidationException(verifyResponse.error());
        }

        var newApp = appService.createApp(app, envVars);

        var deployment = deploymentOrchestrator.startDeployment(
            newApp,
            TriggerType.INITIAL,
            verifyResponse.commitSha()
        );

        return new ProvisionResult(app, deployment);
    }
}
