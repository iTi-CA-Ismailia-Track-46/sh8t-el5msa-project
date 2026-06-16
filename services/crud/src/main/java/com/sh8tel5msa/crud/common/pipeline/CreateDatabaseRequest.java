package com.sh8tel5msa.crud.common.pipeline;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.sh8tel5msa.crud.databases.DatabaseType;

public record CreateDatabaseRequest(
    @JsonProperty("name") String dbName,
    String username,
    String password,
    DatabaseType dbType
) {}
