package com.sh8tel5msa.crud.github;

import com.sh8tel5msa.crud.github.dto.InternalGithubReportPost200Response;
import com.sh8tel5msa.crud.github.dto.InternalGithubReportPostRequest;
import com.sh8tel5msa.crud.github.dto.InternalGithubRepositoriesGet200Response;
import com.sh8tel5msa.crud.github.dto.InternalGithubUserGet200Response;
import com.sh8tel5msa.crud.github.dto.InternalGithubVerifyPost200Response;
import com.sh8tel5msa.crud.github.dto.InternalGithubVerifyPostRequest;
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
    ResponseEntity<InternalGithubVerifyPost200Response> verify(
        @RequestHeader("x-correlation-id") String correlationId,
        @RequestBody InternalGithubVerifyPostRequest request
    );

    @GetExchange("/internal/github/repositories")
    ResponseEntity<
        InternalGithubRepositoriesGet200Response
    > getUserRepositories(
        @RequestHeader("x-correlation-id") String correlationId,
        @RequestParam(name = "installationId") String installationId
    );

    @GetExchange("/internal/github/user")
    ResponseEntity<InternalGithubUserGet200Response> getUser(
        @RequestHeader("x-correlation-id") String correlationId,
        @RequestParam(name = "installationId") String installationId
    );

    @PostExchange("/internal/github/github/report")
    ResponseEntity<InternalGithubReportPost200Response> submitReport(
        @RequestHeader("x-correlation-id") String correlationId,
        @RequestBody InternalGithubReportPostRequest request
    );
}
