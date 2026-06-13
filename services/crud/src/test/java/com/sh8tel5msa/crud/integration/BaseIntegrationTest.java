package com.sh8tel5msa.crud.integration;

import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sh8tel5msa.crud.common.auth.UserContext;
import com.sh8tel5msa.crud.users.User;
import com.sh8tel5msa.crud.users.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;

@SpringBootTest
@AutoConfigureMockMvc(addFilters = false)
@ActiveProfiles("test")
@Import({ BaseIntegrationTest.TestConfig.class, DatabaseCleanupService.class })
public abstract class BaseIntegrationTest {

    // Singleton container shared across all subclasses
    @ServiceConnection
    static final PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>(
        "postgres:16-alpine"
    ).withReuse(true);

    static {
        postgres.start();
    }

    @Autowired
    protected MockMvc mockMvc;

    @Autowired
    protected UserRepository userRepository;

    @Autowired
    protected DatabaseCleanupService databaseCleanupService;

    @MockitoBean
    protected UserContext userContext;

    protected User testUser;

    @BeforeEach
    void baseSetUp() {
        databaseCleanupService.execute();

        String uniqueUsername = "user-" + java.util.UUID.randomUUID();
        testUser = new User();
        testUser.setUsername(uniqueUsername);
        testUser = userRepository.save(testUser);

        when(userContext.getUsername()).thenReturn(uniqueUsername);
    }

    @TestConfiguration
    static class TestConfig {

        @Bean
        public ObjectMapper objectMapper() {
            return new ObjectMapper().findAndRegisterModules();
        }
    }
}
