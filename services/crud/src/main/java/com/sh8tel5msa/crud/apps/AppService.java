package com.sh8tel5msa.crud.apps;

import com.sh8tel5msa.crud.apps.deployments.BuildStatus;
import com.sh8tel5msa.crud.apps.deployments.Deployment;
import com.sh8tel5msa.crud.apps.deployments.DeploymentRepository;
import com.sh8tel5msa.crud.apps.deployments.TriggerType;
import com.sh8tel5msa.crud.apps.envvars.EnvVar;
import com.sh8tel5msa.crud.apps.pipeline.DeployStatus;
import com.sh8tel5msa.crud.common.auth.UserContext;
import com.sh8tel5msa.crud.common.errors.ResourceAlreadyExistsException;
import com.sh8tel5msa.crud.common.errors.ResourceNotFoundException;
import com.sh8tel5msa.crud.users.User;
import com.sh8tel5msa.crud.users.UserRepository;

import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AppService {

    private final AppRepository appRepository;
    private final DeploymentRepository deploymentRepository;
    private final UserRepository userRepository;
    private final UserContext userContext;

    @Transactional
    public App createApp(App app, List<EnvVar> envVars) {
        String username = userContext.getUsername();
        User user = userRepository
            .findByUsername(username)
            .orElseGet(() -> {
                var u = new User();
                u.setUsername(username);
                return userRepository.save(u);
            });

        if (appRepository.existsByAppName(app.getAppName())) {
            throw new ResourceAlreadyExistsException(App.class);
        }

        app.setUser(user);
        envVars.forEach(app::addEnvVar);

        return appRepository.save(app);
    }

    /** NOTE: Does not check if the user owns the deployment */
    @Transactional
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
        appRef.setCurrentJobName(jobName);
        appRef.setCurrentSha(commitSha);

        deployment.setCommitSha(commitSha);
        deployment.setJobName(jobName);
        deployment.setImageTag(imageTag);
        deployment.setTriggeredBy(triggerType);
        deployment.setStatus(buildStatus);
        deployment.setApp(appRef);

        appRepository.save(appRef);
        return deploymentRepository.save(deployment);
    }

    public List<App> getAppsForUser() {
        // Assume authenticated + authorized
        return appRepository.findAllByUser_Username(userContext.getUsername());
    }

    @Transactional
    public void updateDeploymentStatus(
        String jobName,
        DeployStatus status,
        String commitSha,
        String imageTag
    ) {
        var deployment = deploymentRepository
            .findByJobName(jobName)
            .orElseThrow(() ->
                new ResourceNotFoundException(Deployment.class, jobName)
            );
        var app = deployment.getApp();

        switch (status) {
            case DeployStatus.Running(String url) -> {
                app.setStatus(AppStatus.RUNNING);
                app.setUrl(url);
                app.setCurrentSha(commitSha);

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

    public App getApp(Integer appId) {
        return appRepository
            .findByIdAndUser_Username(appId, userContext.getUsername())
            .orElseThrow(() -> new ResourceNotFoundException(App.class, appId));
    }

    public App getApp(String repoUrl, String branch) {
        return appRepository
            .findByRepoUrlAndBranch(repoUrl, branch)
            .orElseThrow(() ->
                new ResourceNotFoundException(App.class, repoUrl)
            );
    }

    public Deployment getLatestDeployment(Integer appId) {
        return deploymentRepository
            .findFirstByAppIdAndAppUserUsernameOrderByCreatedAtDesc(
                appId,
                userContext.getUsername()
            )
            .orElseThrow(() ->
                new ResourceNotFoundException(Deployment.class, appId)
            );
    }

    public Set<EnvVar> getEnvVarsForApp(Integer appId) {
        return appRepository
            .findByIdAndUser_Username(appId, userContext.getUsername())
            .map(App::getEnvVars)
            .orElseThrow(() -> new ResourceNotFoundException(App.class, appId));
    }

    public void addEnvVar(Integer appId, EnvVar envVar) {
        var app = appRepository
            .findByIdAndUser_Username(appId, userContext.getUsername())
            .orElseThrow(() -> new ResourceNotFoundException(App.class, appId));

        app.addEnvVar(envVar);
        appRepository.save(app);
    }

    public void deleteEnvVar(Integer appId, String key) {
        var app = appRepository
            .findByIdAndUser_Username(appId, userContext.getUsername())
            .orElseThrow(() -> new ResourceNotFoundException(App.class, appId));

        app.deleteEnvVar(key);
        appRepository.save(app);
    }

    public List<Deployment> getAppDeployments(Integer appId) {
        return deploymentRepository.findAllByAppIdAndAppUserUsername(
            appId,
            userContext.getUsername()
        );
    }

    public boolean deleteApp(Integer appId) {
        if (!appRepository.existsById(appId)) {
            throw new ResourceNotFoundException(App.class, appId);
        }
        appRepository.deleteById(appId);
        return true;
    }


    
}
