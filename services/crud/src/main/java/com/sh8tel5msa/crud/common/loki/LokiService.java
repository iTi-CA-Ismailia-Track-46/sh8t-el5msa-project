package com.sh8tel5msa.crud.common.loki;

import java.util.List;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;

@HttpExchange(url = "${loki.service.server-url}")
public interface LokiService {
    default List<String> getBuildLogs(String jobName) {
        String logQL = "{sh8t_el5msa_build_id=\"" + jobName + "\"}";
        return executeQuery(logQL, null, null)
            .data()
            .result()
            .getFirst()
            .values()
            .stream()
            .map(t -> t.getLast().trim())
            .toList();
    }

    default List<String> getAppLogs(String appName, int limit, long start) {
        String logQL = "{sh8t_el5msa_app_name=\"" + appName + "\"}";
        return executeQuery(logQL, limit, start)
            .data()
            .result()
            .getFirst()
            .values()
            .stream()
            .map(t -> t.getLast().trim())
            .toList();
    }

    @GetExchange("/loki/api/v1/query_range?direction=FORWARD")
    LokiResponse executeQuery(
        @RequestParam(name = "query") String logQLQuery,
        @RequestParam Integer limit,
        @RequestParam Long start
    );
}
