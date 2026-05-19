package com.sh8tel5msa.crud.common.loki;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record LokiResponse(
    String status,
    LokiData data
) {}
