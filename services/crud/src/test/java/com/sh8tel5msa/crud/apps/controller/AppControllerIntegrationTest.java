package com.sh8tel5msa.crud.apps.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sh8tel5msa.crud.apps.App;
import com.sh8tel5msa.crud.apps.AppRepository;
import com.sh8tel5msa.crud.apps.AppType;
import com.sh8tel5msa.crud.apps.deployments.BuildStatus;
import com.sh8tel5msa.crud.apps.deployments.Deployment;
import com.sh8tel5msa.crud.apps.deployments.DeploymentRepository;
import com.sh8tel5msa.crud.apps.deployments.TriggerType;
import com.sh8tel5msa.crud.apps.dto.CreateAppDto;
import com.sh8tel5msa.crud.apps.dto.EnvVarDto;
import com.sh8tel5msa.crud.apps.dto.UpdateAppDto;
import com.sh8tel5msa.crud.common.kube.KubeService;
import com.sh8tel5msa.crud.common.pipeline.AppConfig;
import com.sh8tel5msa.crud.common.pipeline.DeployResponse;
import com.sh8tel5msa.crud.common.pipeline.DeployStatus;
import com.sh8tel5msa.crud.common.pipeline.PipelineService;
import com.sh8tel5msa.crud.github.GitHubService;
import com.sh8tel5msa.crud.github.dto.InternalGithubVerifyPost200Response;
import com.sh8tel5msa.crud.integration.BaseIntegrationTest;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

class AppControllerIntegrationTest extends BaseIntegrationTest {

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private AppRepository appRepository;

    @Autowired
    private DeploymentRepository deploymentRepository;

    @MockitoBean
    private GitHubService gitHubService;

    @MockitoBean
    private PipelineService pipelineService;

    @MockitoBean
    private KubeService kubeService;

    @Test
    @WithMockUser(username = "testuser")
    void createApp_ShouldCreateAppAndStartDeployment() throws Exception {
        // Arrange
        var serverConfig = new AppConfig.ServerConfig(
            8080,
            "Dockerfile",
            "https://github.com/test/repo",
            "main",
            null,
            "."
        );
        var req = new CreateAppDto(
            "test-app",
            AppType.SERVER,
            List.of(new EnvVarDto("KEY", "VALUE", false)),
            serverConfig
        );

        InternalGithubVerifyPost200Response githubResponse =
            new InternalGithubVerifyPost200Response();
        githubResponse.setCommitSha("sha123");
        githubResponse.setCommitMessage("initial commit");
        githubResponse.setAuthorName("test-user");

        when(gitHubService.verify(any(), any())).thenReturn(
            ResponseEntity.ok(githubResponse)
        );

        when(pipelineService.deploy(any(), any())).thenReturn(
            new DeployResponse("job-123", new DeployStatus.Building())
        );

        // Act & Assert
        mockMvc
            .perform(
                post("/apps")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(req))
            )
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.app.appName").value("test-app"))
            .andExpect(jsonPath("$.deployment.jobName").value("job-123"))
            .andExpect(
                jsonPath("$.deployment.initialStatus").value("BUILDING")
            );
    }

    @Test
    @WithMockUser(username = "testuser")
    void createStaticApp_ShouldCreateAppAndStartDeployment() throws Exception {
        // Arrange
        var staticConfig = new AppConfig.StaticConfig(
            "npm run build",
            "dist",
            "https://github.com/test/static-repo",
            "main",
            null,
            "."
        );
        var req = new CreateAppDto(
            "static-app",
            AppType.STATIC,
            List.of(),
            staticConfig
        );

        InternalGithubVerifyPost200Response githubResponse =
            new InternalGithubVerifyPost200Response();
        githubResponse.setCommitSha("sha456");
        githubResponse.setCommitMessage("static commit");
        githubResponse.setAuthorName("static-user");

        when(gitHubService.verify(any(), any())).thenReturn(
            ResponseEntity.ok(githubResponse)
        );

        when(pipelineService.deploy(any(), any())).thenReturn(
            new DeployResponse("job-static", new DeployStatus.Building())
        );

        // Act & Assert
        mockMvc
            .perform(
                post("/apps")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(req))
            )
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.app.appName").value("static-app"))
            .andExpect(jsonPath("$.deployment.jobName").value("job-static"));

       var appInDb = appRepository
            .findAll()
            .stream()
            .filter(a -> a.getAppName().equals("static-app"))
            .findFirst()
            .orElseThrow();

        assert appInDb.getAppType() == AppType.STATIC;
        assert "dist".equals(appInDb.getOutDir());
    }

    @Test
    @WithMockUser(username = "testuser")
    void getApps_ShouldReturnList() throws Exception {
        // Arrange
        App app = new App();
        app.setAppName("list-app");
        app.setAppType(AppType.SERVER);
        app.setUser(testUser);
        appRepository.saveAndFlush(app);

        // Act & Assert
        mockMvc
            .perform(get("/apps"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(1))
            .andExpect(jsonPath("$[0].appName").value("list-app"));
    }

    @Test
    @WithMockUser(username = "testuser")
    void getAppDetails_ShouldReturnDetails() throws Exception {
        // Arrange
        App app = new App();
        app.setAppName("details-app-" + java.util.UUID.randomUUID());
        app.setAppType(AppType.SERVER);
        app.setUser(testUser);
        app = appRepository.saveAndFlush(app);

        Deployment d = new Deployment();
        d.setApp(app);
        d.setJobName("job-det");
        d.setStatus(BuildStatus.SUCCESS);
        d.setTriggeredBy(TriggerType.INITIAL);
        d.setCommitSha("sha-det");
        deploymentRepository.saveAndFlush(d);

        // Act & Assert
        mockMvc
            .perform(get("/apps/" + app.getId()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.app.appName").exists())
            .andExpect(jsonPath("$.deployment.commitSha").value("sha-det"));
    }

    @Test
    @WithMockUser(username = "testuser")
    void updateApp_ShouldUpdateAndReturn() throws Exception {
        // Arrange
        App app = new App();
        app.setAppName("update-app-" + java.util.UUID.randomUUID());
        app.setAppType(AppType.SERVER);
        app.setUser(testUser);
        app.setBranch("old");
        app = appRepository.saveAndFlush(app);

        var updateReq = new UpdateAppDto(
            "new-branch",
            ".",
            null,
            8081,
            "Dockerfile",
            null,
            null
        );

        // Act & Assert
        mockMvc
            .perform(
                patch("/apps/" + app.getId())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(updateReq))
            )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.appConfig.gitBranch").value("new-branch"));

        var updatedInDb = appRepository.findById(app.getId()).orElseThrow();
        assertThat(updatedInDb.getBranch()).isEqualTo("new-branch");
    }

    @Test
    @WithMockUser(username = "testuser")
    void deleteApp_ShouldDeleteFromDbAndPipeline() throws Exception {
        // Arrange
        App app = new App();
        app.setAppName("to-delete");
        app.setRepoUrl("https://github.com/test/repo");
        app.setBranch("main");
        app.setAppType(AppType.SERVER);
        app.setUser(testUser);
        app = appRepository.saveAndFlush(app);

        doNothing()
            .when(pipelineService)
            .deleteApp(any(), eq("to-delete"), eq(true));

        // Act & Assert
        mockMvc
            .perform(delete("/apps/" + app.getId()))
            .andExpect(status().isNoContent());

        assert appRepository.findById(app.getId()).isEmpty();
    }
}
