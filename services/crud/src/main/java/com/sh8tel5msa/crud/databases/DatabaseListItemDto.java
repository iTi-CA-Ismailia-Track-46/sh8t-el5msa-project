package com.sh8tel5msa.crud.databases;

import java.time.Instant;

public record DatabaseListItemDto(
    Integer id,
    DatabaseType dbType,
    String dbName,
    String username,
    String host,
    Integer port,
    // TODO: Add connected apps
    String connectionUrl,
    Instant createdAt
) {}
