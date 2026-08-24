package com.sh8tel5msa.crud.databases;

import com.sh8tel5msa.crud.common.validation.ValidName;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CreateDatabaseDto(
    @NotNull DatabaseType dbType,
    @NotBlank @Size(max = 63) @ValidName String dbName,
    Integer organizationId
) {
    public CreateDatabaseDto(DatabaseType dbType, String dbName) {
        this(dbType, dbName, null);
    }
}
