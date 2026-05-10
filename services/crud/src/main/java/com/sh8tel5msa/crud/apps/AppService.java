package com.sh8tel5msa.crud.apps;

import com.sh8tel5msa.crud.apps.deployments.BuildStatus;
import com.sh8tel5msa.crud.apps.deployments.Deployment;
import com.sh8tel5msa.crud.apps.deployments.DeploymentRepository;
import com.sh8tel5msa.crud.apps.deployments.TriggerType;
import com.sh8tel5msa.crud.apps.pipeline.DeployStatus;
import com.sh8tel5msa.crud.common.errors.ResourceAlreadyExistsException;
import com.sh8tel5msa.crud.common.errors.ResourceNotFoundException;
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
            throw new ResourceAlreadyExistsException(App.class);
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
        Integer appId,
        String commitSha,
        String jobName,
        String imageTag,
        BuildStatus buildStatus,
        TriggerType triggerType
    ) {
        var deployment = new Deployment();
        var appRef = appRepository.getReferenceById(appId);

        deployment.setCommitSha(commitSha);
        deployment.setJobName(jobName);
        deployment.setImageTag(imageTag);
        deployment.setTriggeredBy(triggerType);
        deployment.setStatus(buildStatus);
        deployment.setApp(appRef);

        return deploymentRepository.save(deployment);
    }

    public List<App> getAppsForUser(String username) {
        // Assume authenticated + authorized
        return appRepository.findAllByUser_Username(username);
    }

    @Transactional
    public void updateDeploymentStatus(
        String jobName,
        DeployStatus status,
        String imageTag
    ) {
        // TODO: Add better errors
        var deployment = deploymentRepository
            .findByJobName(jobName)
            .orElseThrow();
        var app = deployment.getApp();

        switch (status) {
            case DeployStatus.Running(String url) -> {
                app.setStatus(AppStatus.RUNNING);
                app.setUrl(url);
                app.setCurrentImage(imageTag);

                deployment.setStatus(BuildStatus.SUCCESS);
                deployment.setImageTag(imageTag);
            }
            case DeployStatus.Failed(String reason) -> {
                System.out.println(reason);

                deployment.setStatus(BuildStatus.FAILED);
                app.setStatus(AppStatus.FAILED);
            }
            default -> {
                System.out.println("UNEXPECTED CASE");
            }
        }

        deploymentRepository.save(deployment);
    }

    public App getApp(Integer appId, String username) {
        return appRepository
            .findByIdAndUser_Username(appId, username)
            .orElseThrow(() -> new ResourceNotFoundException(App.class, appId));
    }

    /** NOTE: Does not check if the user owns the deployment */
    public Deployment getLatestDeployment(Integer appId) {
        return deploymentRepository
            .findFirstByAppIdOrderByCreatedAtDesc(appId)
            .orElseThrow(() ->
                new ResourceNotFoundException(Deployment.class, appId)
            );
    }
}
