package com.sh8tel5msa.crud.apps;

import com.sh8tel5msa.crud.apps.deployments.BuildStatus;
import com.sh8tel5msa.crud.apps.deployments.TriggerType;
import com.sh8tel5msa.crud.apps.pipeline.DeployRequest;
import com.sh8tel5msa.crud.apps.pipeline.DeployStatus;
import com.sh8tel5msa.crud.apps.pipeline.PipelineService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

// NOTE: Should be hidden behind a proxy or adding some shared secret later
@RestController
@RequestMapping("/internal/apps")
@RequiredArgsConstructor
public class InternalAppController {

    private final AppService appService;
    private final PipelineService pipelineService;
    private final AppMapper appMapper;

    @PutMapping("/deployments/status")
    public void updateDeploymentStatus(
        @RequestBody @Valid UpdateDeploymentStatusDto request
    ) {
        // TODO: Workaround, fix later
        var tag = request.imageTag();

        if (tag == null) {
            appService.updateDeploymentStatus(
                request.jobName(),
                request.status(),
                null,
                request.imageTag()
            );
        } else {
            var parts = tag.split(":");
            appService.updateDeploymentStatus(
                request.jobName(),
                request.status(),
                parts[parts.length - 1],
                request.imageTag()
            );
        }
    }

    @PostMapping("/deploy")
    public DeploymentDto deploy(@RequestBody InternalDeployRequestDto request) {
        var app = appService.getApp(request.repoUrl(), request.branch());
        var deployRequest = new DeployRequest(
            app.getRepoUrl(),
            app.getBranch(),
            request.commitSha(),
            app.getAppName(),
            app.getPort(),
            app.getAppType(),
            app.getEnvVars().stream().map(appMapper::toDto).toList()
        );

        var resp = pipelineService.deploy(deployRequest);

        var initialStatus =
            resp.status() instanceof DeployStatus.Building
                ? BuildStatus.BUILDING
                : BuildStatus.FAILED;

        return appMapper.toDto(
            appService.createDeployment(
                app.getId(),
                request.commitSha(),
                resp.jobName(),
                null,
                initialStatus,
                TriggerType.PUSH
            )
        );
    }
}
