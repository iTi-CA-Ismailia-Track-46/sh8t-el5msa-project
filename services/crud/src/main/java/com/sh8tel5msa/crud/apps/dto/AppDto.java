package com.sh8tel5msa.crud.apps.dto;

import com.sh8tel5msa.crud.apps.AppStatus;
import java.time.Instant;

public record AppDto(
    Integer id,
    String appName,
    AppStatus status,
    String url,
    Instant updatedAt
) {}
