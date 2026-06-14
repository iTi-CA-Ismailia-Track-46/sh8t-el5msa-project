package com.sh8tel5msa.crud.apps.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sh8tel5msa.crud.apps.App;
import com.sh8tel5msa.crud.apps.AppRepository;
import com.sh8tel5msa.crud.apps.AppType;
import com.sh8tel5msa.crud.apps.deployments.BuildStatus;
import com.sh8tel5msa.crud.apps.deployments.Deployment;
import com.sh8tel5msa.crud.apps.deployments.DeploymentOrchestrator;
import com.sh8tel5msa.crud.apps.deployments.DeploymentRepository;
import com.sh8tel5msa.crud.apps.deployments.TriggerType;
import com.sh8tel5msa.crud.apps.dto.InternalDeployRequestDto;
import com.sh8tel5msa.crud.integration.BaseIntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

class InternalAppControllerIntegrationTest extends BaseIntegrationTest {

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private AppRepository appRepository;

    @Autowired
    private DeploymentRepository deploymentRepository;

    @MockitoBean
    private DeploymentOrchestrator deploymentOrchestrator;

    private App testApp;
    private Deployment testDeployment;

    @BeforeEach
    void setUp() {
        testApp = new App();
        testApp.setAppName("internal-app");
        testApp.setRepoUrl("https://github.com/test/internal");
        testApp.setBranch("main");
        testApp.setAppType(AppType.SERVER);
        testApp.setUser(testUser);
        testApp = appRepository.save(testApp);

        testDeployment = new Deployment();
        testDeployment.setJobName("job-123");
        testDeployment.setApp(testApp);
        testDeployment.setStatus(BuildStatus.BUILDING);
        testDeployment.setCommitSha("sha123");
        testDeployment.setTriggeredBy(TriggerType.INITIAL);
        testDeployment = deploymentRepository.save(testDeployment);
    }

    @Test
    void updateDeploymentStatus_ShouldUpdateAppAndDeployment()
        throws Exception {
        // ... (existing test code)
    }

    @Test
    void deploy_ShouldTriggerRedeployForAllMatchingApps() throws Exception {
        // Arrange
        var request = new InternalDeployRequestDto(
            "https://github.com/test/internal",
            "main",
            "sha-new",
            "new msg",
            "author",
            "avatar"
        );

        when(
            deploymentOrchestrator.startDeployment(
                any(),
                eq(TriggerType.PUSH),
                any(),
                any(),
                any(),
                any()
            )
        ).thenReturn(testDeployment);

        // Act & Assert
        mockMvc
            .perform(
                post("/internal/apps/deploy")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(request))
            )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(1));
    }
}
