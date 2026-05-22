package com.sh8tel5msa.crud.apps.deployments;

import com.sh8tel5msa.crud.apps.AppRepository;
import com.sh8tel5msa.crud.apps.AppStatus;
import com.sh8tel5msa.crud.common.auth.UserContext;
import com.sh8tel5msa.crud.common.errors.ResourceNotFoundException;
import com.sh8tel5msa.crud.common.pipeline.DeployStatus;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class DeploymentService {

    private final AppRepository appRepository;
    private final DeploymentRepository deploymentRepository;
    private final UserContext userContext;

    /** NOTE: Does not check if the user owns the deployment */
    @Transactional
    public Deployment createDeployment(
        Integer appId,
        String commitSha,
        String jobName,
        String imageTag,
        BuildStatus buildStatus,
        String envSnapshot,
        TriggerType triggerType,
        String commitMessage,
        String authorName,
        String authorAvatarUrl
    ) {
        log.atInfo()
            .setMessage("Persisting deployment")
            .addKeyValue("action", "deployment_persist_requested")
            .addKeyValue("app_id", appId)
            .addKeyValue("job_name", jobName)
            .addKeyValue("trigger_type", triggerType)
            .addKeyValue("build_status", buildStatus)
            .log();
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
        deployment.setEnvSnapshot(envSnapshot);
        deployment.setCommitMessage(commitMessage);
        deployment.setAuthorName(authorName);
        deployment.setAuthorAvatarUrl(authorAvatarUrl);

        appRepository.save(appRef);
        var savedDeployment = deploymentRepository.save(deployment);
        log.atInfo()
            .setMessage("Persisted deployment")
            .addKeyValue("action", "deployment_persist_completed")
            .addKeyValue("deployment_id", savedDeployment.getId())
            .addKeyValue("app_id", appId)
            .addKeyValue("job_name", savedDeployment.getJobName())
            .addKeyValue("status", savedDeployment.getStatus())
            .log();
        return savedDeployment;
    }

    @Transactional
    public void updateDeploymentStatus(
        String jobName,
        DeployStatus status,
        String commitSha,
        String imageTag
    ) {
        log.atInfo()
            .setMessage("Updating deployment status")
            .addKeyValue("action", "deployment_status_update_requested")
            .addKeyValue("job_name", jobName)
            .addKeyValue("status_type", status.getClass().getSimpleName())
            .addKeyValue("has_image_tag", imageTag != null)
            .log();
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
                log.atWarn()
                    .setMessage("Deployment failed")
                    .addKeyValue("action", "deployment_status_failed")
                    .addKeyValue("job_name", jobName)
                    .addKeyValue("reason", reason)
                    .log();
            }
            default -> {
                log.atWarn()
                    .setMessage("Unexpected deployment status")
                    .addKeyValue("action", "deployment_status_unexpected")
                    .addKeyValue("job_name", jobName)
                    .addKeyValue(
                        "status_type",
                        status.getClass().getSimpleName()
                    )
                    .log();
            }
        }

        deploymentRepository.save(deployment);
        log.atInfo()
            .setMessage("Updated deployment status")
            .addKeyValue("action", "deployment_status_update_completed")
            .addKeyValue("job_name", jobName)
            .addKeyValue("deployment_status", deployment.getStatus())
            .addKeyValue("app_status", app.getStatus())
            .log();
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

    public Deployment rollbackDeployment(Integer deploymentId , Integer appId) {
            Deployment targetDeployment = getDeployment(appId, deploymentId); 
            return createDeployment(
                appId,
                targetDeployment.getCommitSha(),
                null,
                targetDeployment.getImageTag(),
                BuildStatus.SUCCESS,
                targetDeployment.getEnvSnapshot(),
                TriggerType.ROLLBACK
            );
    }
}
