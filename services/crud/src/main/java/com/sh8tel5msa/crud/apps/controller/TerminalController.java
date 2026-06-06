package com.sh8tel5msa.crud.apps.controller;

import com.sh8tel5msa.crud.apps.AppService;
import com.sh8tel5msa.crud.apps.dto.GetTerminalDto;
import com.sh8tel5msa.crud.common.auth.UserContext;
import com.sh8tel5msa.crud.common.logging.CorrelationIdContext;
import com.sh8tel5msa.crud.common.terminal.GetConnectionUrlRequestDto;
import com.sh8tel5msa.crud.common.terminal.TerminalService;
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
public class TerminalController {

    private final TerminalService terminalService;
    private final AppService appService;
    private final UserContext userContext;

    @Value("${terminal.service.server-url}")
    private String serverUrl;

    @GetMapping
    public GetTerminalDto getConnectionUrl(@PathVariable Integer appId) {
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

        return new GetTerminalDto(url);
    }
}
