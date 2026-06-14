package com.sh8tel5msa.crud.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sh8tel5msa.crud.apps.App;
import com.sh8tel5msa.crud.apps.AppRepository;
import com.sh8tel5msa.crud.apps.AppType;
import com.sh8tel5msa.crud.apps.appdatabase.AppDatabase;
import com.sh8tel5msa.crud.apps.appdatabase.AppDatabaseRepository;
import com.sh8tel5msa.crud.apps.deployments.BuildStatus;
import com.sh8tel5msa.crud.apps.deployments.Deployment;
import com.sh8tel5msa.crud.apps.deployments.DeploymentRepository;
import com.sh8tel5msa.crud.apps.deployments.TriggerType;
import com.sh8tel5msa.crud.apps.dto.CreateAppDto;
import com.sh8tel5msa.crud.common.pipeline.AppConfig;
import com.sh8tel5msa.crud.databases.DatabaseInstance;
import com.sh8tel5msa.crud.databases.DatabaseRepository;
import com.sh8tel5msa.crud.github.GitHubService;
import com.sh8tel5msa.crud.github.dto.InternalGithubVerifyPost200Response;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;

class PostgresIntegrityIntegrationTest extends BaseIntegrationTest {

    @Autowired
    private AppRepository appRepository;

    @Autowired
    private DeploymentRepository deploymentRepository;

    @Autowired
    private AppDatabaseRepository appDatabaseRepository;

    @Autowired
    private DatabaseRepository databaseInstanceRepository;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private GitHubService gitHubService;

    @Test
    @WithMockUser(username = "testuser")
    @Transactional
    void appName_ShouldBeUniquePerDatabase() throws Exception {
        // Arrange
        App app = new App();
        app.setAppName("unique-app");
        app.setAppType(AppType.SERVER);
        app.setUser(testUser);
        appRepository.save(app);

        var serverConfig = new AppConfig.ServerConfig(
            8080,
            "Dockerfile",
            "https://github.com/repo",
            "main",
            null,
            "."
        );
        var duplicateReq = new CreateAppDto(
            "unique-app",
            AppType.SERVER,
            List.of(),
            serverConfig
        );

        // Mock GitHub to allow request to reach AppService.createApp
        var githubResponse = new InternalGithubVerifyPost200Response();
        githubResponse.setCommitSha("sha123");
        when(gitHubService.verify(any(), any())).thenReturn(
            ResponseEntity.ok(githubResponse)
        );

        // Act & Assert
        mockMvc
            .perform(
                post("/apps")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(duplicateReq))
            )
            .andExpect(status().isConflict());
    }

    @Test
    @Transactional
    void deployment_EnvSnapshot_ShouldStoreAndRetrieveJsonbCorrectly() {
        // Arrange
        App app = new App();
        app.setAppName("jsonb-app");
        app.setAppType(AppType.SERVER);
        app.setUser(testUser);
        app = appRepository.saveAndFlush(app);

        String jsonContent =
            "{\"KEY1\": \"VAL1\", \"NESTED\": {\"K2\": \"V2\"}}";

        Deployment deployment = new Deployment();
        deployment.setApp(app);
        deployment.setJobName("jsonb-job");
        deployment.setStatus(BuildStatus.SUCCESS);
        deployment.setTriggeredBy(TriggerType.INITIAL);
        deployment.setEnvSnapshot(jsonContent);

        deployment = deploymentRepository.saveAndFlush(deployment);

        // Act
        Deployment retrieved = deploymentRepository
            .findById(deployment.getId())
            .orElseThrow();

        // Assert
        assertThat(retrieved.getEnvSnapshot()).isEqualTo(jsonContent);
    }

    @Test
    @Transactional
    void deletingApp_ShouldCascadeDeleteDeployments() {
        // Arrange
        App app = new App();
        app.setAppName("cascade-app");
        app.setAppType(AppType.SERVER);
        app.setUser(testUser);

        Deployment d = new Deployment();
        d.setJobName("cascade-job");
        d.setStatus(BuildStatus.SUCCESS);
        d.setTriggeredBy(TriggerType.INITIAL);

        app.addDeployment(d);
        app = appRepository.saveAndFlush(app);

        // Act
        Integer appId = app.getId();
        appRepository.delete(app);
        appRepository.flush();

        // Assert
        assertThat(appRepository.findById(appId)).isEmpty();
        assertThat(
            deploymentRepository.findFirstByJobNameOrderByCreatedAtDesc(
                "cascade-job"
            )
        ).isEmpty();
    }

    @Test
    @Transactional
    void deletingApp_ShouldCascadeDeleteAppDatabases() {
        // Arrange
        App app = new App();
        app.setAppName("cascade-db-app");
        app.setAppType(AppType.SERVER);
        app.setUser(testUser);
        app = appRepository.saveAndFlush(app);

        DatabaseInstance db = new DatabaseInstance();
        db.setDbName("test-db");
        db.setUser(testUser);
        db.setPassword("p_db");
        db = databaseInstanceRepository.saveAndFlush(db);

        AppDatabase appDatabase = new AppDatabase();
        appDatabase.setApp(app);
        appDatabase.setDb(db);
        appDatabase.setAlias("my-db");

        app.addAppDatabase(appDatabase);
        app = appRepository.saveAndFlush(app);
        Integer appDatabaseId = app
            .getAppDatabases()
            .stream()
            .findFirst()
            .get()
            .getId();

        // Act
        Integer appId = app.getId();
        appRepository.delete(app);
        appRepository.flush();

        // Assert
        assertThat(appRepository.findById(appId)).isEmpty();
        assertThat(appDatabaseRepository.findById(appDatabaseId)).isEmpty();
    }
}
