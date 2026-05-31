package com.sh8tel5msa.crud.github;

import com.sh8tel5msa.crud.common.errors.GitHubValidationException;
import com.sh8tel5msa.crud.common.logging.CorrelationIdContext;
import com.sh8tel5msa.crud.users.UserService;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.reactive.function.client.WebClientResponseException;

@Slf4j
@RestController
@RequestMapping(value = "/github", produces = MediaType.APPLICATION_JSON_VALUE)
@RequiredArgsConstructor
public class GitHubController {

    private final GitHubService gitHubService;
    private final UserService userService;

    @GetMapping("/repositories")
    public List<GetRepositoriesItemDto> getRepos() {
        var user = userService.getCurrentUser();
        log.info("Fetching repositories for user {}", user.getId());

        try {
            log.debug("User github avatar url: {}", user.getGithubAvatarUrl());
            log.debug("User github username: {}", user.getGithubUsername());

            if (user.getGithubInstallationId() == null) {
                log.warn(
                    "GitHub App not installed or accessible for user {}",
                    user.getId()
                );
                throw new GitHubValidationException("GitHub App not installed");
            }

            var repos = gitHubService
                .getUserRepositories(
                    CorrelationIdContext.getOrCreate(),
                    user.getGithubInstallationId()
                )
                .getBody()
                .repositories();

            log.info(
                "Successfully fetched {} repositories for user {}",
                repos.size(),
                user.getId()
            );
            return repos;
        } catch (WebClientResponseException e) {
            log.warn(
                "Failed to fetch repositories from GitHub service for user {}",
                user.getId(),
                e
            );
            if (e.getStatusCode().is4xxClientError()) {
                // TODO: use actual error message
                log.warn(
                    "GitHub App not installed or accessible for user {}",
                    user.getId()
                );
                throw new GitHubValidationException("GitHub App not installed");
            }

            throw e;
        }
    }

    @PostMapping("/installations")
    public void addInstallationToUser(@RequestBody AddInstallationDto request) {
        var user = userService.getCurrentUser();
        log.info(
            "Processing GitHub installation with ID {} for user {}",
            request.installationId(),
            user.getId()
        );

        try {
            ResponseEntity<GetUserResponseDto> response = gitHubService.getUser(
                CorrelationIdContext.getOrCreate(),
                request.installationId()
            );

            var responseBody = response.getBody();

            userService.updateUserInfo(
                request.installationId(),
                responseBody.user().name(),
                responseBody.user().avatarUrl()
            );

            log.info(
                "Successfully processed GitHub installation {} for user {}",
                request.installationId(),
                user.getId()
            );
        } catch (WebClientResponseException e) {
            log.warn(
                "Failed to get user from GitHub service for installation {}",
                request.installationId(),
                e
            );
            if (e.getStatusCode().is4xxClientError()) {
                // TODO: use actual error message
                log.warn(
                    "GitHub App not installed or accessible for installation {}",
                    request.installationId()
                );
                throw new GitHubValidationException("GitHub App not installed");
            }

            throw e;
        }
    }

    @GetMapping("/installations")
    public GetInstallationDto getInstallation() {
        var user = userService.getCurrentUser();
        log.info("Fetching GitHub installation for user {}", user.getId());

        var installationId = user.getGithubInstallationId();
        if (installationId == null) {
            log.warn("No GitHub installation found for user {}", user.getId());
            return new GetInstallationDto(null, null, null);
        }

        log.debug("User github username: {}", user.getGithubUsername());
        log.info(
            "Returning installation {} for user {}",
            installationId,
            user.getId()
        );

        return new GetInstallationDto(
            installationId,
            user.getGithubUsername(),
            user.getGithubAvatarUrl()
        );
    }

    @DeleteMapping("/installations")
    public void removeInstallationFromUser() {
        log.info("Removing GitHub installation for user");

        try {
            userService.updateUserInfo(null, null, null);
            log.info("Successfully removed GitHub installation for user {}");
        } catch (Exception e) {
            log.error("Failed to remove GitHub installation for user {}", e);
            throw e;
        }
    }
}
