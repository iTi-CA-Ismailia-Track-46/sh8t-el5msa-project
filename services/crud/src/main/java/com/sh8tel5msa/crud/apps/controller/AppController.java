package com.sh8tel5msa.crud.apps.controller;

import com.sh8tel5msa.crud.apps.App;
import com.sh8tel5msa.crud.apps.AppLifecycleOrchestrator;
import com.sh8tel5msa.crud.apps.AppMapper;
import com.sh8tel5msa.crud.apps.AppService;
import com.sh8tel5msa.crud.apps.AppProvisionResult;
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
        log.info(
            "action=create_app repo_url={} branch={} app_name={} app_type={}",
            req.repoUrl(),
            req.branch(),
            req.appName(),
            req.appType()
        );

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

        log.info(
            "action=create_app_success app_id={} app_name={} job_name={}",
            result.app().getId(),
            result.app().getAppName(),
            result.deployment().getJobName()
        );

        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
            .path("/{id}")
            .buildAndExpand(responseBody.app().id())
            .toUri();

        return ResponseEntity.created(location).body(responseBody);
    }

    @GetMapping
    public List<AppDto> getApps() {
        log.debug("action=list_apps");
        var apps = appService
            .getAppsForUser()
            .stream()
            .map(appMapper::toDto)
            .toList();
        log.info("action=list_apps_success count={}", apps.size());
        return apps;
    }

    @GetMapping("/{appId}")
    public AppDetailsDto getAppDetails(@PathVariable Integer appId) {
        log.debug("action=get_app_details app_id={}", appId);
        var app = appService.getApp(appId);
        var deployment = deploymentService.getLatestDeployment(appId);

        log.info(
            "action=get_app_details_success app_id={} app_name={}",
            appId,
            app.getAppName()
        );

        return new AppDetailsDto(
            appMapper.toDto(app),
            appMapper.toDto(deployment)
        );
    }

    @DeleteMapping("/{appId}")
    @ResponseStatus(code = HttpStatus.NO_CONTENT)
    public void deleteApp(@PathVariable Integer appId) {
        log.info("action=delete_app app_id={}", appId);
        App app = appLifecycleOrchestrator.deleteApplication(appId);
        log.info(
            "action=delete_app_success app_id={} app_name={}",
            appId,
            app.getAppName()
        );
    }
}
