package com.sh8tel5msa.crud.common.loki;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.socket.WebSocketMessage;
import org.springframework.web.reactive.socket.client.ReactorNettyWebSocketClient;
import org.springframework.web.reactive.socket.client.WebSocketClient;
import org.springframework.web.util.UriComponentsBuilder;
import reactor.core.publisher.Flux;
import reactor.util.retry.Retry;

@Slf4j
@Component
@RequiredArgsConstructor
public class LokiClient {

    private final LokiQueryService lokiQueryService;

    private final WebSocketClient webSocketClient =
        new ReactorNettyWebSocketClient();
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Value("${loki.service.server-url}")
    private String lokiServerUrl;

    @Value("${loki.service.max-retention-days}")
    private int maxRetentionDays;

    private final int MAX_LOG_LINES = 500;

    public List<String> getBuildLogs(String jobName) {
        String logQL = String.format(
            "{sh8t_el5msa_build_id=\"%s\", level!=\"info\"}",
            jobName
        );
        long timeNs =
            Instant.now()
                .minus(maxRetentionDays, ChronoUnit.DAYS)
                .toEpochMilli() * 1_000_000L;

        LokiResponse response = lokiQueryService.executeQuery(
            logQL,
            MAX_LOG_LINES,
            timeNs
        );

        if (
            response == null ||
            response.data() == null ||
            response.data().result() == null ||
            response.data().result().isEmpty()
        ) {
            return List.of();
        }

        return response
            .data()
            .result()
            .getFirst()
            .values()
            .stream()
            .map(t -> t.getLast().trim())
            .toList();
    }

    public List<String> getAppLogs(
        String appName,
        int limit,
        long sinceSeconds
    ) {
        String logQL = String.format("{sh8t_el5msa_app_name=\"%s\"}", appName);
        long startTimestampNs =
            Instant.now().minusSeconds(sinceSeconds).toEpochMilli() *
            1_000_000L;

        LokiResponse response = lokiQueryService.executeQuery(
            logQL,
            limit,
            startTimestampNs
        );

        if (
            response == null ||
            response.data() == null ||
            response.data().result() == null ||
            response.data().result().isEmpty()
        ) {
            return List.of();
        }

        return response
            .data()
            .result()
            .getFirst()
            .values()
            .stream()
            .map(t -> t.getLast().trim())
            .toList();
    }

    public Flux<String> tailAppLogs(String appName) {
        String logQL = String.format("{sh8t_el5msa_app_name=\"%s\"}", appName);
        return buildTailFlux(logQL, 20);
    }

    public Flux<String> tailDeploymentLogs(String jobName) {
        String logQL = String.format(
            "{sh8t_el5msa_build_id=\"%s\", level!=\"info\"}",
            jobName
        );
        return buildTailFlux(logQL, 100);
    }

    private Flux<String> buildTailFlux(String logQL, int limit) {
        String wsUrl =
            lokiServerUrl.replaceFirst("(?i)^http", "ws") + "/loki/api/v1/tail";

        long startNs =
            Instant.now().minusSeconds(10).toEpochMilli() * 1_000_000L;

        URI uri = UriComponentsBuilder.fromUriString(wsUrl)
            .queryParam("query", logQL)
            .queryParam("limit", limit)
            .queryParam("start", startNs)
            .build()
            .toUri();

        log.atInfo()
            .setMessage("Establishing Loki WebSocket connection")
            .addKeyValue("action", "loki_ws_connect")
            .addKeyValue("query", logQL)
            .addKeyValue("limit", limit)
            .log();

        return Flux.<String>create(sink -> {
            HttpHeaders headers = new HttpHeaders();

            webSocketClient
                .execute(uri, headers, session -> {
                    sink.onDispose(() -> {
                        log.atInfo()
                            .setMessage("Closing Loki WebSocket session")
                            .addKeyValue("action", "loki_ws_disconnect")
                            .addKeyValue("query", logQL)
                            .log();
                        session.close().subscribe();
                    });

                    return session
                        .receive()
                        .map(WebSocketMessage::getPayloadAsText)
                        .flatMap(this::extractLogLines)
                        .doOnNext(sink::next)
                        .then();
                })
                .subscribe(v -> {}, sink::error, sink::complete);
        }).retryWhen(
            Retry.backoff(3, Duration.ofSeconds(2)).doBeforeRetry(retrySignal ->
                log
                    .atWarn()
                    .setMessage("Retrying Loki WebSocket connection")
                    .addKeyValue("action", "loki_ws_retry")
                    .addKeyValue("attempt", retrySignal.totalRetries())
                    .addKeyValue("query", logQL)
                    .log()
            )
        );
    }

    private Flux<String> extractLogLines(String jsonPayload) {
        try {
            LokiTailResponse response = objectMapper.readValue(
                jsonPayload,
                LokiTailResponse.class
            );

            if (response.streams() == null) {
                return Flux.empty();
            }

            List<String> logs = response
                .streams()
                .stream()
                .filter(stream -> stream.values() != null)
                .flatMap(stream -> stream.values().stream())
                .filter(valuePair -> valuePair != null && valuePair.size() >= 2)
                .map(valuePair -> valuePair.get(1).trim())
                .toList();

            return Flux.fromIterable(logs);
        } catch (Exception e) {
            log.atError()
                .setMessage("Failed to parse Loki WebSocket payload")
                .addKeyValue("action", "loki_parse_error")
                .addKeyValue("payload", jsonPayload)
                .setCause(e)
                .log();

            return Flux.empty();
        }
    }
}
