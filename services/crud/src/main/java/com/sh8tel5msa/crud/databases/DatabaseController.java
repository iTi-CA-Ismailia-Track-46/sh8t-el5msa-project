package com.sh8tel5msa.crud.databases;

import com.sh8tel5msa.crud.common.errors.ErrorResponses;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Slf4j
@RestController
@RequestMapping(
    value = "/databases",
    produces = MediaType.APPLICATION_JSON_VALUE
)
@RequiredArgsConstructor
@Tag(name = "Databases", description = "Management of user databases")
public class DatabaseController {

    private final DatabaseService databaseService;
    private final DatabaseMapper databaseMapper;

    @PostMapping
    @ResponseStatus(code = HttpStatus.CREATED)
    @Operation(
        summary = "Create a new database",
        description = "Provisions a new database for the user."
    )
    @ApiResponses(
        value = {
            @ApiResponse(
                responseCode = "201",
                description = "Database successfully created"
            ),
            @ApiResponse(
                responseCode = "409",
                description = "Database with this name already exists",
                content = @Content(
                    schema = @Schema(
                        implementation = ErrorResponses.ProblemDetailResponse.class
                    )
                )
            ),
            @ApiResponse(
                responseCode = "422",
                description = "Validation failed for request fields",
                content = @Content(
                    schema = @Schema(
                        implementation = ErrorResponses.ValidationErrorResponse.class
                    )
                )
            ),
            @ApiResponse(
                responseCode = "401",
                description = "Unauthorized",
                content = @Content
            ),
        }
    )
    public DatabaseDto createDatabase(@RequestBody CreateDatabaseDto request) {
        log.atInfo()
            .setMessage("Starting database creation process")
            .addKeyValue("action", "create_database")
            .addKeyValue("db_type", request.dbType())
            .addKeyValue("db_name", request.dbName())
            .log();

        var db = databaseService.createDatabase(
            request.dbType(),
            request.dbName(),
            request.organizationId()
        );

        log.atInfo()
            .setMessage("Successfully created database")
            .addKeyValue("action", "create_database_success")
            .addKeyValue("db_id", db.getId())
            .addKeyValue("db_name", db.getDbName())
            .addKeyValue("db_type", db.getDbType())
            .addKeyValue("organization_id", request.organizationId())
            .log();

        return databaseMapper.toDto(db);
    }

    @GetMapping
    @Operation(
        summary = "List all databases",
        description = "Retrieves a list of all databases belonging to the authenticated user or filtered by organization."
    )
    @ApiResponses(
        value = {
            @ApiResponse(
                responseCode = "200",
                description = "Successfully retrieved databases"
            ),
            @ApiResponse(
                responseCode = "401",
                description = "Unauthorized",
                content = @Content
            ),
        }
    )
    public List<DatabaseListItemDto> getAllDatabases(
        @org.springframework.web.bind.annotation.RequestParam(
            required = false
        ) Integer organizationId
    ) {
        log.atDebug()
            .setMessage("Listing databases for user")
            .addKeyValue("action", "list_databases")
            .addKeyValue("organization_id", organizationId)
            .log();

        var databases = databaseService
            .getUserDatabases(organizationId)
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
    @ResponseStatus(code = HttpStatus.NO_CONTENT)
    @Operation(
        summary = "Delete a database",
        description = "Permanently deletes a database and its associated resources."
    )
    @ApiResponses(
        value = {
            @ApiResponse(
                responseCode = "204",
                description = "Database successfully deleted"
            ),
            @ApiResponse(
                responseCode = "404",
                description = "Database not found",
                content = @Content(
                    schema = @Schema(
                        implementation = ErrorResponses.ProblemDetailResponse.class
                    )
                )
            ),
            @ApiResponse(
                responseCode = "401",
                description = "Unauthorized",
                content = @Content
            ),
        }
    )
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
