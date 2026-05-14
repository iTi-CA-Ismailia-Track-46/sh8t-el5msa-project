package com.sh8tel5msa.crud.common.logging;

import java.util.UUID;
import org.slf4j.MDC;

public final class CorrelationIdContext {

    public static final String MDC_KEY = "correlationId";
    public static final String CORRELATION_ID_HEADER = "x-correlation-id";
    public static final String REQUEST_ID_HEADER = "x-request-id";

    private CorrelationIdContext() {}

    public static String getOrCreate() {
        var correlationId = MDC.get(MDC_KEY);
        if (correlationId == null || correlationId.isBlank()) {
            correlationId = UUID.randomUUID().toString();
            MDC.put(MDC_KEY, correlationId);
        }

        return correlationId;
    }
}
