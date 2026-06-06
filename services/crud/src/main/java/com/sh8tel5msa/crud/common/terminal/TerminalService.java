package com.sh8tel5msa.crud.common.terminal;

import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.service.annotation.HttpExchange;
import org.springframework.web.service.annotation.PostExchange;

@HttpExchange(url = "${terminal.service.server-url}")
public interface TerminalService {
    @PostExchange("/token")
    GetConnectionUrlResponseDto getConnectionUrl(
        @RequestHeader("x-correlation-id") String correlationId,
        @RequestBody GetConnectionUrlRequestDto request
    );
}
