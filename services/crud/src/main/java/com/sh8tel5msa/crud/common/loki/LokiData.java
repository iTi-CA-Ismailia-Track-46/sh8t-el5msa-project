package com.sh8tel5msa.crud.common.loki;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record LokiData(
    String resultType,
    List<LokiResult> result
) {}
