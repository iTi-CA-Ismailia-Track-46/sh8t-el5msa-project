package com.sh8tel5msa.crud.apps.controller;

import com.sh8tel5msa.crud.apps.App;
import com.sh8tel5msa.crud.apps.AppMapper;
import com.sh8tel5msa.crud.apps.AppService;
import com.sh8tel5msa.crud.apps.DeployerService;
import com.sh8tel5msa.crud.apps.deployments.TriggerType;
import com.sh8tel5msa.crud.apps.dto.AppCreatedDto;
import com.sh8tel5msa.crud.apps.dto.AppCreatedDto.DeploymentInfo;
import com.sh8tel5msa.crud.apps.dto.AppDetailsDto;
import com.sh8tel5msa.crud.apps.dto.AppDto;
import com.sh8tel5msa.crud.apps.dto.CreateAppDto;
import com.sh8tel5msa.crud.apps.dto.DeploymentDto;
import com.sh8tel5msa.crud.apps.dto.EnvVarDto;
import com.sh8tel5msa.crud.common.dto.PaginatedResponse;
import com.sh8tel5msa.crud.common.errors.GitHubValidationException;
import com.sh8tel5msa.crud.common.github.GitHubService;
import com.sh8tel5msa.crud.common.github.VerifyRequest;
import com.sh8tel5msa.crud.common.logging.CorrelationIdContext;
import com.sh8tel5msa.crud.common.loki.LokiService;
import com.sh8tel5msa.crud.common.loki.LokiTailService;
import com.sh8tel5msa.crud.common.pipeline.PipelineService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import java.net.URI;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import reactor.core.publisher.Flux;

@Slf4j
@RestController
@RequestMapping("/apps")
@RequiredArgsConstructor
public class AppController {

    private final AppService appService;
    private final GitHubService gitHubService;
    private final PipelineService pipelineService;
    private final DeployerService deployerService;
    private final AppMapper appMapper;
    private final LokiService lokiService;
    private final LokiTailService lokiTailService;

    private static final int MAX_LOG_LENGTH = 500;
    private static final int MAX_LOG_TIME_SECONDS = 3600;
    // 5 minute timeout
    private static final long MAX_SSE_TIMEOUT = 300_000L;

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

        var deployment = deployerService.startDeployment(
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

        System.out.println(deployment);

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
    public PaginatedResponse<DeploymentDto> getAppDeployments(
        @PathVariable Integer appId,
        @PageableDefault Pageable pageable
    ) {
        return PaginatedResponse.from(
            appService.getAppDeployments(appId, pageable).map(appMapper::toDto)
        );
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
        var deployment = deployerService.startDeployment(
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

    @DeleteMapping("/{appId}")
    @ResponseStatus(code = HttpStatus.NO_CONTENT)
    public void deleteApp(@PathVariable Integer appId) {
        log.info("app_delete_requested appId={}", appId);
        App app = appService.deleteApp(appId);
        log.info(
            "app_delete_completed appId={} appName={}",
            appId,
            app.getAppName()
        );
    }

    @GetMapping(
        path = "/{appId}/logs/stream",
        produces = MediaType.TEXT_EVENT_STREAM_VALUE
    )
    public Flux<String> streamLogs(
        @PathVariable Integer appId,
        @RequestParam(defaultValue = "0") Integer tail
    ) {
        log.info("app_log_stream_requested appId={} tail={}", appId, tail);
        App app = appService.getApp(appId);
        // SseEmitter emitter = new SseEmitter(MAX_SSE_TIMEOUT);

        // emitter.onCompletion(() ->
        //     log.info("SSE stream completed for app: {}", app.getAppName())
        // );
        // emitter.onTimeout(() ->
        //     log.warn("SSE stream timed out for app: {}", app.getAppName())
        // );

        // appService.streamAppLogs(app.getAppName(), "apps", tail, emitter);
        var logs = lokiTailService.tailLogs(app.getAppName());

        log.info(
            "app_log_stream_completed appId={} appName={}",
            appId,
            app.getAppName()
        );

        return logs;
    }

    @GetMapping("/{appId}/logs")
    public List<String> getAppLogs(
        @PathVariable Integer appId,
        @Max(MAX_LOG_LENGTH) @RequestParam(defaultValue = "100") Integer tail,
        @Max(MAX_LOG_TIME_SECONDS) @RequestParam Integer sinceSeconds
    ) {
        log.info("app_logs_requested appId={}", appId);
        App app = appService.getApp(appId);
        long startTimestampNs =
            Instant.now().minusSeconds(sinceSeconds).toEpochMilli() *
            1_000_000L;

        var logs = lokiService.getAppLogs(
            app.getAppName(),
            tail,
            startTimestampNs
        );

        log.info(
            "app_logs_completed appId={} appName={}",
            appId,
            app.getAppName()
        );

        return logs;
    }

    @GetMapping("/{appId}/deployments/{deploymentId}/logs")
    public List<String> getDeploymentLogs(
        @PathVariable Integer appId,
        @PathVariable Integer deploymentId
    ) {
        log.info("app_logs_requested appId={}", appId);
        var deployment = appService.getDeployment(appId, deploymentId);

        return lokiService.getBuildLogs(deployment.getJobName());
    }

    @GetMapping(
        path = "/{appId}/deployments/{deploymentId}/logs/stream",
        produces = MediaType.TEXT_EVENT_STREAM_VALUE
    )
    public Flux<String> getDeploymentLogStream(
        @PathVariable Integer appId,
        @PathVariable Integer deploymentId
    ) {
        log.info(
            "deployment_log_stream_requested appId={} deploymentId={}",
            appId,
            deploymentId
        );

        var deployment = appService.getDeployment(appId, deploymentId);

        log.info(
            "deployment_log_stream_completed appId={} jobName={}",
            appId,
            deployment.getJobName()
        );

        return lokiTailService.tailDeploymentLogs(deployment.getJobName());
    }
}
