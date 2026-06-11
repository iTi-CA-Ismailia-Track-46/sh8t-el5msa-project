package com.sh8tel5msa.crud.github;

import com.sh8tel5msa.crud.common.errors.ErrorResponses;
import com.sh8tel5msa.crud.common.errors.GitHubValidationException;
import com.sh8tel5msa.crud.common.logging.CorrelationIdContext;
import com.sh8tel5msa.crud.github.dto.InternalGithubRepositoriesGet200ResponseRepositoriesInner;
import com.sh8tel5msa.crud.users.UserService;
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
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.reactive.function.client.WebClientResponseException;

@Slf4j
@RestController
@RequestMapping(value = "/github", produces = MediaType.APPLICATION_JSON_VALUE)
@RequiredArgsConstructor
@Tag(name = "GitHub", description = "Management of GitHub integration")
public class GitHubController {

    private final GitHubService gitHubService;
    private final UserService userService;

    @GetMapping("/repositories")
    @Operation(
        summary = "List all repositories",
        description = "Retrieves a list of all repositories accessible by the GitHub App installation."
    )
    @ApiResponses(
        value = {
            @ApiResponse(
                responseCode = "200",
                description = "Successfully retrieved repositories"
            ),
            @ApiResponse(
                responseCode = "400",
                description = "GitHub App not installed",
                content = @Content(
                    schema = @Schema(
                        implementation = ErrorResponses.GitHubValidationErrorResponse.class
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
    public List<
        InternalGithubRepositoriesGet200ResponseRepositoriesInner
    > getRepos() {
        var user = userService.getCurrentUser();
        log.atInfo()
            .setMessage("Fetching repositories for user")
            .addKeyValue("action", "get_repositories")
            .addKeyValue("user_id", user.getId())
            .log();

        try {
            log.atDebug()
                .setMessage("User GitHub details")
                .addKeyValue("user_id", user.getId())
                .addKeyValue("github_avatar_url", user.getGithubAvatarUrl())
                .addKeyValue("github_username", user.getGithubUsername())
                .log();

            if (user.getGithubInstallationId() == null) {
                log.atWarn()
                    .setMessage(
                        "GitHub App not installed or accessible for user"
                    )
                    .addKeyValue("action", "get_repositories_validation_failed")
                    .addKeyValue("user_id", user.getId())
                    .log();
                throw new GitHubValidationException("GitHub App not installed");
            }

            var repos = gitHubService
                .getUserRepositories(
                    CorrelationIdContext.getOrCreate(),
                    user.getGithubInstallationId()
                )
                .getBody()
                .getRepositories();

            log.atInfo()
                .setMessage("Successfully fetched repositories")
                .addKeyValue("action", "get_repositories_success")
                .addKeyValue("user_id", user.getId())
                .addKeyValue("repository_count", repos.size())
                .log();
            return repos;
        } catch (WebClientResponseException e) {
            log.atWarn()
                .setCause(e)
                .setMessage("Failed to fetch repositories from GitHub service")
                .addKeyValue("action", "get_repositories_failed")
                .addKeyValue("user_id", user.getId())
                .log();
            if (e.getStatusCode().is4xxClientError()) {
                // TODO: use actual error message
                log.atWarn()
                    .setMessage(
                        "GitHub App not installed or accessible for user"
                    )
                    .addKeyValue("action", "get_repositories_validation_failed")
                    .addKeyValue("user_id", user.getId())
                    .log();
                throw new GitHubValidationException("GitHub App not installed");
            }

            throw e;
        }
    }

    @PostMapping("/installations")
    @ResponseStatus(code = HttpStatus.CREATED)
    @Operation(
        summary = "Add GitHub App installation",
        description = "Connects a GitHub App installation to the user's account."
    )
    @ApiResponses(
        value = {
            @ApiResponse(
                responseCode = "201",
                description = "Successfully added installation"
            ),
            @ApiResponse(
                responseCode = "400",
                description = "GitHub App not installed",
                content = @Content(
                    schema = @Schema(
                        implementation = ErrorResponses.GitHubValidationErrorResponse.class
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
    public void addInstallationToUser(@RequestBody AddInstallationDto request) {
        var user = userService.getCurrentUser();
        log.atInfo()
            .setMessage("Processing GitHub installation for user")
            .addKeyValue("action", "add_github_installation")
            .addKeyValue("installation_id", request.installationId())
            .addKeyValue("user_id", user.getId())
            .log();

        try {
            var response = gitHubService.getUser(
                CorrelationIdContext.getOrCreate(),
                request.installationId()
            );

            var responseBody = response.getBody();

            userService.updateUserInfo(
                request.installationId(),
                responseBody.getUser().getName(),
                responseBody.getUser().getAvatarUrl().toString()
            );

            log.atInfo()
                .setMessage(
                    "Successfully processed GitHub installation for user"
                )
                .addKeyValue("action", "add_github_installation_success")
                .addKeyValue("installation_id", request.installationId())
                .addKeyValue("user_id", user.getId())
                .log();
        } catch (WebClientResponseException e) {
            log.atWarn()
                .setCause(e)
                .setMessage(
                    "Failed to get user from GitHub service for installation"
                )
                .addKeyValue("action", "add_github_installation_failed")
                .addKeyValue("installation_id", request.installationId())
                .log();
            if (e.getStatusCode().is4xxClientError()) {
                // TODO: use actual error message
                log.atWarn()
                    .setMessage(
                        "GitHub App not installed or accessible for installation"
                    )
                    .addKeyValue(
                        "action",
                        "add_github_installation_validation_failed"
                    )
                    .addKeyValue("installation_id", request.installationId())
                    .log();
                throw new GitHubValidationException("GitHub App not installed");
            }

            throw e;
        }
    }

    @GetMapping("/installations")
    @Operation(
        summary = "Get GitHub App installation",
        description = "Retrieves details about the user's GitHub App installation."
    )
    @ApiResponses(
        value = {
            @ApiResponse(
                responseCode = "200",
                description = "Successfully retrieved installation"
            ),
            @ApiResponse(
                responseCode = "401",
                description = "Unauthorized",
                content = @Content
            ),
        }
    )
    public GetInstallationDto getInstallation() {
        var user = userService.getCurrentUser();
        log.atInfo()
            .setMessage("Fetching GitHub installation for user")
            .addKeyValue("action", "get_github_installation")
            .addKeyValue("user_id", user.getId())
            .log();

        var installationId = user.getGithubInstallationId();
        if (installationId == null) {
            log.atWarn()
                .setMessage("No GitHub installation found for user")
                .addKeyValue("action", "get_github_installation_not_found")
                .addKeyValue("user_id", user.getId())
                .log();
            return new GetInstallationDto(null, null, null);
        }

        log.atDebug()
            .setMessage("User github username")
            .addKeyValue("action", "get_github_installation_debug")
            .addKeyValue("user_id", user.getId())
            .addKeyValue("github_username", user.getGithubUsername())
            .log();

        log.atInfo()
            .setMessage("Returning installation for user")
            .addKeyValue("action", "get_github_installation_success")
            .addKeyValue("installation_id", installationId)
            .addKeyValue("user_id", user.getId())
            .log();

        return new GetInstallationDto(
            installationId,
            user.getGithubUsername(),
            user.getGithubAvatarUrl()
        );
    }

    @DeleteMapping("/installations")
    @ResponseStatus(code = HttpStatus.NO_CONTENT)
    @Operation(
        summary = "Remove GitHub App installation",
        description = "Disconnects the GitHub App installation from the user's account."
    )
    @ApiResponses(
        value = {
            @ApiResponse(
                responseCode = "204",
                description = "Successfully removed installation"
            ),
            @ApiResponse(
                responseCode = "401",
                description = "Unauthorized",
                content = @Content
            ),
        }
    )
    public void removeInstallationFromUser() {
        var user = userService.getCurrentUser();
        log.atInfo()
            .setMessage("Removing GitHub installation for user")
            .addKeyValue("action", "remove_github_installation")
            .addKeyValue("user_id", user.getId())
            .log();

        try {
            userService.updateUserInfo(null, null, null);
            log.atInfo()
                .setMessage("Successfully removed GitHub installation for user")
                .addKeyValue("action", "remove_github_installation_success")
                .addKeyValue("user_id", user.getId())
                .log();
        } catch (Exception e) {
            log.atError()
                .setCause(e)
                .setMessage("Failed to remove GitHub installation for user")
                .addKeyValue("action", "remove_github_installation_failed")
                .addKeyValue("user_id", user.getId())
                .log();
            throw e;
        }
    }
}
