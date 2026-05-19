package com.sh8tel5msa.crud.common.pipeline;

import org.springframework.http.MediaType;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;
import org.springframework.web.service.annotation.PostExchange;
import reactor.core.publisher.Flux;

@HttpExchange(url = "${pipeline.service.server-url}")
public interface PipelineService {
    @PostExchange("/deploy")
    DeployResponse deploy(
        @RequestHeader("x-correlation-id") String correlationId,
        @RequestBody DeployRequest request
    );

    @GetExchange(
        value = "/builds/{jobName}/logs/stream",
        accept = MediaType.TEXT_EVENT_STREAM_VALUE
    )
    Flux<String> streamDeploymentLogs(
        @RequestHeader("x-correlation-id") String correlationId,
        @PathVariable String jobName
    );
}
