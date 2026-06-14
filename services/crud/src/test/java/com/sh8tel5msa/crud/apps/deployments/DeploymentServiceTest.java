package com.sh8tel5msa.crud.apps.deployments;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.sh8tel5msa.crud.apps.App;
import com.sh8tel5msa.crud.apps.AppRepository;
import com.sh8tel5msa.crud.apps.AppStatus;
import com.sh8tel5msa.crud.common.auth.UserContext;
import com.sh8tel5msa.crud.common.errors.ResourceNotFoundException;
import com.sh8tel5msa.crud.common.pipeline.DeployStatus;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class DeploymentServiceTest {

    @Mock
    private AppRepository appRepository;
    @Mock
    private DeploymentRepository deploymentRepository;
    @Mock
    private UserContext userContext;

    @InjectMocks
    private DeploymentService deploymentService;

    @Test
    void createDeployment_ShouldSaveAndReturn() {
        App app = new App();
        app.setId(1);
        when(appRepository.getReferenceById(1)).thenReturn(app);
        when(deploymentRepository.save(any(Deployment.class))).thenAnswer(i -> i.getArgument(0));

        Deployment result = deploymentService.createDeployment(
            1, "sha", "job", "tag", BuildStatus.BUILDING, "env", TriggerType.INITIAL, "msg", "author", "avatar"
        );

        assertThat(result.getCommitSha()).isEqualTo("sha");
        assertThat(result.getJobName()).isEqualTo("job");
        assertThat(result.getApp()).isEqualTo(app);
        verify(deploymentRepository).save(any(Deployment.class));
    }

    @Test
    void updateDeploymentStatus_WhenRunning_ShouldUpdateAppAndDeployment() {
        Deployment deployment = new Deployment();
        App app = new App();
        deployment.setApp(app);
        deployment.setJobName("job-1");

        when(deploymentRepository.findFirstByJobNameOrderByCreatedAtDesc("job-1")).thenReturn(Optional.of(deployment));

        deploymentService.updateDeploymentStatus("job-1", new DeployStatus.Running("http://app.url"), "sha", "tag-1");

        assertThat(app.getStatus()).isEqualTo(AppStatus.RUNNING);
        assertThat(app.getUrl()).isEqualTo("http://app.url");
        assertThat(deployment.getStatus()).isEqualTo(BuildStatus.SUCCESS);
        assertThat(deployment.getImageTag()).isEqualTo("tag-1");
        verify(deploymentRepository).save(deployment);
    }

    @Test
    void updateDeploymentStatus_WhenFailed_ShouldUpdateStatus() {
        Deployment deployment = new Deployment();
        App app = new App();
        deployment.setApp(app);

        when(deploymentRepository.findFirstByJobNameOrderByCreatedAtDesc("job-1")).thenReturn(Optional.of(deployment));

        deploymentService.updateDeploymentStatus("job-1", new DeployStatus.Failed("error"), "sha", null);

        assertThat(app.getStatus()).isEqualTo(AppStatus.FAILED);
        assertThat(deployment.getStatus()).isEqualTo(BuildStatus.FAILED);
        verify(deploymentRepository).save(deployment);
    }

    @Test
    void getLatestDeployment_WhenNotFound_ShouldThrowException() {
        when(userContext.getUsername()).thenReturn("user");
        when(deploymentRepository.findFirstByAppIdAndAppUserUsernameOrderByCreatedAtDesc(1, "user")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> deploymentService.getLatestDeployment(1))
            .isInstanceOf(ResourceNotFoundException.class);
    }
}
