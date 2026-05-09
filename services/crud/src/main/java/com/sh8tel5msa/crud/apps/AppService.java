package com.sh8tel5msa.crud.apps;

import com.sh8tel5msa.crud.apps.deployments.BuildStatus;
import com.sh8tel5msa.crud.apps.deployments.Deployment;
import com.sh8tel5msa.crud.apps.deployments.DeploymentRepository;
import com.sh8tel5msa.crud.apps.deployments.TriggerType;
import com.sh8tel5msa.crud.common.errors.ResourceAlreadyExists;
import com.sh8tel5msa.crud.users.User;
import com.sh8tel5msa.crud.users.UserRepository;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AppService {

    private final AppRepository appRepository;
    private final DeploymentRepository deploymentRepository;
    private final UserRepository userRepository;

    @Transactional
    public App createApp(
        String username,
        String appName,
        String repoUrl,
        String branch,
        Integer port,
        AppType appType
    ) {
        // check if already exists
        // save

        User user = userRepository
            .findByUsername(username)
            .orElseGet(() -> {
                var u = new User();
                u.setUsername(username);
                return userRepository.save(u);
            });

        if (appRepository.existsByAppName(appName)) {
            throw new ResourceAlreadyExists(App.class);
        }

        var app = new App();

        app.setAppName(appName);
        app.setRepoUrl(repoUrl);
        app.setBranch(branch);
        app.setPort(port);
        app.setAppType(appType);
        app.setUser(user);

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

    public List<App> getAppsForUser(String username) {
        // Assume authenticated + authorized
        return appRepository.findAllByUser_Username(username);
    }

    @Transactional
    public void updateDeploymentStatus(
        String jobName,
        BuildStatus status,
        String imageTag,
        String appUrl
    ) {
        // TODO: Add better errors
        var deployment = deploymentRepository
            .findByJobName(jobName)
            .orElseThrow();

        deployment.setStatus(status);
        deployment.setImageTag(imageTag);

        var app = deployment.getApp();

        if (status == BuildStatus.SUCCESS) {
            app.setStatus(AppStatus.RUNNING);
            app.setUrl(appUrl);
            app.setCurrentImage(imageTag);
        } else {
            app.setStatus(AppStatus.FAILED);
        }

        deploymentRepository.save(deployment);
    }
}
