package com.sh8tel5msa.crud.apps.deployments;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

import com.sh8tel5msa.crud.apps.App;
import com.sh8tel5msa.crud.apps.AppMapper;
import com.sh8tel5msa.crud.apps.AppService;
import com.sh8tel5msa.crud.apps.AppType;
import com.sh8tel5msa.crud.common.pipeline.DeployResponse;
import com.sh8tel5msa.crud.common.pipeline.DeployStatus;
import com.sh8tel5msa.crud.common.pipeline.PipelineService;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

@ExtendWith(MockitoExtension.class)
class DeploymentOrchestratorTest {

    @Mock
    private DeploymentService deploymentService;

    @Mock
    private AppService appService;

    @Mock
    private PipelineService pipelineService;

    @Mock
    private AppMapper appMapper;

    @Mock
    private ObjectMapper objectMapper;

    @InjectMocks
    private DeploymentOrchestrator orchestrator;

    @SuppressWarnings("unchecked")
	@Test
    void rollbackDeployment_ShouldTriggerDeploymentWithOldTag()
        throws Exception {
        App app = new App();
        app.setId(1);
        app.setAppName("app1");
        app.setAppType(AppType.SERVER);

        Deployment oldDeployment = new Deployment();
        oldDeployment.setId(10);
        oldDeployment.setImageTag("old-tag");
        oldDeployment.setCommitSha("old-sha");
        oldDeployment.setEnvSnapshot("[]");

        when(deploymentService.getDeployment(1, 10)).thenReturn(oldDeployment);
        when(appService.getApp(1)).thenReturn(app);

        when(
            objectMapper.readValue(eq("[]"), any(TypeReference.class))
        ).thenReturn(List.of());

        when(pipelineService.deploy(any(), any())).thenReturn(
            new DeployResponse("job-1", new DeployStatus.Building())
        );

        when(
            deploymentService.createDeployment(
                anyInt(),
                any(),
                any(),
                any(),
                any(),
                any(),
                any(),
                any(),
                any(),
                any()
            )
        ).thenReturn(new Deployment());

        orchestrator.rollbackDeployment(1, 10);

        verify(pipelineService).deploy(any(), any());
        verify(appService).applyEnvVarSnapshot(eq(app), any());
    }
}
