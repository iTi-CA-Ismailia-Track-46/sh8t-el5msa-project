package com.sh8tel5msa.crud.apps.deployments;

import static net.logstash.logback.argument.StructuredArguments.kv;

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
        TriggerType triggerType
    ) {
        log.info(
            "Persisting deployment",
            kv("action", "deployment_persist_requested"),
            kv("app_id", appId),
            kv("job_name", jobName),
            kv("trigger_type", triggerType),
            kv("build_status", buildStatus)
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
        deployment.setEnvSnapshot(envSnapshot);

        appRepository.save(appRef);
        var savedDeployment = deploymentRepository.save(deployment);
        log.info(
            "Persisted deployment",
            kv("action", "deployment_persist_completed"),
            kv("deployment_id", savedDeployment.getId()),
            kv("app_id", appId),
            kv("job_name", savedDeployment.getJobName()),
            kv("status", savedDeployment.getStatus())
        );
        return savedDeployment;
    }

    @Transactional
    public void updateDeploymentStatus(
        String jobName,
        DeployStatus status,
        String commitSha,
        String imageTag
    ) {
        log.info(
            "Updating deployment status",
            kv("action", "deployment_status_update_requested"),
            kv("job_name", jobName),
            kv("status_type", status.getClass().getSimpleName()),
            kv("has_image_tag", imageTag != null)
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
                    "Deployment failed",
                    kv("action", "deployment_status_failed"),
                    kv("job_name", jobName),
                    kv("reason", reason)
                );
            }
            default -> {
                log.warn(
                    "Unexpected deployment status",
                    kv("action", "deployment_status_unexpected"),
                    kv("job_name", jobName),
                    kv("status_type", status.getClass().getSimpleName())
                );
            }
        }

        deploymentRepository.save(deployment);
        log.info(
            "Updated deployment status",
            kv("action", "deployment_status_update_completed"),
            kv("job_name", jobName),
            kv("deployment_status", deployment.getStatus()),
            kv("app_status", app.getStatus())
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
}
