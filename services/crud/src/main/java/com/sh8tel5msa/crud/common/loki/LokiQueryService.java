package com.sh8tel5msa.crud.common.loki;

import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;

@HttpExchange(url = "${loki.service.server-url}")
public interface LokiQueryService {
    @GetExchange("/loki/api/v1/query_range?direction=FORWARD")
    LokiResponse executeQuery(
        @RequestParam(name = "query") String logQLQuery,
        @RequestParam(required = false) Integer limit,
        @RequestParam(required = false) Long start
    );
}
