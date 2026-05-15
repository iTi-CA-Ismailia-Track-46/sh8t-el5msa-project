package com.sh8tel5msa.crud.apps;

import com.sh8tel5msa.crud.apps.deployments.BuildStatus;
import com.sh8tel5msa.crud.apps.deployments.Deployment;
import com.sh8tel5msa.crud.apps.deployments.TriggerType;
import com.sh8tel5msa.crud.apps.github.GitHubService;
import com.sh8tel5msa.crud.apps.github.VerifyRequest;
import com.sh8tel5msa.crud.apps.pipeline.AppConfig;
import com.sh8tel5msa.crud.apps.pipeline.AppConfig.ServerConfig;
import com.sh8tel5msa.crud.apps.pipeline.AppConfig.StaticConfig;
import com.sh8tel5msa.crud.apps.pipeline.DeployRequest;
import com.sh8tel5msa.crud.apps.pipeline.DeployStatus;
import com.sh8tel5msa.crud.apps.pipeline.PipelineService;
import com.sh8tel5msa.crud.common.errors.GitHubValidationException;
import com.sh8tel5msa.crud.common.logging.CorrelationIdContext;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@Slf4j
@RestController
@RequestMapping("/apps")
@RequiredArgsConstructor
public class AppController {

    private final AppService appService;
    private final PipelineService pipelineService;
    private final GitHubService gitHubService;
    private final AppMapper appMapper;
    private final KubeService kubeService;

    @PostMapping
    @ResponseStatus(code = HttpStatus.CREATED)
    public ResponseEntity<AppCreatedDto> createApp(
        @RequestBody @Valid CreateAppDto req
    ) {
        log.info(
            "app_create_requested repoUrl={} branch={} appName={} appType={}, appConfig={}",
            req.repoUrl(),
            req.branch(),
            req.appName(),
            req.appType(),
            req.appConfig()
        );

        var verifyResponse = gitHubService.verify(
            CorrelationIdContext.getOrCreate(),
            new VerifyRequest(req.repoUrl(), req.branch())
        );

        if (!verifyResponse.success()) {
            log.warn(
                "app_create_repo_verification_failed repoUrl={} branch={} error={}",
                req.repoUrl(),
                req.branch(),
                verifyResponse.error()
            );
            throw new GitHubValidationException(verifyResponse.error());
        }

        var app = appService.createApp(
            appMapper.fromDto(req),
            req.envVars().stream().map(appMapper::fromDto).toList()
        );

        var deployment = deployOrRedeploy(
            app,
            TriggerType.INITIAL,
            verifyResponse.commitSha()
        );
        log.info(
            "app_create_deployment_started appId={} jobName={} status={}",
            app.getId(),
            deployment.getJobName(),
            deployment.getStatus()
        );

        AppDto appDto = appMapper.toDto(app);
        DeploymentInfo deploymentInfo = new DeploymentInfo(
            deployment.getJobName(),
            deployment.getStatus()
        );
        AppCreatedDto responseBody = new AppCreatedDto(appDto, deploymentInfo);

        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
            .path("/{id}")
            .buildAndExpand(app.getId())
            .toUri();

        return ResponseEntity.created(location).body(responseBody);
    }

    @GetMapping
    public List<AppDto> getApps() {
        // check auth, get userid
        // return appdto, no up check (pod status), do in details route

        var apps = appService
            .getAppsForUser()
            .stream()
            .map(appMapper::toDto)
            .toList();
        log.info("apps_list_requested count={}", apps.size());
        return apps;
    }

    @GetMapping("/{appId}")
    public AppDetailsDto getAppDetails(@PathVariable Integer appId) {
        log.info("app_details_requested appId={}", appId);
        // Will throw if the app isn't owned by user
        var app = appService.getApp(appId);
        var deployment = appService.getLatestDeployment(appId);

        return new AppDetailsDto(
            appMapper.toDto(app),
            appMapper.toDto(deployment)
        );
    }

    @GetMapping("/{appId}/env")
    public List<EnvVarDto> getEnvVars(@PathVariable Integer appId) {
        return appService
            .getEnvVarsForApp(appId)
            .stream()
            .map(appMapper::toDto)
            .toList();
    }

    @PutMapping("/{appId}/env")
    public void setEnvVar(
        @PathVariable Integer appId,
        @RequestBody @Valid EnvVarDto envVar
    ) {
        appService.addEnvVar(appId, appMapper.fromDto(envVar));
    }

    @DeleteMapping("/{appId}/env/{key}")
    @ResponseStatus(code = HttpStatus.NO_CONTENT)
    public void deleteEnvVar(
        @PathVariable Integer appId,
        @PathVariable String key
    ) {
        appService.deleteEnvVar(appId, key);
    }

    @GetMapping("/{appId}/deployments")
    public List<DeploymentDto> getAppDeployments(@PathVariable Integer appId) {
        return appService
            .getAppDeployments(appId)
            .stream()
            .map(appMapper::toDto)
            .toList();
    }

    @GetMapping("/{appId}/deployments/latest")
    public DeploymentDto getLatestDeployment(@PathVariable Integer appId) {
        return appMapper.toDto(appService.getLatestDeployment(appId));
    }

    @PostMapping("{appId}/redeploy")
    @ResponseStatus(code = HttpStatus.CREATED)
    public ResponseEntity<DeploymentDto> redeployApp(
        @PathVariable Integer appId
    ) {
        log.info("app_redeploy_requested appId={}", appId);
        var app = appService.getApp(appId);
        var deployment = deployOrRedeploy(
            app,
            TriggerType.MANUAL,
            app.getCurrentSha()
        );
        log.info(
            "app_redeploy_started appId={} jobName={} status={}",
            appId,
            deployment.getJobName(),
            deployment.getStatus()
        );

        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
            .path("/{id}/deployments/latest")
            .buildAndExpand(app.getId())
            .toUri();

        return ResponseEntity.created(location).body(
            appMapper.toDto(deployment)
        );
    }

    // TODO: Refactor
    private Deployment deployOrRedeploy(
        App app,
        TriggerType triggerType,
        String commitSha
    ) {
        log.info(
            "pipeline_deploy_requested appId={} appName={} trigger={} reference={}",
            app.getId(),
            app.getAppName(),
            triggerType,
            commitSha
        );

        AppConfig config = switch (app.getAppType()) {
            case SERVER -> new ServerConfig(app.getPort());
            case STATIC -> new StaticConfig(
                app.getBuildCommand(),
                app.getOutDir()
            );
        };

        System.out.println(config);

        var deployRequest = new DeployRequest(
            app.getRepoUrl(),
            app.getBranch(),
            commitSha,
            app.getAppName(),
            app.getEnvVars().stream().map(appMapper::toDto).toList(),
            // app.getAppType(),
            config
        );

        var resp = pipelineService.deploy(
            CorrelationIdContext.getOrCreate(),
            deployRequest
        );
        log.info(
            "pipeline_deploy_accepted appId={} jobName={} statusType={}",
            app.getId(),
            resp.jobName(),
            resp.status().getClass().getSimpleName()
        );

        var initialStatus =
            resp.status() instanceof DeployStatus.Building
                ? BuildStatus.BUILDING
                : BuildStatus.FAILED;

        return appService.createDeployment(
            app.getId(),
            commitSha,
            resp.jobName(),
            null,
            initialStatus,
            triggerType
        );
    }

    @DeleteMapping("/{appId}")
    public ResponseEntity<Void> deleteApp(@PathVariable Integer appId) {
        log.info("app_delete_requested appId={}", appId);
        App app = appService.deleteApp(appId);
        kubeService.deleteAppFromCluster("apps", app.getAppName());
        log.info(
            "app_delete_completed appId={} appName={}",
            appId,
            app.getAppName()
        );
        return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
    }
}
