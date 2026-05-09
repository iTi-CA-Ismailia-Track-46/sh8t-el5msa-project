package com.sh8tel5msa.crud.apps;

import com.sh8tel5msa.crud.apps.deployments.BuildStatus;
import com.sh8tel5msa.crud.apps.deployments.Deployment;
import com.sh8tel5msa.crud.apps.deployments.DeploymentRepository;
import com.sh8tel5msa.crud.apps.deployments.TriggerType;
import com.sh8tel5msa.crud.common.errors.ResourceAlreadyExists;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AppService {

    private final AppRepository appRepository;
    private final DeploymentRepository deploymentRepository;

    public App createApp(
        String appName,
        String repoUrl,
        String branch,
        Integer port,
        AppType appType
    ) {
        // check if already exists
        // save

        if (appRepository.existsByAppName(appName)) {
            throw new ResourceAlreadyExists(App.class);
        }

        var app = new App();

        app.setAppName(appName);
        app.setRepoUrl(repoUrl);
        app.setBranch(branch);
        app.setPort(port);
        app.setAppType(appType);

        // TODO: Set user

        return appRepository.save(app);
    }

    public Deployment createDeployment(
        String commitSha,
        String jobName,
        String imageTag,
        BuildStatus buildStatus,
        TriggerType triggerType
    ) {
        var deployment = new Deployment();
        deployment.setCommitSha(commitSha);
        deployment.setJobName(jobName);
        deployment.setImageTag(imageTag);
        deployment.setTriggeredBy(triggerType);
        deployment.setStatus(buildStatus);

        return deploymentRepository.save(deployment);
    }

    public List<App> getAppsForUser(Integer userId) {
        // Assume authenticated + authorized
        return appRepository.findAllByUserId(userId);
    }
}
