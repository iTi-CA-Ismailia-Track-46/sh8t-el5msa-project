package com.sh8tel5msa.crud.apps;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.sh8tel5msa.crud.apps.appdatabase.AppDatabaseRepository;
import com.sh8tel5msa.crud.apps.envvars.EnvVar;
import com.sh8tel5msa.crud.common.auth.UserContext;
import com.sh8tel5msa.crud.common.errors.ResourceAlreadyExistsException;
import com.sh8tel5msa.crud.common.errors.ResourceNotFoundException;
import com.sh8tel5msa.crud.users.User;
import com.sh8tel5msa.crud.users.UserService;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class AppServiceTest {

    @Mock
    private AppRepository appRepository;
    @Mock
    private AppDatabaseRepository appDatabaseRepository;
    @Mock
    private UserService userService;
    @Mock
    private UserContext userContext;

    @InjectMocks
    private AppService appService;

    private User testUser;

    @BeforeEach
    void setUp() {
        testUser = new User();
        testUser.setUsername("testuser");
    }

    @Test
    void createApp_WhenNameExists_ShouldThrowException() {
        App app = new App();
        app.setAppName("existing-app");
        when(userService.getCurrentUser()).thenReturn(testUser);
        when(appRepository.existsByAppName("existing-app")).thenReturn(true);

        assertThatThrownBy(() -> appService.createApp(app, new ArrayList<>()))
            .isInstanceOf(ResourceAlreadyExistsException.class);
    }

    @Test
    void createApp_ShouldSaveAppWithEnvVars() {
        App app = new App();
        app.setAppName("new-app");
        EnvVar envVar = new EnvVar();
        envVar.setName("KEY");
        envVar.setValue("VALUE");
        List<EnvVar> envVars = List.of(envVar);

        when(userService.getCurrentUser()).thenReturn(testUser);
        when(appRepository.existsByAppName("new-app")).thenReturn(false);
        when(appRepository.save(any(App.class))).thenAnswer(invocation -> invocation.getArgument(0));

        App savedApp = appService.createApp(app, envVars);

        assertThat(savedApp.getAppName()).isEqualTo("new-app");
        assertThat(savedApp.getUser()).isEqualTo(testUser);
        assertThat(savedApp.getEnvVars()).hasSize(1);
        verify(appRepository).save(app);
    }

    @Test
    void getApp_WhenNotFound_ShouldThrowException() {
        when(userContext.getUsername()).thenReturn("testuser");
        when(appRepository.findAccessibleByIdAndUsername(1, "testuser")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> appService.getApp(1))
            .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void updateApp_ShouldUpdateFieldsBasedOnType() {
        App existingApp = new App();
        existingApp.setId(1);
        existingApp.setAppType(AppType.SERVER);
        existingApp.setBranch("old-branch");

        App updatedApp = new App();
        updatedApp.setBranch("new-branch");
        updatedApp.setPort(9000);

        when(userContext.getUsername()).thenReturn("testuser");
        when(appRepository.findAccessibleByIdAndUsername(1, "testuser")).thenReturn(Optional.of(existingApp));
        when(appRepository.save(any(App.class))).thenAnswer(invocation -> invocation.getArgument(0));

        App result = appService.updateApp(1, updatedApp);

        assertThat(result.getBranch()).isEqualTo("new-branch");
        assertThat(result.getPort()).isEqualTo(9000);
    }

    @Test
    void updateApp_WhenStaticType_ShouldUpdateStaticFields() {
        App existingApp = new App();
        existingApp.setId(2);
        existingApp.setAppType(AppType.STATIC);
        existingApp.setOutDir("old-dist");

        App updatedApp = new App();
        updatedApp.setOutDir("new-dist");
        updatedApp.setBuildCommand("npm run build");

        when(userContext.getUsername()).thenReturn("testuser");
        when(appRepository.findAccessibleByIdAndUsername(2, "testuser")).thenReturn(Optional.of(existingApp));
        when(appRepository.save(any(App.class))).thenAnswer(i -> i.getArgument(0));

        App result = appService.updateApp(2, updatedApp);

        assertThat(result.getOutDir()).isEqualTo("new-dist");
        assertThat(result.getBuildCommand()).isEqualTo("npm run build");
    }

    @Test
    void updateApp_WhenDockerType_ShouldUpdateDockerFields() {
        App existingApp = new App();
        existingApp.setId(3);
        existingApp.setAppType(AppType.DOCKER_IMAGE);
        existingApp.setImageRef("old/image");

        App updatedApp = new App();
        updatedApp.setImageRef("new/image");
        updatedApp.setPort(3000);

        when(userContext.getUsername()).thenReturn("testuser");
        when(appRepository.findAccessibleByIdAndUsername(3, "testuser")).thenReturn(Optional.of(existingApp));
        when(appRepository.save(any(App.class))).thenAnswer(i -> i.getArgument(0));

        App result = appService.updateApp(3, updatedApp);

        assertThat(result.getImageRef()).isEqualTo("new/image");
        assertThat(result.getPort()).isEqualTo(3000);
    }

    @Test
    void getEnvVars_WhenNotFound_ShouldThrowException() {
        when(userContext.getUsername()).thenReturn("testuser");
        when(appRepository.findAccessibleByIdAndUsername(1, "testuser")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> appService.getEnvVarsForApp(1))
            .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void addEnvVar_ShouldSaveAppWithNewVar() {
        App app = new App();
        app.setId(1);
        EnvVar newVar = new EnvVar();
        newVar.setName("NEW");

        when(userContext.getUsername()).thenReturn("testuser");
        when(appRepository.findAccessibleByIdAndUsername(1, "testuser")).thenReturn(Optional.of(app));

        appService.addEnvVar(1, newVar);

        assertThat(app.getEnvVars()).contains(newVar);
        verify(appRepository).save(app);
    }

    @Test
    void deleteEnvVar_ShouldRemoveVarAndSave() {
        App app = new App();
        app.setAppName("test-app");
        EnvVar envVar = new EnvVar();
        envVar.setName("KEY");
        envVar.setValue("VALUE");
        app.addEnvVar(envVar);

        when(userContext.getUsername()).thenReturn("testuser");
        when(appRepository.findAccessibleByIdAndUsername(1, "testuser")).thenReturn(Optional.of(app));

        appService.deleteEnvVar(1, "KEY");

        assertThat(app.getEnvVars()).isEmpty();
        verify(appRepository).save(app);
    }
}
