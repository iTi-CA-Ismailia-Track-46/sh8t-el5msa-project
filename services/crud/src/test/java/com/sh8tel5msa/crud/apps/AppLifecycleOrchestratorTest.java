package com.sh8tel5msa.crud.apps;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.sh8tel5msa.crud.apps.appdatabase.AppDatabase;
import com.sh8tel5msa.crud.apps.appdatabase.AppDatabaseRepository;
import com.sh8tel5msa.crud.apps.deployments.Deployment;
import com.sh8tel5msa.crud.apps.deployments.DeploymentOrchestrator;
import com.sh8tel5msa.crud.apps.deployments.DeploymentService;
import com.sh8tel5msa.crud.apps.deployments.TriggerType;
import com.sh8tel5msa.crud.common.pipeline.PipelineService;
import com.sh8tel5msa.crud.common.storage.StorageService;
import com.sh8tel5msa.crud.databases.DatabaseMapper;
import com.sh8tel5msa.crud.databases.DatabaseService;
import com.sh8tel5msa.crud.github.GitHubService;
import com.sh8tel5msa.crud.github.dto.InternalGithubVerifyPost200Response;
import java.util.ArrayList;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.ResponseEntity;

@ExtendWith(MockitoExtension.class)
class AppLifecycleOrchestratorTest {

    @Mock
    private AppService appService;

    @Mock
    private DatabaseService databaseService;

    @Mock
    private DeploymentService deploymentService;

    @Mock
    private StorageService storageService;

    @Mock
    private GitHubService gitHubService;

    @Mock
    private PipelineService pipelineService;

    @Mock
    private DeploymentOrchestrator deploymentOrchestrator;

    @Mock
    private AppDatabaseRepository appDatabaseRepository;

    @Mock
    private DatabaseMapper databaseMapper;

    @InjectMocks
    private AppLifecycleOrchestrator orchestrator;

    @Test
    void deleteApplication_ShouldDeleteFromPipelineAndDb() {
        App app = new App();
        app.setId(1);
        app.setAppName("test-app");
        app.setAppType(AppType.SERVER);
        when(appService.getApp(1)).thenReturn(app);

        orchestrator.deleteApplication(1);

        verify(pipelineService).deleteApp(any(), eq("test-app"), eq(true));
        verify(appService).deleteAppFromDb(1);
    }

    @Test
    void provisionNewApp_ShouldVerifyGitHubAndCreateAppAndStartDeployment() {
        App app = new App();
        app.setAppName("test-app");
        app.setRepoUrl("http://github.com/repo");
        app.setBranch("main");
        app.setAppType(AppType.SERVER);

        InternalGithubVerifyPost200Response verifyResponse =
            new InternalGithubVerifyPost200Response();
        verifyResponse.setCommitSha("sha");
        when(gitHubService.verify(any(), any())).thenReturn(
            ResponseEntity.of(Optional.of(verifyResponse))
        );
        when(appService.createApp(any(), any())).thenReturn(app);
        when(
            deploymentOrchestrator.startDeployment(
                any(),
                any(),
                any(),
                any(),
                any(),
                any()
            )
        ).thenReturn(new Deployment());

        orchestrator.provisionNewApp(app, new ArrayList<>());

        verify(gitHubService).verify(any(), any());
        verify(appService).createApp(eq(app), any());
        verify(deploymentOrchestrator).startDeployment(
            eq(app),
            eq(TriggerType.INITIAL),
            eq("sha"),
            any(),
            any(),
            any()
        );
    }

    @Test
    void connectDatabaseToApp_ShouldAddEnvVarsAndTriggerDeployment() {
        // Arrange
        App app = new App();
        app.setId(1);
        app.setAppName("test-app");

        com.sh8tel5msa.crud.databases.DatabaseInstance db =
            new com.sh8tel5msa.crud.databases.DatabaseInstance();
        db.setId(2);
        db.setDbName("target-db");
        db.setUsername("u_db");
        db.setPassword("p_db");
        db.setHost("localhost");
        db.setPort(5432);

        when(appService.getApp(1)).thenReturn(app);
        when(databaseService.getDatabase(2)).thenReturn(db);
        when(deploymentService.getLatestDeployment(1)).thenReturn(
            new Deployment()
        );

        // Act
        orchestrator.connectDatabaseToApp(1, 2, "MYDB");

        // Assert
        verify(appDatabaseRepository).save(any());
        verify(deploymentOrchestrator).startDeployment(
            eq(app),
            eq(TriggerType.CONFIG_CHANGE),
            any(),
            any(),
            any(),
            any()
        );
        assertThat(app.getEnvVars()).anyMatch(
            ev ->
                ev.getName().equals("MYDB_DB_USER") &&
                ev.getValue().equals("u_db")
        );
    }

    @Test
    void disconnectDatabaseFromApp_ShouldRemoveEnvVarsAndTriggerDeployment() {
        // Arrange
        App app = new App();
        app.setId(1);
        app.setAppName("test-app");

        AppDatabase ad = new AppDatabase();
        ad.setAlias("MYDB");

        com.sh8tel5msa.crud.apps.envvars.EnvVar ev =
            new com.sh8tel5msa.crud.apps.envvars.EnvVar();
        ev.setName("MYDB_DB_USER");
        app.addEnvVar(ev);

        when(appService.getApp(1)).thenReturn(app);
        when(appDatabaseRepository.findByAppIdAndDbId(1, 2)).thenReturn(
            Optional.of(ad)
        );
        when(deploymentService.getLatestDeployment(1)).thenReturn(
            new Deployment()
        );

        // Act
        orchestrator.disconnectDatabaseFromApp(1, 2);

        // Assert
        verify(appDatabaseRepository).delete(ad);
        verify(deploymentOrchestrator).startDeployment(
            eq(app),
            eq(TriggerType.CONFIG_CHANGE),
            any(),
            any(),
            any(),
            any()
        );
        assertThat(app.getEnvVars()).noneMatch(e ->
            e.getName().startsWith("MYDB")
        );
    }
}
