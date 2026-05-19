package com.sh8tel5msa.crud.common.loki;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.socket.WebSocketMessage;
import org.springframework.web.reactive.socket.client.ReactorNettyWebSocketClient;
import org.springframework.web.reactive.socket.client.WebSocketClient;
import org.springframework.web.util.UriComponentsBuilder;
import reactor.core.publisher.Flux;

@Service
public class LokiTailService {

    private final WebSocketClient webSocketClient =
        new ReactorNettyWebSocketClient();
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Value("${loki.service.server-url}")
    private String lokiServerUrl;

    public Flux<String> tailLogs(String appName) {
        String logQL = "{sh8t_el5msa_app_name=\"" + appName + "\"}";
        return buildTailFlux(logQL);
    }

    public Flux<String> tailDeploymentLogs(String jobName) {
        String logQL = "{sh8t_el5msa_build_id=\"" + jobName + "\"}";
        return buildTailFlux(logQL);
    }

    /**
     * Reusable method to establish the WebSocket and tie it to the SSE Sink.
     */
    private Flux<String> buildTailFlux(String logQL) {
        String wsUrl =
            lokiServerUrl.replaceFirst("(?i)^http", "ws") + "/loki/api/v1/tail";

        URI uri = UriComponentsBuilder.fromUriString(wsUrl)
            .queryParam("query", logQL)
            .queryParam("limit", 20)
            .build()
            .toUri();

        return Flux.create(sink -> {
            var disposable = webSocketClient
                .execute(uri, session ->
                    session
                        .receive()
                        .map(WebSocketMessage::getPayloadAsText)
                        .flatMap(this::extractLogLines)
                        .doOnNext(sink::next)
                        .then()
                )
                .subscribe(null, sink::error, sink::complete);

            sink.onCancel(disposable::dispose);
        });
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

            java.util.List<String> logs = response
                .streams()
                .stream()
                .filter(stream -> stream.values() != null)
                .flatMap(stream -> stream.values().stream())
                .filter(valuePair -> valuePair != null && valuePair.size() >= 2)
                .map(valuePair -> valuePair.get(1).trim())
                .toList();

            return Flux.fromIterable(logs);
        } catch (Exception e) {
            // Skips malformed frames or heartbeats gracefully
            return Flux.empty();
        }
    }
}
