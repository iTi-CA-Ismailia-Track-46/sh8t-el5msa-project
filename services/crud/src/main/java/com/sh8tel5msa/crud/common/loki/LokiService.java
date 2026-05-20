package com.sh8tel5msa.crud.common.loki;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.NoSuchElementException;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;

@HttpExchange(url = "${loki.service.server-url}")
public interface LokiService {
    default List<String> getBuildLogs(String jobName) {
        String logQL = "{sh8t_el5msa_build_id=\"" + jobName + "\"}";
        // TODO: Use env var for time
        long timeNs =
            Instant.now().minus(3, ChronoUnit.DAYS).toEpochMilli() * 1_000_000L;
        int maxLimit = 5000;

        try {
            return executeQuery(logQL, maxLimit, timeNs)
                .data()
                .result()
                .getFirst()
                .values()
                .stream()
                .map(t -> t.getLast().trim())
                .toList();
        } catch (NoSuchElementException e) {
            return List.of();
        }
    }

    default List<String> getAppLogs(String appName, int limit, long start) {
        String logQL = "{sh8t_el5msa_app_name=\"" + appName + "\"}";
        try {
            return executeQuery(logQL, limit, start)
                .data()
                .result()
                .getFirst()
                .values()
                .stream()
                .map(t -> t.getLast().trim())
                .toList();
        } catch (NoSuchElementException e) {
            return List.of();
        }
    }

    @GetExchange("/loki/api/v1/query_range?direction=FORWARD")
    LokiResponse executeQuery(
        @RequestParam(name = "query") String logQLQuery,
        @RequestParam(required = false) Integer limit,
        @RequestParam(required = false) Long start
    );
}
