package com.sh8tel5msa.crud.apps;

import com.sh8tel5msa.crud.apps.deployments.BuildStatus;
import com.sh8tel5msa.crud.apps.deployments.Deployment;
import com.sh8tel5msa.crud.apps.deployments.DeploymentRepository;
import com.sh8tel5msa.crud.apps.deployments.TriggerType;
import com.sh8tel5msa.crud.apps.envvars.EnvVar;
import com.sh8tel5msa.crud.common.auth.UserContext;
import com.sh8tel5msa.crud.common.errors.ResourceAlreadyExistsException;
import com.sh8tel5msa.crud.common.errors.ResourceNotFoundException;
import com.sh8tel5msa.crud.common.kube.KubeService;
import com.sh8tel5msa.crud.common.loki.LokiService;
import com.sh8tel5msa.crud.common.pipeline.DeployStatus;
import com.sh8tel5msa.crud.common.storage.StorageService;
import com.sh8tel5msa.crud.users.User;
import com.sh8tel5msa.crud.users.UserRepository;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@Slf4j
@Service
@RequiredArgsConstructor
public class AppService {

    private final AppRepository appRepository;
    private final DeploymentRepository deploymentRepository;
    private final UserRepository userRepository;
    private final UserContext userContext;
    private final KubeService kubeService;
    private final StorageService storageService;
    private final LokiService lokiService;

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
        User user = userRepository.findByUsername(username).orElseGet(() -> {
            var u = new User();
            u.setUsername(username);
            return userRepository.save(u);
        });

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

    @Transactional
    public void updateDeploymentStatus(
        String jobName,
        DeployStatus status,
        String commitSha,
        String imageTag
    ) {
        log.info(
            "deployment_status_update_requested jobName={} statusType={} hasImageTag={}",
            jobName,
            status.getClass().getSimpleName(),
            imageTag != null
        );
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
                deployment.setStatus(BuildStatus.FAILED);
                app.setStatus(AppStatus.FAILED);
                log.warn(
                    "deployment_status_failed jobName={} reason={}",
                    jobName,
                    reason
                );
            }
            default -> {
                log.warn(
                    "deployment_status_unexpected jobName={} statusType={}",
                    jobName,
                    status.getClass().getSimpleName()
                );
            }
        }

        deploymentRepository.save(deployment);
        log.info(
            "deployment_status_update_completed jobName={} deploymentStatus={} appStatus={}",
            jobName,
            deployment.getStatus(),
            app.getStatus()
        );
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

    public Deployment getDeployment(Integer appId, Integer deploymentId) {
        return deploymentRepository
            .findByIdAndAppIdAndAppUserUsername(
                deploymentId,
                appId,
                userContext.getUsername()
            )
            .orElseThrow(() ->
                new ResourceNotFoundException(Deployment.class, deploymentId)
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

    public Page<Deployment> getAppDeployments(
        Integer appId,
        Pageable pageable
    ) {
        return deploymentRepository.findAllByAppIdAndAppUserUsername(
            appId,
            userContext.getUsername(),
            pageable
        );
    }

    @Transactional
    public App deleteApp(Integer appId) {
        App app = appRepository
            .findByIdAndUser_Username(appId, userContext.getUsername())
            .orElseThrow(() -> new ResourceNotFoundException(App.class, appId));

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

        appRepository.delete(app);
        return app;
    }

    @Async
    public void streamAppLogs(
        String appName,
        String namespace,
        Integer tail,
        SseEmitter emitter
    ) {
        try (
            InputStream stream = kubeService.streamPodLogs(
                namespace,
                appName,
                tail
            )
        ) {
            BufferedReader reader = new BufferedReader(
                new InputStreamReader(stream, StandardCharsets.UTF_8)
            );

            String line;

            while ((line = reader.readLine()) != null) {
                try {
                    emitter.send(
                        SseEmitter.event()
                            .name(appName + "-log")
                            .data(line)
                    );
                } catch (IllegalStateException e) {
                    // Client disconnected / connection timed out
                    break;
                }
            }

            emitter.complete();
        } catch (Exception e) {
            emitter.completeWithError(e);
        }
    }

    public List<String> getDeploymentLogs(Deployment deployment) {
        var res = lokiService.getBuildLogs(deployment.getJobName());

        return res
            .data()
            .result()
            .getFirst()
            .values()
            .stream()
            .map(t -> t.getLast().trim())
            .toList();
    }
}
