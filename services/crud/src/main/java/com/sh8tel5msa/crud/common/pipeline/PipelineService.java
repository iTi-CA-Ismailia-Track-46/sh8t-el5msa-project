package com.sh8tel5msa.crud.common.pipeline;

import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.service.annotation.DeleteExchange;
import org.springframework.web.service.annotation.HttpExchange;
import org.springframework.web.service.annotation.PostExchange;

@HttpExchange(url = "${pipeline.service.server-url}")
public interface PipelineService {
    @PostExchange("/deploy")
    DeployResponse deploy(
        @RequestHeader("x-correlation-id") String correlationId,
        @RequestBody DeployRequest request
    );

    @DeleteExchange("/apps/{appName}")
    DeployResponse deleteApp(
        @RequestHeader("x-correlation-id") String correlationId,
        @PathVariable String appName,
        @RequestParam Boolean hasImage
    );
}
