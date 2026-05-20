package com.sh8tel5msa.crud.common.config;

import com.sh8tel5msa.crud.common.github.GitHubService;
import com.sh8tel5msa.crud.common.loki.LokiQueryService;
import com.sh8tel5msa.crud.common.pipeline.PipelineService;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.service.registry.HttpServiceGroup.ClientType;
import org.springframework.web.service.registry.ImportHttpServices;

@ImportHttpServices(
    clientType = ClientType.WEB_CLIENT,
    value = PipelineService.class
)
@ImportHttpServices(
    clientType = ClientType.WEB_CLIENT,
    value = LokiQueryService.class
)
@ImportHttpServices(GitHubService.class)
@Configuration(proxyBeanMethods = false)
public class HttpClientConfig {}
