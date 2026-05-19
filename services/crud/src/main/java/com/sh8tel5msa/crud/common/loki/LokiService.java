package com.sh8tel5msa.crud.common.loki;

import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;

@HttpExchange(url = "${loki.service.server-url}")
public interface LokiService {
    @GetExchange("/loki/api/v1/query_range?direction=FORWARD")
    LokiResponse getBuildLogs(
        @RequestParam(name = "sh8t_el5msa_build_id") String jobName
    );

    @GetExchange("/loki/api/v1/query_range?direction=FORWARD")
    LokiResponse getAppLogs(
        @RequestParam(name = "sh8t_el5msa_app_name") String appName
    );
}
