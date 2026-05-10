package com.sh8tel5msa.crud.apps;

import com.sh8tel5msa.crud.apps.deployments.BuildStatus;
import com.sh8tel5msa.crud.apps.deployments.TriggerType;
import com.sh8tel5msa.crud.apps.pipeline.DeployRequest;
import com.sh8tel5msa.crud.apps.pipeline.DeployStatus;
import com.sh8tel5msa.crud.apps.pipeline.PipelineService;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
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
    private final AppMapper appMapper;

    @PostMapping
    @ResponseStatus(code = HttpStatus.CREATED)
    public ResponseEntity<AppCreatedDto> createApp(
        @RequestBody @Valid CreateAppDto req,
        Authentication auth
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

        String username = (String) auth.getPrincipal();

        var app = appService.createApp(
            username,
            req.appName(),
            req.repoUrl(),
            req.branch(),
            req.port(),
            req.appType()
        );

        var deployRequest = new DeployRequest(
            app.getRepoUrl(),
            app.getBranch(),
            null,
            app.getAppName(),
            app.getPort(),
            req.envVars()
        );

        var resp = pipelineService.deploy(deployRequest);

        var initialStatus =
            resp.status() instanceof DeployStatus.Building
                ? BuildStatus.BUILDING
                : BuildStatus.FAILED;

        // TODO: Get sha
        appService.createDeployment(
            app.getId(),
            null,
            resp.jobName(),
            null,
            initialStatus,
            TriggerType.INITIAL
        );

        // TODO: Decide deployment method based on AppType later

        AppDto appDto = appMapper.toDto(app);
        DeploymentInfo deploymentInfo = new DeploymentInfo(
            resp.jobName(),
            initialStatus
        );
        AppCreatedDto responseBody = new AppCreatedDto(appDto, deploymentInfo);

        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
            .path("/{id}")
            .buildAndExpand(app.getId())
            .toUri();

        return ResponseEntity.created(location).body(responseBody);
    }

    @GetMapping
    public List<AppDto> getApps(Authentication auth) {
        // check auth, get userid
        // return appdto, no up check (pod status), do in details route

        String username = (String) auth.getPrincipal();

        return appService
            .getAppsForUser(username)
            .stream()
            .map(appMapper::toDto)
            .toList();
    }

    @GetMapping("/{appId}")
    public AppDetailsDto getAppDetails(
        @PathVariable Integer appId,
        Authentication auth
    ) {
        String username = (String) auth.getPrincipal();

        // Will throw if the app isn't owned by user
        var app = appService.getApp(appId, username);
        var deployment = appService.getLatestDeployment(appId);

        return new AppDetailsDto(
            appMapper.toDto(app),
            appMapper.toDto(deployment)
        );
    }

    @GetMapping("/{appId}/env")
    public List<EnvVarDto> getEnvVars(
        @PathVariable Integer appId,
        Authentication auth
    ) {
        String username = (String) auth.getPrincipal();

        return appService
            .getEnvVarsForApp(appId, username)
            .stream()
            .map(appMapper::toDto)
            .toList();
    }

    @PutMapping("/{appId}/env")
    public void setEnvVar(
        @PathVariable Integer appId,
        @RequestBody @Valid EnvVarDto envVar,
        Authentication auth
    ) {
        String username = (String) auth.getPrincipal();

        appService.addEnvVar(appId, username, appMapper.fromDto(envVar));
    }

    @DeleteMapping("/{appId}/env/{key}")
    @ResponseStatus(code = HttpStatus.NO_CONTENT)
    public void deleteEnvVar(
        @PathVariable Integer appId,
        @PathVariable String key,
        Authentication auth
    ) {
        String username = (String) auth.getPrincipal();

        appService.deleteEnvVar(appId, key, username);
    }
}
