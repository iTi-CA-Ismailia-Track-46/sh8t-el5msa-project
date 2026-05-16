package com.sh8tel5msa.crud.apps.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sh8tel5msa.crud.apps.App;
import com.sh8tel5msa.crud.apps.AppRepository;
import com.sh8tel5msa.crud.apps.AppStatus;
import com.sh8tel5msa.crud.apps.AppType;
import com.sh8tel5msa.crud.apps.deployments.BuildStatus;
import com.sh8tel5msa.crud.apps.deployments.Deployment;
import com.sh8tel5msa.crud.apps.deployments.DeploymentRepository;
import com.sh8tel5msa.crud.apps.deployments.TriggerType;
import com.sh8tel5msa.crud.apps.dto.UpdateDeploymentStatusDto;
import com.sh8tel5msa.crud.common.pipeline.DeployStatus;
import com.sh8tel5msa.crud.users.User;
import com.sh8tel5msa.crud.users.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class InternalAppControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private AppRepository appRepository;

    @Autowired
    private DeploymentRepository deploymentRepository;

    @Autowired
    private UserRepository userRepository;

    @TestConfiguration
    static class TestConfig {

        @Bean
        public ObjectMapper objectMapper() {
            return new ObjectMapper();
        }
    }

    private App testApp;
    private Deployment testDeployment;

    @BeforeEach
    void setUp() {
        User user = new User();
        user.setUsername("internal-test");
        user = userRepository.save(user);

        testApp = new App();
        testApp.setAppName("internal-app");
        testApp.setRepoUrl("url");
        testApp.setBranch("main");
        testApp.setAppType(AppType.SERVER);
        testApp.setUser(user);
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
        // Arrange
        var request = new UpdateDeploymentStatusDto(
            "job-123",
            new DeployStatus.Running("http://app.local"),
            "tag:sha123"
        );

        // Act & Assert
        mockMvc
            .perform(
                put("/internal/apps/deployments/status")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(request))
            )
            .andExpect(status().isOk());

        var updatedApp = appRepository.findById(testApp.getId()).orElseThrow();
        assert updatedApp.getStatus() == AppStatus.RUNNING;
        assert "http://app.local".equals(updatedApp.getUrl());

        var updatedDeployment = deploymentRepository
            .findById(testDeployment.getId())
            .orElseThrow();
        assert updatedDeployment.getStatus() == BuildStatus.SUCCESS;
        assert "sha123".equals(updatedDeployment.getCommitSha());
        assert "tag:sha123".equals(updatedDeployment.getImageTag());
    }
}
