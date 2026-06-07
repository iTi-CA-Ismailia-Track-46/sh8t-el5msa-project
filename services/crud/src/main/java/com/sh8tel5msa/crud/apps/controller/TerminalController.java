package com.sh8tel5msa.crud.apps.controller;

import com.sh8tel5msa.crud.apps.AppService;
import com.sh8tel5msa.crud.apps.dto.GetTerminalDto;
import com.sh8tel5msa.crud.common.auth.UserContext;
import com.sh8tel5msa.crud.common.logging.CorrelationIdContext;
import com.sh8tel5msa.crud.common.terminal.GetConnectionUrlRequestDto;
import com.sh8tel5msa.crud.common.terminal.TerminalService;
import com.sh8tel5msa.crud.common.errors.ErrorResponses;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Slf4j
@RequestMapping(
    value = "/apps/{appId}/terminal",
    produces = MediaType.APPLICATION_JSON_VALUE
)
@RequiredArgsConstructor
@Tag(
    name = "Application Terminal",
    description = "Get a remote terminal for an application"
)
public class TerminalController {

    private final TerminalService terminalService;
    private final AppService appService;
    private final UserContext userContext;

    @Value("${terminal.service.server-url}")
    private String serverUrl;

    @GetMapping
    @Operation(
        summary = "Get terminal connection URL",
        description = "Retrieves a WebSocket URL for connecting to the application's terminal."
    )
    @ApiResponses(
        value = {
            @ApiResponse(
                responseCode = "200",
                description = "Successfully retrieved connection URL"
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
    public GetTerminalDto getConnectionUrl(@PathVariable Integer appId) {
        log.atInfo()
            .setMessage("Getting terminal connection URL")
            .addKeyValue("action", "get_terminal_connection")
            .addKeyValue("app_id", appId)
            .log();

        var app = appService.getApp(appId);

        var resp = terminalService.getConnectionUrl(
            CorrelationIdContext.getOrCreate(),
            new GetConnectionUrlRequestDto(
                userContext.getUsername(),
                app.getAppName(),
                "apps"
            )
        );

        var url = String.format(
            "ws://%s/terminal?token=%s",
            serverUrl,
            resp.token()
        );

        log.atInfo()
            .setMessage("Successfully generated terminal connection URL")
            .addKeyValue("action", "get_terminal_connection_success")
            .addKeyValue("app_id", appId)
            .addKeyValue("app_name", app.getAppName())
            .log();

        return new GetTerminalDto(url);
    }
}
