package com.sh8tel5msa.crud.github;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;
import org.springframework.web.service.annotation.PostExchange;

@HttpExchange(url = "${github.service.server-url}")
public interface GitHubService {
    @PostExchange("/internal/github/verify")
    ResponseEntity<VerifyResponseDto> verify(
        @RequestHeader("x-correlation-id") String correlationId,
        @RequestBody VerifyRequestDto request
    );

    @GetExchange("/internal/github/repositories")
    ResponseEntity<GetRepositoriesDto> getUserRepositories(
        @RequestParam(name = "owner") String owner
    );
}
