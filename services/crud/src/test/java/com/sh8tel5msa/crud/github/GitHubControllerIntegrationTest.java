package com.sh8tel5msa.crud.github;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sh8tel5msa.crud.github.dto.InternalGithubRepositoriesGet200Response;
import com.sh8tel5msa.crud.github.dto.InternalGithubRepositoriesGet200ResponseRepositoriesInner;
import com.sh8tel5msa.crud.github.dto.InternalGithubUserGet200Response;
import com.sh8tel5msa.crud.github.dto.InternalGithubUserGet200ResponseUser;
import com.sh8tel5msa.crud.integration.BaseIntegrationTest;
import com.sh8tel5msa.crud.users.UserService;
import java.net.URI;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

class GitHubControllerIntegrationTest extends BaseIntegrationTest {

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserService userService;

    @MockitoBean
    private GitHubService gitHubService;

    @Test
    @WithMockUser(username = "testuser")
    void getRepos_WhenInstalled_ShouldReturnList() throws Exception {
        testUser.setGithubInstallationId("inst-123");
        userRepository.saveAndFlush(testUser);

        InternalGithubRepositoriesGet200Response resp =
            new InternalGithubRepositoriesGet200Response();
        var repo =
            new InternalGithubRepositoriesGet200ResponseRepositoriesInner();
        repo.setRepoUrl(URI.create("https://github.com/repo-1"));
        resp.setRepositories(List.of(repo));

        when(gitHubService.getUserRepositories(any(), any())).thenReturn(
            ResponseEntity.ok(resp)
        );

        mockMvc
            .perform(get("/github/repositories"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(1))
            .andExpect(
                jsonPath("$[0].repoUrl").value("https://github.com/repo-1")
            );
    }

    @Test
    @WithMockUser(username = "testuser")
    void addInstallation_ShouldUpdateUser() throws Exception {
        AddInstallationDto req = new AddInstallationDto("inst-456");

        InternalGithubUserGet200Response githubUser =
            new InternalGithubUserGet200Response();
        var userDetail = new InternalGithubUserGet200ResponseUser();
        userDetail.setName("gh-user");
        userDetail.setAvatarUrl(URI.create("http://avatar.url"));
        githubUser.setUser(userDetail);

        when(gitHubService.getUser(any(), any())).thenReturn(
            ResponseEntity.ok(githubUser)
        );

        mockMvc
            .perform(
                post("/github/installations")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(req))
            )
            .andExpect(status().isCreated());

        var updatedUser = userRepository
            .findById(testUser.getId())
            .orElseThrow();
        assert "inst-456".equals(updatedUser.getGithubInstallationId());
        assert "gh-user".equals(updatedUser.getGithubUsername());
    }

    @Test
    @WithMockUser(username = "testuser")
    void getInstallation_ShouldReturnDetails() throws Exception {
        testUser.setGithubInstallationId("inst-789");
        testUser.setGithubUsername("gh-name");
        userRepository.saveAndFlush(testUser);

        mockMvc
            .perform(get("/github/installations"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.installationId").value("inst-789"))
            .andExpect(jsonPath("$.username").value("gh-name"));
    }

    @Test
    @WithMockUser(username = "testuser")
    void getRepos_WhenGitHubReturnsError_ShouldReturnBadRequest()
        throws Exception {
        testUser.setGithubInstallationId("inst-error");
        userRepository.saveAndFlush(testUser);

        when(gitHubService.getUserRepositories(any(), any())).thenThrow(
            new com.sh8tel5msa.crud.common.errors.GitHubValidationException(
                "Invalid token"
            )
        );

        mockMvc
            .perform(get("/github/repositories"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.detail").value("Invalid token"));
    }

    @Test
    @WithMockUser(username = "testuser")
    void removeInstallation_ShouldClearUserFields() throws Exception {
        testUser.setGithubInstallationId("to-remove");
        userRepository.saveAndFlush(testUser);

        mockMvc
            .perform(delete("/github/installations"))
            .andExpect(status().isNoContent());

        var updatedUser = userRepository
            .findById(testUser.getId())
            .orElseThrow();
        assert updatedUser.getGithubInstallationId() == null;
    }
}
