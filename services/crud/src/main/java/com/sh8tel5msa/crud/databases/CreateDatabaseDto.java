package com.sh8tel5msa.crud.databases;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.jetbrains.annotations.NotNull;

public record CreateDatabaseDto(
    @NotNull DatabaseType dbType,
    @NotBlank
    @Size(max = 63)
    @Pattern(
        regexp = "^[a-z0-9]([-a-z0-9]*[a-z0-9])?$",
        message = "must consist of lower case alphanumeric characters or '-', and must start and end with an alphanumeric character"
    )
    String dbName
) {}
