package com.sh8tel5msa.crud.apps.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sh8tel5msa.crud.apps.App;
import com.sh8tel5msa.crud.apps.AppRepository;
import com.sh8tel5msa.crud.apps.AppType;
import com.sh8tel5msa.crud.apps.dto.CreateAppDto;
import com.sh8tel5msa.crud.apps.dto.EnvVarDto;
import com.sh8tel5msa.crud.common.auth.UserContext;
import com.sh8tel5msa.crud.common.kube.KubeService;
import com.sh8tel5msa.crud.common.pipeline.AppConfig;
import com.sh8tel5msa.crud.common.pipeline.DeployResponse;
import com.sh8tel5msa.crud.common.pipeline.DeployStatus;
import com.sh8tel5msa.crud.common.pipeline.PipelineService;
import com.sh8tel5msa.crud.github.GitHubService;
import com.sh8tel5msa.crud.users.User;
import com.sh8tel5msa.crud.users.UserRepository;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc(addFilters = false)
@ActiveProfiles("test")
@Transactional
class AppControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private AppRepository appRepository;

    @Autowired
    private UserRepository userRepository;

    @MockitoBean
    private GitHubService gitHubService;

    @MockitoBean
    private PipelineService pipelineService;

    @MockitoBean
    private KubeService kubeService;

    @MockitoBean
    private UserContext userContext;

    @TestConfiguration
    static class TestConfig {

        @Bean
        public ObjectMapper objectMapper() {
            return new ObjectMapper();
        }
    }

    private User testUser;

    @BeforeEach
    void setUp() {
        testUser = new User();
        testUser.setUsername("testuser");
        userRepository.save(testUser);
        when(userContext.getUsername()).thenReturn("testuser");
    }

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

        // when(gitHubService.verify(any(), any())).thenReturn(
        //     new VerifyResponse(true, null, "sha123", null, null, null)
        // );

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
    void deleteApp_ShouldDeleteFromDbAndKube() throws Exception {
        // Arrange
        App app = new App();
        app.setAppName("to-delete");
        app.setRepoUrl("url");
        app.setBranch("main");
        app.setAppType(AppType.SERVER);
        app.setUser(testUser);
        app = appRepository.save(app);

        doNothing()
            .when(kubeService)
            .deleteAppFromCluster(eq("apps"), eq("to-delete"));

        // Act & Assert
        mockMvc
            .perform(delete("/apps/" + app.getId()))
            .andExpect(status().isNoContent());

        assert appRepository.findById(app.getId()).isEmpty();
    }
}
