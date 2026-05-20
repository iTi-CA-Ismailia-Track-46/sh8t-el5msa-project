package com.sh8tel5msa.crud.apps.controller;

import com.sh8tel5msa.crud.apps.App;
import com.sh8tel5msa.crud.apps.AppService;
import com.sh8tel5msa.crud.apps.deployments.DeploymentService;
import com.sh8tel5msa.crud.common.loki.LokiClient;
import jakarta.validation.constraints.Max;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;

@RestController
@RequestMapping("/apps/{appId}")
@RequiredArgsConstructor
@Slf4j
public class AppLogController {

    private final LokiClient lokiClient;
    private final AppService appService;
    private final DeploymentService deploymentService;

    private static final int MAX_LOG_LENGTH = 500;
    private static final int MAX_LOG_TIME_SECONDS = 3600;

    @GetMapping(
        path = "/logs/stream",
        produces = MediaType.TEXT_EVENT_STREAM_VALUE
    )
    public Flux<String> streamLogs(
        @PathVariable Integer appId,
        @RequestParam(defaultValue = "0") Integer tail
    ) {
        log.atInfo()
            .setMessage("Starting app log stream")
            .addKeyValue("action", "stream_app_logs")
            .addKeyValue("app_id", appId)
            .addKeyValue("tail", tail)
            .log();
        App app = appService.getApp(appId);
        var logs = lokiClient.tailAppLogs(app.getAppName());

        log.atInfo()
            .setMessage("App log stream started")
            .addKeyValue("action", "stream_app_logs_started")
            .addKeyValue("app_id", appId)
            .addKeyValue("app_name", app.getAppName())
            .log();

        return logs;
    }

    @GetMapping("/logs")
    public List<String> getAppLogs(
        @PathVariable Integer appId,
        @Max(MAX_LOG_LENGTH) @RequestParam(defaultValue = "100") Integer tail,
        @Max(MAX_LOG_TIME_SECONDS) @RequestParam Integer sinceSeconds
    ) {
        log.atInfo()
            .setMessage("Fetching app logs")
            .addKeyValue("action", "get_app_logs")
            .addKeyValue("app_id", appId)
            .addKeyValue("tail", tail)
            .addKeyValue("since_seconds", sinceSeconds)
            .log();
        App app = appService.getApp(appId);

        var logs = lokiClient.getAppLogs(app.getAppName(), tail, sinceSeconds);

        log.atInfo()
            .setMessage("Fetched app logs")
            .addKeyValue("action", "get_app_logs_success")
            .addKeyValue("app_id", appId)
            .addKeyValue("app_name", app.getAppName())
            .addKeyValue("count", logs.size())
            .log();

        return logs;
    }

    @GetMapping("/deployments/{deploymentId}/logs")
    public List<String> getDeploymentLogs(
        @PathVariable Integer appId,
        @PathVariable Integer deploymentId
    ) {
        log.atInfo()
            .setMessage("Fetching deployment logs")
            .addKeyValue("action", "get_deployment_logs")
            .addKeyValue("app_id", appId)
            .addKeyValue("deployment_id", deploymentId)
            .log();
        var deployment = deploymentService.getDeployment(appId, deploymentId);

        var logs = lokiClient.getBuildLogs(deployment.getJobName());

        log.atInfo()
            .setMessage("Fetched deployment logs")
            .addKeyValue("action", "get_deployment_logs_success")
            .addKeyValue("app_id", appId)
            .addKeyValue("deployment_id", deploymentId)
            .addKeyValue("job_name", deployment.getJobName())
            .addKeyValue("count", logs.size())
            .log();

        return logs;
    }

    @GetMapping(
        path = "/deployments/{deploymentId}/logs/stream",
        produces = MediaType.TEXT_EVENT_STREAM_VALUE
    )
    public Flux<String> getDeploymentLogStream(
        @PathVariable Integer appId,
        @PathVariable Integer deploymentId
    ) {
        log.atInfo()
            .setMessage("Starting deployment log stream")
            .addKeyValue("action", "stream_deployment_logs")
            .addKeyValue("app_id", appId)
            .addKeyValue("deployment_id", deploymentId)
            .log();

        var deployment = deploymentService.getDeployment(appId, deploymentId);

        log.atInfo()
            .setMessage("Deployment log stream started")
            .addKeyValue("action", "stream_deployment_logs_started")
            .addKeyValue("app_id", appId)
            .addKeyValue("job_name", deployment.getJobName())
            .log();

        return lokiClient.tailDeploymentLogs(deployment.getJobName());
    }
}
