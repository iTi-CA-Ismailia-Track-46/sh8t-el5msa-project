package com.sh8tel5msa.crud.databases;

import java.time.Instant;

public record DatabaseListItemDto(
    Integer id,
    DatabaseType dbType,
    String dbName,
    String username,
    String host,
    Integer port,
    String connectionUrl,
    Instant createdAt,
    Integer organizationId,
    String organizationName
) {
    public DatabaseListItemDto(
        Integer id,
        DatabaseType dbType,
        String dbName,
        String username,
        String host,
        Integer port,
        String connectionUrl,
        Instant createdAt
    ) {
        this(
            id,
            dbType,
            dbName,
            username,
            host,
            port,
            connectionUrl,
            createdAt,
            null,
            null
        );
    }
}
