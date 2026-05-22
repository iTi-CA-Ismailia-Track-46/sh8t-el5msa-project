package com.sh8tel5msa.crud.common.github;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.service.annotation.HttpExchange;
import org.springframework.web.service.annotation.PostExchange;

@HttpExchange(url = "${github.service.server-url}")
public interface GitHubService {
    @PostExchange("/internal/github/verify")
    // ResponseEntity does not throw on 4xx errors
    ResponseEntity<VerifyResponse> verify(
        @RequestHeader("x-correlation-id") String correlationId,
        @RequestBody VerifyRequest request
    );
}
