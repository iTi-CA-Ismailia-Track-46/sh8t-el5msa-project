package com.sh8tel5msa.crud.databases;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.sh8tel5msa.crud.apps.appdatabase.AppDatabaseRepository;
import com.sh8tel5msa.crud.common.auth.UserContext;
import com.sh8tel5msa.crud.common.errors.ResourceAlreadyExistsException;
import com.sh8tel5msa.crud.common.errors.ResourceNotFoundException;
import com.sh8tel5msa.crud.common.pipeline.CreateDatabaseRequest;
import com.sh8tel5msa.crud.common.pipeline.PipelineService;
import com.sh8tel5msa.crud.users.User;
import com.sh8tel5msa.crud.users.UserService;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class DatabaseServiceTest {

    @Mock
    private DatabaseRepository databaseRepository;

    @Mock
    private AppDatabaseRepository appDatabaseRepository;

    @Mock
    private UserService userService;

    @Mock
    private PipelineService pipelineService;

    @Mock
    private UserContext userContext;

    @InjectMocks
    private DatabaseService databaseService;

    private User testUser;

    @BeforeEach
    void setUp() {
        testUser = new User();
        testUser.setUsername("testuser");
    }

    @Test
    void createDatabase_WhenNameExists_ShouldThrowException() {
        when(databaseRepository.existsByDbName("existing-db")).thenReturn(true);

        assertThatThrownBy(() ->
            databaseService.createDatabase(DatabaseType.POSTGRES, "existing-db")
        ).isInstanceOf(ResourceAlreadyExistsException.class);
    }

    @Test
    void createDatabase_ShouldCreateAndSave() {
        when(databaseRepository.existsByDbName("new-db")).thenReturn(false);
        when(userService.getCurrentUser()).thenReturn(testUser);
        when(databaseRepository.save(any(DatabaseInstance.class))).thenAnswer(
            i -> i.getArgument(0)
        );

        DatabaseInstance result = databaseService.createDatabase(
            DatabaseType.POSTGRES,
            "new-db"
        );

        assertThat(result.getDbName()).isEqualTo("new-db");
        assertThat(result.getDbType()).isEqualTo(DatabaseType.POSTGRES);
        assertThat(result.getUsername()).startsWith("u_");
        assertThat(result.getPassword()).isNotBlank();

        ArgumentCaptor<CreateDatabaseRequest> requestCaptor =
            ArgumentCaptor.forClass(CreateDatabaseRequest.class);

        verify(pipelineService).createDatabase(
            anyString(),
            requestCaptor.capture()
        );

        CreateDatabaseRequest capturedRequest = requestCaptor.getValue();
        assertThat(capturedRequest.dbName()).isEqualTo("new-db");
        assertThat(capturedRequest.username()).startsWith("u_");
        assertThat(capturedRequest.password()).isNotBlank();
        assertThat(capturedRequest.dbType()).isEqualTo(DatabaseType.POSTGRES);

        verify(databaseRepository).save(any(DatabaseInstance.class));
    }

    @Test
    void deleteDatabase_WhenInUse_ShouldThrowException() {
        DatabaseInstance db = new DatabaseInstance();
        db.setId(1);
        when(userContext.getUsername()).thenReturn("testuser");
        when(
            databaseRepository.findByIdAndUserUsername(1, "testuser")
        ).thenReturn(Optional.of(db));
        when(appDatabaseRepository.existsByDbId(1)).thenReturn(true);

        assertThatThrownBy(() ->
            databaseService.deleteDatabase(1)
        ).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void deleteDatabase_ShouldDeleteFromKubeAndDb() {
        DatabaseInstance db = new DatabaseInstance();
        db.setId(1);
        db.setDbName("to-delete");
        db.setUsername("user");
        db.setDbType(DatabaseType.POSTGRES);
        when(userContext.getUsername()).thenReturn("testuser");
        when(
            databaseRepository.findByIdAndUserUsername(1, "testuser")
        ).thenReturn(Optional.of(db));
        when(appDatabaseRepository.existsByDbId(1)).thenReturn(false);

        databaseService.deleteDatabase(1);

        verify(pipelineService).deleteDatabase(
            anyString(),
            eq("to-delete"),
            eq("user"),
            eq(DatabaseType.POSTGRES)
        );
        verify(databaseRepository).deleteById(1);
    }

    @Test
    void getDatabase_WhenNotFound_ShouldThrowException() {
        when(userContext.getUsername()).thenReturn("testuser");
        when(
            databaseRepository.findByIdAndUserUsername(1, "testuser")
        ).thenReturn(Optional.empty());

        assertThatThrownBy(() -> databaseService.getDatabase(1)).isInstanceOf(
            ResourceNotFoundException.class
        );
    }
}
