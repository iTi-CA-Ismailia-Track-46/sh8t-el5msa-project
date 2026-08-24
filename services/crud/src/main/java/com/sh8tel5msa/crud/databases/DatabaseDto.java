package com.sh8tel5msa.crud.databases;

import java.time.Instant;

public record DatabaseDto(
    Integer id,
    DatabaseType dbType,
    String dbName,
    String username,
    String password,
    String host,
    Integer port,
    Instant createdAt,
    Integer organizationId,
    String organizationName
) {
    public DatabaseDto(
        Integer id,
        DatabaseType dbType,
        String dbName,
        String username,
        String password,
        String host,
        Integer port,
        Instant createdAt
    ) {
        this(
            id,
            dbType,
            dbName,
            username,
            password,
            host,
            port,
            createdAt,
            null,
            null
        );
    }
}
