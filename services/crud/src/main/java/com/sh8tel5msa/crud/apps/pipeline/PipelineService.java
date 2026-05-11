package com.sh8tel5msa.crud.apps.pipeline;

import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.service.annotation.HttpExchange;
import org.springframework.web.service.annotation.PostExchange;

@HttpExchange(url = "${pipeline.service.server-url}")
public interface PipelineService {
    @PostExchange("/deploy")
    DeployResponse deploy(@RequestBody DeployRequest request);
}
