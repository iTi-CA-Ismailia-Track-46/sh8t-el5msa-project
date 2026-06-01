package com.sh8tel5msa.crud.databases;

import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Slf4j
@RestController
@RequestMapping(
    value = "/databases",
    produces = MediaType.APPLICATION_JSON_VALUE
)
@RequiredArgsConstructor
public class DatabaseController {

    private final DatabaseService databaseService;
    private final DatabaseMapper databaseMapper;

    @PostMapping
    public DatabaseDto createDatabase(@RequestBody CreateDatabaseDto request) {
        log.atInfo()
            .setMessage("Starting database creation process")
            .addKeyValue("action", "create_database")
            .addKeyValue("db_type", request.dbType())
            .addKeyValue("db_name", request.dbName())
            .log();

        var db = databaseService.createDatabase(
            request.dbType(),
            request.dbName()
        );

        log.atInfo()
            .setMessage("Successfully created database")
            .addKeyValue("action", "create_database_success")
            .addKeyValue("db_id", db.getId())
            .addKeyValue("db_name", db.getDbName())
            .addKeyValue("db_type", db.getDbType())
            .log();

        return databaseMapper.toDto(db);
    }

    @GetMapping
    public List<DatabaseListItemDto> getAllDatabases() {
        log.atDebug()
            .setMessage("Listing databases for user")
            .addKeyValue("action", "list_databases")
            .log();

        var databases = databaseService
            .getUserDatabases()
            .stream()
            .map(databaseMapper::toListItemDto)
            .toList();

        log.atInfo()
            .setMessage("Successfully retrieved databases")
            .addKeyValue("action", "list_databases_success")
            .addKeyValue("count", databases.size())
            .log();

        return databases;
    }

    @DeleteMapping("/{id}")
    public void deleteDatabase(@PathVariable Integer id) {
        log.atInfo()
            .setMessage("Starting database deletion process")
            .addKeyValue("action", "delete_database")
            .addKeyValue("db_id", id)
            .log();

        databaseService.deleteDatabase(id);

        log.atInfo()
            .setMessage("Successfully deleted database")
            .addKeyValue("action", "delete_database_success")
            .addKeyValue("db_id", id)
            .log();
    }
}
