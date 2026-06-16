package com.sh8tel5msa.crud.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sh8tel5msa.crud.apps.AppRepository;
import com.sh8tel5msa.crud.apps.AppType;
import com.sh8tel5msa.crud.apps.deployments.DeploymentOrchestrator;
import com.sh8tel5msa.crud.apps.dto.CreateAppDto;
import com.sh8tel5msa.crud.apps.dto.EnvVarDto;
import com.sh8tel5msa.crud.common.pipeline.AppConfig;
import com.sh8tel5msa.crud.common.pipeline.PipelineService;
import com.sh8tel5msa.crud.databases.CreateDatabaseDto;
import com.sh8tel5msa.crud.databases.DatabaseRepository;
import com.sh8tel5msa.crud.databases.DatabaseType;
import com.sh8tel5msa.crud.github.GitHubService;
import com.sh8tel5msa.crud.github.dto.InternalGithubVerifyPost400Response;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.web.reactive.function.client.WebClientResponseException;

@SpringBootTest
@AutoConfigureMockMvc(addFilters = false)
@ActiveProfiles("test")
@Import(BaseIntegrationTest.TestConfig.class)
class ResilienceIntegrationTest extends BaseIntegrationTest {

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private AppRepository appRepository;

    @Autowired
    private DatabaseRepository databaseRepository;

    @MockitoBean
    private GitHubService gitHubService;

    @MockitoBean
    private PipelineService pipelineService;

    @MockitoBean
    private DeploymentOrchestrator deploymentOrchestrator;

    @Test
    @WithMockUser(username = "testuser")
    void createDatabase_WhenKubeFails_ShouldNotSaveToDb() throws Exception {
        String dbName = "fail-db-" + java.util.UUID.randomUUID();
        // Arrange
        var request = new CreateDatabaseDto(DatabaseType.POSTGRES, dbName);
        doThrow(new RuntimeException("Kube cluster unreachable"))
            .when(pipelineService)
            .createDatabase(any(), any());

        // Act & Assert
        mockMvc
            .perform(
                post("/databases")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(request))
            )
            .andExpect(status().isInternalServerError());

        assert !databaseRepository.existsByDbName(dbName);
    }

    @Test
    @WithMockUser(username = "testuser")
    void provisionApp_WhenGitHubVerifyFails_ShouldRollbackAppRecord()
        throws Exception {
        String appName = "fail-app-" + java.util.UUID.randomUUID();
        System.out.println(
            "DEBUG: Testing appName=" +
                appName +
                " for user=" +
                userContext.getUsername()
        );
        System.out.println("DEBUG: User count=" + userRepository.count());
        System.out.println("DEBUG: App count=" + appRepository.count());

        // Arrange
        var serverConfig = new AppConfig.ServerConfig(
            8080,
            "Dockerfile",
            "https://github.com/fail/repo",
            "main",
            null,
            "."
        );
        var req = new CreateAppDto(
            appName,
            AppType.SERVER,
            List.of(new EnvVarDto("K", "V", false)),
            serverConfig
        );

        InternalGithubVerifyPost400Response errorResponse =
            new InternalGithubVerifyPost400Response("Invalid repo");

        WebClientResponseException rawEx = WebClientResponseException.create(
            HttpStatus.BAD_REQUEST.value(),
            "Bad Request",
            null,
            null,
            null
        );

        WebClientResponseException spiedEx = Mockito.spy(rawEx);
        Mockito.doReturn(errorResponse)
            .when(spiedEx)
            .getResponseBodyAs(InternalGithubVerifyPost400Response.class);

        when(gitHubService.verify(any(), any())).thenThrow(spiedEx);

        // Act & Assert
        var result = mockMvc
            .perform(
                post("/apps")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(req))
            )
            .andReturn();

        System.out.println(
            "DEBUG: Response Status=" + result.getResponse().getStatus()
        );
        System.out.println(
            "DEBUG: Response Body=" + result.getResponse().getContentAsString()
        );

        if (result.getResponse().getStatus() == 409) {
            System.out.println(
                "DEBUG: App already exists in DB? " +
                    appRepository.existsByAppName(appName)
            );
        }

        assert result.getResponse().getStatus() == 400;
        assert !appRepository.existsByAppName(appName);
    }

    @Test
    @WithMockUser(username = "testuser")
    void provisionApp_WhenDeploymentFails_ShouldRollbackEverything()
        throws Exception {
        String appName = "rollback-app-" + java.util.UUID.randomUUID();
        System.out.println("DEBUG: Testing rollback appName=" + appName);

        // Arrange
        var serverConfig = new AppConfig.ServerConfig(
            8080,
            "Dockerfile",
            "https://github.com/ok/repo",
            "main",
            null,
            "."
        );
        var req = new CreateAppDto(
            appName,
            AppType.SERVER,
            List.of(),
            serverConfig
        );

        // GitHub OK
        var githubResponse =
            new com.sh8tel5msa.crud.github.dto.InternalGithubVerifyPost200Response();
        githubResponse.setCommitSha("sha123");
        githubResponse.setCommitMessage("msg");
        githubResponse.setAuthorName("author");
        when(gitHubService.verify(any(), any())).thenReturn(
            org.springframework.http.ResponseEntity.ok(githubResponse)
        );

        // Deployment FAILS
        when(
            deploymentOrchestrator.startDeployment(
                any(),
                any(),
                any(),
                any(),
                any(),
                any()
            )
        ).thenThrow(new RuntimeException("Pipeline service down"));

        // Act & Assert
        mockMvc
            .perform(
                post("/apps")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(req))
            )
            .andExpect(status().isInternalServerError());

        // Verify rollback
        boolean exists = appRepository.existsByAppName(appName);
        System.out.println("DEBUG: Rollback check: App exists=" + exists);
        assertThat(exists).isEqualTo(false);
    }
}
