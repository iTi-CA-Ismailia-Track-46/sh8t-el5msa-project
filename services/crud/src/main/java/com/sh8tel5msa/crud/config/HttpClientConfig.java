package com.sh8tel5msa.crud.config;

import com.sh8tel5msa.crud.apps.github.GitHubService;
import com.sh8tel5msa.crud.apps.pipeline.PipelineService;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.service.registry.ImportHttpServices;

@ImportHttpServices(PipelineService.class)
@ImportHttpServices(GitHubService.class)
@Configuration(proxyBeanMethods = false)
public class HttpClientConfig {}
