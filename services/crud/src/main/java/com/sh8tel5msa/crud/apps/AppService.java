package com.sh8tel5msa.crud.apps;

import com.sh8tel5msa.crud.apps.deployments.BuildStatus;
import com.sh8tel5msa.crud.apps.deployments.Deployment;
import com.sh8tel5msa.crud.apps.deployments.DeploymentRepository;
import com.sh8tel5msa.crud.apps.deployments.TriggerType;
import com.sh8tel5msa.crud.apps.envvars.EnvVar;
import com.sh8tel5msa.crud.common.auth.UserContext;
import com.sh8tel5msa.crud.common.errors.ResourceAlreadyExistsException;
import com.sh8tel5msa.crud.common.errors.ResourceNotFoundException;
import com.sh8tel5msa.crud.users.User;
import com.sh8tel5msa.crud.users.UserService;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class AppService {

    private final AppRepository appRepository;
    private final DeploymentRepository deploymentRepository;
    private final UserService userService;
    private final UserContext userContext;

    @Transactional
    public App createApp(App app, List<EnvVar> envVars) {
        String username = userContext.getUsername();
        log.info(
            "app_persist_requested username={} appName={} repoUrl={} branch={} envVarCount={}",
            username,
            app.getAppName(),
            app.getRepoUrl(),
            app.getBranch(),
            envVars.size()
        );

        User user = userService.getOrCreate(username);

        if (appRepository.existsByAppName(app.getAppName())) {
            throw new ResourceAlreadyExistsException(App.class);
        }

        app.setUser(user);
        envVars.forEach(app::addEnvVar);

        var savedApp = appRepository.save(app);
        log.info(
            "app_persist_completed appId={} username={} appName={}",
            savedApp.getId(),
            username,
            savedApp.getAppName()
        );
        return savedApp;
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
        log.info(
            "deployment_persist_requested appId={} jobName={} triggerType={} buildStatus={}",
            appId,
            jobName,
            triggerType,
            buildStatus
        );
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
        var savedDeployment = deploymentRepository.save(deployment);
        log.info(
            "deployment_persist_completed deploymentId={} appId={} jobName={} status={}",
            savedDeployment.getId(),
            appId,
            savedDeployment.getJobName(),
            savedDeployment.getStatus()
        );
        return savedDeployment;
    }

    public List<App> getAppsForUser() {
        // Assume authenticated + authorized
        return appRepository.findAllByUser_Username(userContext.getUsername());
    }

    /** Gets the associated application with this user and appId */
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

    public void deleteAppFromDb(Integer appId) {
        appRepository.deleteById(appId);
    }
}
