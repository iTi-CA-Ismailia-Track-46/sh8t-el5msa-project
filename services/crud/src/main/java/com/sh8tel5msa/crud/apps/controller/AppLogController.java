package com.sh8tel5msa.crud.apps.controller;

import static net.logstash.logback.argument.StructuredArguments.kv;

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
        log.info(
            "Starting app log stream",
            kv("action", "stream_app_logs"),
            kv("app_id", appId),
            kv("tail", tail)
        );
        App app = appService.getApp(appId);
        var logs = lokiClient.tailAppLogs(app.getAppName());

        log.info(
            "App log stream started",
            kv("action", "stream_app_logs_started"),
            kv("app_id", appId),
            kv("app_name", app.getAppName())
        );

        return logs;
    }

    @GetMapping("/logs")
    public List<String> getAppLogs(
        @PathVariable Integer appId,
        @Max(MAX_LOG_LENGTH) @RequestParam(defaultValue = "100") Integer tail,
        @Max(MAX_LOG_TIME_SECONDS) @RequestParam Integer sinceSeconds
    ) {
        log.info(
            "Fetching app logs",
            kv("action", "get_app_logs"),
            kv("app_id", appId),
            kv("tail", tail),
            kv("since_seconds", sinceSeconds)
        );
        App app = appService.getApp(appId);

        var logs = lokiClient.getAppLogs(app.getAppName(), tail, sinceSeconds);

        log.info(
            "Fetched app logs",
            kv("action", "get_app_logs_success"),
            kv("app_id", appId),
            kv("app_name", app.getAppName()),
            kv("count", logs.size())
        );

        return logs;
    }

    @GetMapping("/deployments/{deploymentId}/logs")
    public List<String> getDeploymentLogs(
        @PathVariable Integer appId,
        @PathVariable Integer deploymentId
    ) {
        log.info(
            "Fetching deployment logs",
            kv("action", "get_deployment_logs"),
            kv("app_id", appId),
            kv("deployment_id", deploymentId)
        );
        var deployment = deploymentService.getDeployment(appId, deploymentId);

        var logs = lokiClient.getBuildLogs(deployment.getJobName());

        log.info(
            "Fetched deployment logs",
            kv("action", "get_deployment_logs_success"),
            kv("app_id", appId),
            kv("deployment_id", deploymentId),
            kv("job_name", deployment.getJobName()),
            kv("count", logs.size())
        );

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
        log.info(
            "Starting deployment log stream",
            kv("action", "stream_deployment_logs"),
            kv("app_id", appId),
            kv("deployment_id", deploymentId)
        );

        var deployment = deploymentService.getDeployment(appId, deploymentId);

        log.info(
            "Deployment log stream started",
            kv("action", "stream_deployment_logs_started"),
            kv("app_id", appId),
            kv("job_name", deployment.getJobName())
        );

        return lokiClient.tailDeploymentLogs(deployment.getJobName());
    }
}
