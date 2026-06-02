package com.sh8tel5msa.crud.apps.dto;

import com.sh8tel5msa.crud.databases.DatabaseType;

public record GetAppDatabasesDto(
    Integer id,
    String alias,
    String dbName,
    DatabaseType dbType
) {}
