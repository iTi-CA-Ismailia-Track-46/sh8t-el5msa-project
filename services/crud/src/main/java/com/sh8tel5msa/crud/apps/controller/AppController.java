package com.sh8tel5msa.crud.apps.controller;

import com.sh8tel5msa.crud.apps.App;
import com.sh8tel5msa.crud.apps.AppLifecycleOrchestrator;
import com.sh8tel5msa.crud.apps.AppMapper;
import com.sh8tel5msa.crud.apps.AppProvisionResult;
import com.sh8tel5msa.crud.apps.AppService;
import com.sh8tel5msa.crud.apps.deployments.DeploymentService;
import com.sh8tel5msa.crud.apps.dto.AppCreatedDto;
import com.sh8tel5msa.crud.apps.dto.AppCreatedDto.DeploymentInfo;
import com.sh8tel5msa.crud.apps.dto.AppDetailsDto;
import com.sh8tel5msa.crud.apps.dto.AppDto;
import com.sh8tel5msa.crud.apps.dto.CreateAppDto;
import com.sh8tel5msa.crud.apps.envvars.EnvVar;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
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
    private final DeploymentService deploymentService;
    private final AppLifecycleOrchestrator appLifecycleOrchestrator;
    private final AppMapper appMapper;

    @PostMapping
    @ResponseStatus(code = HttpStatus.CREATED)
    public ResponseEntity<AppCreatedDto> createApp(
        @RequestBody @Valid CreateAppDto req
    ) {
        log.atInfo()
            .setMessage("Starting app creation process")
            .addKeyValue("action", "create_app")
            .addKeyValue("repo_url", req.repoUrl())
            .addKeyValue("branch", req.branch())
            .addKeyValue("app_name", req.appName())
            .addKeyValue("app_type", req.appType())
            .log();

        App app = appMapper.fromDto(req);
        List<EnvVar> envVars = req
            .envVars()
            .stream()
            .map(appMapper::fromDto)
            .toList();

        AppProvisionResult result = appLifecycleOrchestrator.provisionNewApp(
            app,
            envVars,
            req.repoUrl(),
            req.branch()
        );

        AppCreatedDto responseBody = new AppCreatedDto(
            appMapper.toDto(result.app()),
            new DeploymentInfo(
                result.deployment().getJobName(),
                result.deployment().getStatus()
            )
        );

        log.atInfo()
            .setMessage("Successfully created application")
            .addKeyValue("action", "create_app_success")
            .addKeyValue("app_id", result.app().getId())
            .addKeyValue("app_name", result.app().getAppName())
            .addKeyValue("job_name", result.deployment().getJobName())
            .log();

        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
            .path("/{id}")
            .buildAndExpand(responseBody.app().id())
            .toUri();

        return ResponseEntity.created(location).body(responseBody);
    }

    @GetMapping
    public List<AppDto> getApps() {
        log.atDebug()
            .setMessage("Listing applications for user")
            .addKeyValue("action", "list_apps")
            .log();

        var apps = appService
            .getAppsForUser()
            .stream()
            .map(appMapper::toDto)
            .toList();

        log.atInfo()
            .setMessage("Successfully retrieved applications")
            .addKeyValue("action", "list_apps_success")
            .addKeyValue("count", apps.size())
            .log();

        return apps;
    }

    @GetMapping("/{appId}")
    public AppDetailsDto getAppDetails(@PathVariable Integer appId) {
        log.atDebug()
            .setMessage("Fetching application details")
            .addKeyValue("action", "get_app_details")
            .addKeyValue("app_id", appId)
            .log();

        var app = appService.getApp(appId);
        var deployment = deploymentService.getLatestDeployment(appId);

        log.atInfo()
            .setMessage("Successfully retrieved application details")
            .addKeyValue("action", "get_app_details_success")
            .addKeyValue("app_id", appId)
            .addKeyValue("app_name", app.getAppName())
            .log();

        return new AppDetailsDto(
            appMapper.toDto(app),
            appMapper.toDto(deployment)
        );
    }

    @DeleteMapping("/{appId}")
    @ResponseStatus(code = HttpStatus.NO_CONTENT)
    public void deleteApp(@PathVariable Integer appId) {
        log.atInfo()
            .setMessage("Starting application deletion")
            .addKeyValue("action", "delete_app")
            .addKeyValue("app_id", appId)
            .log();

        App app = appLifecycleOrchestrator.deleteApplication(appId);

        log.atInfo()
            .setMessage("Successfully deleted application")
            .addKeyValue("action", "delete_app_success")
            .addKeyValue("app_id", appId)
            .addKeyValue("app_name", app.getAppName())
            .log();
    }
}
