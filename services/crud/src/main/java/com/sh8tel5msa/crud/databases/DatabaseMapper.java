package com.sh8tel5msa.crud.databases;

import com.sh8tel5msa.crud.apps.appdatabase.AppDatabase;
import com.sh8tel5msa.crud.apps.dto.GetAppDatabasesDto;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.Named;

@Mapper(componentModel = "spring")
public interface DatabaseMapper {
    @Mapping(target = "organizationId", source = "entity.organization.id")
    @Mapping(target = "organizationName", source = "entity.organization.name")
    DatabaseDto toDto(DatabaseInstance entity);

    @Mapping(
        target = "connectionUrl",
        source = "entity",
        qualifiedByName = "generateConnectionString"
    )
    @Mapping(target = "organizationId", source = "entity.organization.id")
    @Mapping(target = "organizationName", source = "entity.organization.name")
    DatabaseListItemDto toListItemDto(DatabaseInstance entity);

    @Mapping(target = "id", source = "db.id")
    @Mapping(target = "dbName", source = "db.dbName")
    @Mapping(target = "dbType", source = "db.dbType")
    GetAppDatabasesDto toAppDatabaseDto(AppDatabase entity);

    @Named("generateConnectionString")
    default String generateConnectionString(DatabaseInstance db) {
        return generateConnectionString(db, true);
    }

    default String generateConnectionString(
        DatabaseInstance db,
        boolean maskPassword
    ) {
        String password = maskPassword ? "***" : db.getPassword();
        return switch (db.getDbType()) {
            case MYSQL -> String.format(
                "mysql://%s:%s@%s:%d/%s",
                db.getUsername(),
                password,
                db.getHost(),
                db.getPort(),
                db.getDbName()
            );
            case POSTGRES -> String.format(
                "postgresql://%s:%s@%s:%d/%s",
                db.getUsername(),
                password,
                db.getHost(),
                db.getPort(),
                db.getDbName()
            );
        };
    }
}
