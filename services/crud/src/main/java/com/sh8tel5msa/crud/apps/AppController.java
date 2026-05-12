package com.sh8tel5msa.crud.apps;

import com.sh8tel5msa.crud.apps.deployments.BuildStatus;
import com.sh8tel5msa.crud.apps.deployments.Deployment;
import com.sh8tel5msa.crud.apps.deployments.TriggerType;
import com.sh8tel5msa.crud.apps.github.GitHubService;
import com.sh8tel5msa.crud.apps.github.VerifyRequest;
import com.sh8tel5msa.crud.apps.pipeline.DeployRequest;
import com.sh8tel5msa.crud.apps.pipeline.DeployStatus;
import com.sh8tel5msa.crud.apps.pipeline.PipelineService;
import com.sh8tel5msa.crud.common.errors.GitHubValidationException;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import lombok.RequiredArgsConstructor;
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
        // validate
        // save app
        // contact webhook api
        // if ok store sha
        // if not return error
        // use sha to deploy by contacting pipeline api
        // store depl in db
        // return and let pipeline service cook

        // TODO: Contact webhook api when done
        // for now don't use sha

        // TODO: Decide deployment method based on AppType later

        System.out.println(req);
        var verifyResponse = gitHubService.verify(
            new VerifyRequest(req.repoUrl(), req.branch())
        );

        System.out.println("test");

        if (!verifyResponse.success()) {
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

        return appService
            .getAppsForUser()
            .stream()
            .map(appMapper::toDto)
            .toList();
    }

    @GetMapping("/{appId}")
    public AppDetailsDto getAppDetails(@PathVariable Integer appId) {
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
        var app = appService.getApp(appId);
        var deployment = deployOrRedeploy(
            app,
            TriggerType.MANUAL,
            app.getCurrentSha()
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
        var deployRequest = new DeployRequest(
            app.getRepoUrl(),
            app.getBranch(),
            commitSha,
            app.getAppName(),
            app.getPort(),
            app.getEnvVars().stream().map(appMapper::toDto).toList()
        );

        var resp = pipelineService.deploy(deployRequest);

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
        App app = appService.deleteApp(appId);
        kubeService.deleteAppFromCluster("apps", app.getAppName());
        return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
    }
}
