package com.sh8tel5msa.crud.common.logging;

import static net.logstash.logback.argument.StructuredArguments.kv;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Slf4j
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class CorrelationLoggingFilter extends OncePerRequestFilter {

    @Override
    protected void doFilterInternal(
        HttpServletRequest request,
        HttpServletResponse response,
        FilterChain filterChain
    ) throws ServletException, IOException {
        var incomingCorrelationId = request.getHeader(
            CorrelationIdContext.CORRELATION_ID_HEADER
        );
        if (incomingCorrelationId == null || incomingCorrelationId.isBlank()) {
            incomingCorrelationId = request.getHeader(
                CorrelationIdContext.REQUEST_ID_HEADER
            );
        }

        var correlationId =
            incomingCorrelationId == null || incomingCorrelationId.isBlank()
                ? CorrelationIdContext.getOrCreate()
                : incomingCorrelationId;
        MDC.put(CorrelationIdContext.MDC_KEY, correlationId);

        response.setHeader(
            CorrelationIdContext.CORRELATION_ID_HEADER,
            correlationId
        );
        response.setHeader(CorrelationIdContext.REQUEST_ID_HEADER, correlationId);

        long startedAt = System.currentTimeMillis();
        try {
            filterChain.doFilter(request, response);
        } finally {
            long durationMs = System.currentTimeMillis() - startedAt;
            int status = response.getStatus();

            if (status >= 500) {
                log.error(
                    "HTTP request completed",
                    kv("action", "http_request_completed"),
                    kv("method", request.getMethod()),
                    kv("path", request.getRequestURI()),
                    kv("status", status),
                    kv("duration_ms", durationMs)
                );
            } else if (status >= 400) {
                log.warn(
                    "HTTP request completed",
                    kv("action", "http_request_completed"),
                    kv("method", request.getMethod()),
                    kv("path", request.getRequestURI()),
                    kv("status", status),
                    kv("duration_ms", durationMs)
                );
            } else {
                log.info(
                    "HTTP request completed",
                    kv("action", "http_request_completed"),
                    kv("method", request.getMethod()),
                    kv("path", request.getRequestURI()),
                    kv("status", status),
                    kv("duration_ms", durationMs)
                );
            }

            MDC.remove(CorrelationIdContext.MDC_KEY);
        }
    }
}
