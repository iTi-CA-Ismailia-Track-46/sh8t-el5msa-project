package com.sh8tel5msa.crud.apps.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.sh8tel5msa.crud.apps.App;
import com.sh8tel5msa.crud.apps.AppRepository;
import com.sh8tel5msa.crud.apps.AppType;
import com.sh8tel5msa.crud.apps.deployments.BuildStatus;
import com.sh8tel5msa.crud.apps.deployments.Deployment;
import com.sh8tel5msa.crud.apps.deployments.DeploymentOrchestrator;
import com.sh8tel5msa.crud.apps.deployments.DeploymentRepository;
import com.sh8tel5msa.crud.apps.deployments.TriggerType;
import com.sh8tel5msa.crud.integration.BaseIntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

class AppDeploymentControllerIntegrationTest extends BaseIntegrationTest {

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
        testApp.setAppName("app-deploy-test");
        testApp.setAppType(AppType.SERVER);
        testApp.setUser(testUser);
        testApp = appRepository.saveAndFlush(testApp);

        testDeployment = new Deployment();
        testDeployment.setJobName("job-456");
        testDeployment.setStatus(BuildStatus.SUCCESS);
        testDeployment.setTriggeredBy(TriggerType.INITIAL);
        testDeployment.setCommitSha("sha-deploy");
        testApp.addDeployment(testDeployment);
        testDeployment = deploymentRepository.saveAndFlush(testDeployment);
    }

    @Test
    @WithMockUser(username = "testuser")
    void getAppDeployments_ShouldReturnPaginated() throws Exception {
        mockMvc.perform(get("/apps/" + testApp.getId() + "/deployments"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content.length()").value(1))
            .andExpect(jsonPath("$.content[0].commitSha").value("sha-deploy"));
    }

    @Test
    @WithMockUser(username = "testuser")
    void getAppStatus_ShouldReturnStatus() throws Exception {
        mockMvc.perform(get("/apps/" + testApp.getId() + "/deployments/status"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.deployment.status").value("SUCCESS"));
    }

    @Test
    @WithMockUser(username = "testuser")
    void redeployApp_ShouldTriggerOrchestrator() throws Exception {
        when(deploymentOrchestrator.startDeployment(any(), any(), any(), any(), any(), any()))
            .thenReturn(testDeployment);

        mockMvc.perform(post("/apps/" + testApp.getId() + "/deployments"))
            .andExpect(status().isCreated());

        verify(deploymentOrchestrator).startDeployment(any(), eq(TriggerType.MANUAL), eq("sha-deploy"), any(), any(), any());
    }

    @Test
    @WithMockUser(username = "testuser")
    void rollbackDeployment_ShouldTriggerOrchestrator() throws Exception {
        when(deploymentOrchestrator.rollbackDeployment(any(), any()))
            .thenReturn(testDeployment);

        mockMvc.perform(patch("/apps/" + testApp.getId() + "/deployments/" + testDeployment.getId() + "/rollback"))
            .andExpect(status().isOk());

        verify(deploymentOrchestrator).rollbackDeployment(eq(testApp.getId()), eq(testDeployment.getId()));
    }
}
