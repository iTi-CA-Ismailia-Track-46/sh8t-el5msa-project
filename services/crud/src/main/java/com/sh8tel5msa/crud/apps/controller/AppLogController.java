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
        log.info("app_log_stream_requested appId={} tail={}", appId, tail);
        App app = appService.getApp(appId);
        var logs = lokiClient.tailAppLogs(app.getAppName());

        log.info(
            "app_log_stream_completed appId={} appName={}",
            appId,
            app.getAppName()
        );

        return logs;
    }

    @GetMapping("/logs")
    public List<String> getAppLogs(
        @PathVariable Integer appId,
        @Max(MAX_LOG_LENGTH) @RequestParam(defaultValue = "100") Integer tail,
        @Max(MAX_LOG_TIME_SECONDS) @RequestParam Integer sinceSeconds
    ) {
        log.info("app_logs_requested appId={}", appId);
        App app = appService.getApp(appId);

        var logs = lokiClient.getAppLogs(app.getAppName(), tail, sinceSeconds);

        log.info(
            "app_logs_completed appId={} appName={}",
            appId,
            app.getAppName()
        );

        return logs;
    }

    @GetMapping("/deployments/{deploymentId}/logs")
    public List<String> getDeploymentLogs(
        @PathVariable Integer appId,
        @PathVariable Integer deploymentId
    ) {
        log.info("app_logs_requested appId={}", appId);
        var deployment = deploymentService.getDeployment(appId, deploymentId);

        return lokiClient.getBuildLogs(deployment.getJobName());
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
            "deployment_log_stream_requested appId={} deploymentId={}",
            appId,
            deploymentId
        );

        var deployment = deploymentService.getDeployment(appId, deploymentId);

        log.info(
            "deployment_log_stream_completed appId={} jobName={}",
            appId,
            deployment.getJobName()
        );

        return lokiClient.tailDeploymentLogs(deployment.getJobName());
    }
}
