package com.sh8tel5msa.crud.common.loki;

import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;

@HttpExchange(url = "${loki.service.server-url}")
public interface LokiService {
    default LokiResponse getBuildLogs(String jobName) {
        String logQL = "{sh8t_el5msa_build_id=\"" + jobName + "\"}";
        return executeQuery(logQL);
    }

    default LokiResponse getAppLogs(String appName) {
        String logQL = "{sh8t_el5msa_app_name=\"" + appName + "\"}";
        return executeQuery(logQL);
    }

    @GetExchange("/loki/api/v1/query_range?direction=FORWARD")
    LokiResponse executeQuery(@RequestParam(name = "query") String logQLQuery);
}
