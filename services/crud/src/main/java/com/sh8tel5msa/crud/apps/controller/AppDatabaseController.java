package com.sh8tel5msa.crud.apps.controller;

import com.sh8tel5msa.crud.apps.AppLifecycleOrchestrator;
import com.sh8tel5msa.crud.apps.AppService;
import com.sh8tel5msa.crud.apps.dto.ConnectDbToAppDto;
import com.sh8tel5msa.crud.apps.dto.GetAppDatabasesDto;
import com.sh8tel5msa.crud.common.errors.ErrorResponses;
import com.sh8tel5msa.crud.databases.DatabaseMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/apps/{appId}/databases")
@RequiredArgsConstructor
@Slf4j
@Tag(
    name = "Application Databases",
    description = "Management of database connections for applications"
)
public class AppDatabaseController {

    private final AppLifecycleOrchestrator appLifecycleOrchestrator;
    private final AppService appService;
    private final DatabaseMapper databaseMapper;

    @PostMapping("/{dbId}")
    @ResponseStatus(code = HttpStatus.OK)
    @Operation(
        summary = "Connect database to application",
        description = "Creates a connection between a database and an application."
    )
    @ApiResponses(
        value = {
            @ApiResponse(
                responseCode = "200",
                description = "Database successfully connected"
            ),
            @ApiResponse(
                responseCode = "404",
                description = "Application or database not found",
                content = @Content(
                    schema = @Schema(
                        implementation = ErrorResponses.ProblemDetailResponse.class
                    )
                )
            ),
            @ApiResponse(
                responseCode = "409",
                description = "Database with this alias already connected to the app",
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
    public void connectDbToApp(
        @PathVariable Integer appId,
        @PathVariable Integer dbId,
        @RequestBody @Valid ConnectDbToAppDto request
    ) {
        log.atInfo()
            .setMessage("Starting database connection")
            .addKeyValue("action", "connect_db_to_app")
            .addKeyValue("app_id", appId)
            .addKeyValue("db_id", dbId)
            .addKeyValue("alias", request.alias())
            .log();

        appLifecycleOrchestrator.connectDatabaseToApp(
            appId,
            dbId,
            request.alias()
        );

        log.atInfo()
            .setMessage("Successfully connected database to application")
            .addKeyValue("action", "connect_db_to_app_success")
            .addKeyValue("app_id", appId)
            .addKeyValue("db_id", dbId)
            .log();
    }

    @GetMapping
    @Operation(
        summary = "List application databases",
        description = "Retrieves a list of all databases connected to a specific application."
    )
    @ApiResponses(
        value = {
            @ApiResponse(
                responseCode = "200",
                description = "Successfully retrieved application databases"
            ),
            @ApiResponse(
                responseCode = "404",
                description = "Application not found",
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
    public List<GetAppDatabasesDto> getAppDatabases(
        @PathVariable Integer appId
    ) {
        log.atDebug()
            .setMessage("Fetching databases for application")
            .addKeyValue("action", "get_app_databases")
            .addKeyValue("app_id", appId)
            .log();

        var databases = appService
            .getAppDatabases(appId)
            .stream()
            .map(databaseMapper::toAppDatabaseDto)
            .toList();

        log.atInfo()
            .setMessage("Successfully retrieved application databases")
            .addKeyValue("action", "get_app_databases_success")
            .addKeyValue("app_id", appId)
            .addKeyValue("count", databases.size())
            .log();

        return databases;
    }

    @DeleteMapping("/{dbId}")
    @ResponseStatus(code = HttpStatus.NO_CONTENT)
    @Operation(
        summary = "Disconnect database from application",
        description = "Removes a database connection from an application."
    )
    @ApiResponses(
        value = {
            @ApiResponse(
                responseCode = "204",
                description = "Database successfully disconnected"
            ),
            @ApiResponse(
                responseCode = "404",
                description = "Application or database connection not found",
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
    public void disconnectDbFromApp(
        @PathVariable Integer appId,
        @PathVariable Integer dbId
    ) {
        log.atInfo()
            .setMessage("Starting database disconnection")
            .addKeyValue("action", "disconnect_db_from_app")
            .addKeyValue("app_id", appId)
            .addKeyValue("db_id", dbId)
            .log();

        appLifecycleOrchestrator.disconnectDatabaseFromApp(appId, dbId);

        log.atInfo()
            .setMessage("Successfully disconnected database from application")
            .addKeyValue("action", "disconnect_db_from_app_success")
            .addKeyValue("app_id", appId)
            .addKeyValue("db_id", dbId)
            .log();
    }
}
