package com.sh8tel5msa.crud.common.loki;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record LokiResult(
    java.util.Map<String, String> stream,
    /// It's a 2 item tuple , first is timestamp, second is actual log line
    List<List<String>> values
) {}
