package com.sh8tel5msa.crud.github;

import com.sh8tel5msa.crud.common.errors.GitHubValidationException;
import com.sh8tel5msa.crud.users.UserService;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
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
    public List<GetRepositoriesItemDto> getRepos(
        @RequestParam(name = "owner") String owner
    ) {
        try {
            return gitHubService
                .getUserRepositories(owner)
                .getBody()
                .repositories();
        } catch (WebClientResponseException e) {
            if (e.getStatusCode().is4xxClientError()) {
                // TODO: use actual error message
                throw new GitHubValidationException("GitHub App not installed");
            }

            throw e;
        }
    }

    @PostMapping("/installations")
    public void addInstallationToUser(@RequestBody AddInstallationDto request) {
        // TODO: Query github service to validate installtionId + return user info to save in db
        userService.addGithubInstallation(request.installationId());
    }
}
