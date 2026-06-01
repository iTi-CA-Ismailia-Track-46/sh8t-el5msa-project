package com.sh8tel5msa.crud.databases;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.Named;

@Mapper(componentModel = "spring")
public interface DatabaseMapper {
    DatabaseDto toDto(DatabaseInstance entity);

    @Mapping(
        target = "connectionUrl",
        source = "entity",
        qualifiedByName = "generateConnectionString"
    )
    DatabaseListItemDto toListItemDto(DatabaseInstance entity);

    @Named("generateConnectionString")
    default String generateConnectionString(DatabaseInstance db) {
        String passwordMask = "***";
        return switch (db.getDbType()) {
            case MYSQL -> String.format(
                "mysql://%s:%s@%s:%d/%s",
                db.getUsername(),
                passwordMask,
                db.getHost(),
                db.getPort(),
                db.getDbName()
            );
            case POSTGRES -> String.format(
                "postgresql://%s:%s@%s:%d/%s",
                db.getUsername(),
                passwordMask,
                db.getHost(),
                db.getPort(),
                db.getDbName()
            );
        };
    }
}
