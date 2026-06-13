package com.sh8tel5msa.crud.apps.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.sh8tel5msa.crud.apps.App;
import com.sh8tel5msa.crud.apps.AppRepository;
import com.sh8tel5msa.crud.apps.AppType;
import com.sh8tel5msa.crud.apps.deployments.BuildStatus;
import com.sh8tel5msa.crud.apps.deployments.Deployment;
import com.sh8tel5msa.crud.apps.deployments.DeploymentRepository;
import com.sh8tel5msa.crud.apps.deployments.TriggerType;
import com.sh8tel5msa.crud.common.loki.LokiClient;
import com.sh8tel5msa.crud.integration.BaseIntegrationTest;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

class AppLogControllerIntegrationTest extends BaseIntegrationTest {

    @Autowired
    private AppRepository appRepository;

    @Autowired
    private DeploymentRepository deploymentRepository;

    @MockitoBean
    private LokiClient lokiClient;

    private App testApp;
    private Deployment testDeployment;

    @BeforeEach
    void setUp() {
        testApp = new App();
        testApp.setAppName("app-log-test");
        testApp.setAppType(AppType.SERVER);
        testApp.setUser(testUser);
        testApp = appRepository.saveAndFlush(testApp);

        testDeployment = new Deployment();
        testDeployment.setJobName("job-logs");
        testDeployment.setStatus(BuildStatus.SUCCESS);
        testDeployment.setTriggeredBy(TriggerType.INITIAL);
        testApp.addDeployment(testDeployment);
        testDeployment = deploymentRepository.saveAndFlush(testDeployment);
    }

    @Test
    @WithMockUser(username = "testuser")
    void getAppLogs_ShouldReturnLogs() throws Exception {
        // Ensure mock matches the appName and parameter types (int, long)
        when(
            lokiClient.getAppLogs(
                any(),
                anyInt(),
                org.mockito.ArgumentMatchers.anyLong()
            )
        ).thenReturn(List.of("log line 1", "log line 2"));

        mockMvc
            .perform(
                get("/apps/" + testApp.getId() + "/logs?sinceSeconds=3600")
            )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(2))
            .andExpect(jsonPath("$[0]").value("log line 1"));
    }

    @Test
    @WithMockUser(username = "testuser")
    void getDeploymentLogs_ShouldReturnLogs() throws Exception {
        when(lokiClient.getBuildLogs(eq("job-logs"))).thenReturn(
            List.of("build log 1")
        );

        mockMvc
            .perform(
                get(
                    "/apps/" +
                        testApp.getId() +
                        "/deployments/" +
                        testDeployment.getId() +
                        "/logs"
                )
            )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(1))
            .andExpect(jsonPath("$[0]").value("build log 1"));
    }
}
