package com.sh8tel5msa.crud.databases;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doNothing;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sh8tel5msa.crud.common.kube.KubeService;
import com.sh8tel5msa.crud.integration.BaseIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

class DatabaseControllerIntegrationTest extends BaseIntegrationTest {

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private DatabaseRepository databaseRepository;

    @MockitoBean
    private KubeService kubeService;

    @Test
    void createDatabase_ShouldCreateAndReturn201() throws Exception {
        // Arrange
        CreateDatabaseDto request = new CreateDatabaseDto(
            DatabaseType.POSTGRES,
            "test-db"
        );
        doNothing()
            .when(kubeService)
            .createPostgresDatabase(anyString(), anyString(), anyString());

        // Act & Assert
        mockMvc
            .perform(
                post("/databases")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(request))
            )
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.dbName").value("test-db"))
            .andExpect(jsonPath("$.dbType").value("POSTGRES"));

        assert databaseRepository.existsByDbName("test-db");
    }

    @Test
    void getAllDatabases_ShouldReturnList() throws Exception {
        // Arrange
        DatabaseInstance db = new DatabaseInstance();
        db.setDbName("user-db");
        db.setDbType(DatabaseType.POSTGRES);
        db.setPassword("test-pass");
        db.setUser(testUser);
        databaseRepository.save(db);

        // Act & Assert
        mockMvc
            .perform(get("/databases"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(1))
            .andExpect(jsonPath("$[0].dbName").value("user-db"));
    }

    @Test
    void deleteDatabase_ShouldReturn204() throws Exception {
        // Arrange
        DatabaseInstance db = new DatabaseInstance();
        db.setDbName("to-delete");
        db.setDbType(DatabaseType.POSTGRES);
        db.setUsername("u_to-delete");
        db.setPassword("test-pass");
        db.setUser(testUser);
        db = databaseRepository.save(db);

        doNothing()
            .when(kubeService)
            .deletePostgresDatabase("to-delete", "u_to-delete");

        // Act & Assert
        mockMvc
            .perform(delete("/databases/" + db.getId()))
            .andExpect(status().isNoContent());

        assert !databaseRepository.existsById(db.getId());
    }
}
