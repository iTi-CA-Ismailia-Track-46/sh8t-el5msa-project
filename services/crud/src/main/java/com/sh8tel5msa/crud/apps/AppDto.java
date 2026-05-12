package com.sh8tel5msa.crud.apps;

import java.time.Instant;

public record AppDto(
    Integer id,
    String appName,
    AppStatus status,
    String url,
    Instant updatedAt
) {}
