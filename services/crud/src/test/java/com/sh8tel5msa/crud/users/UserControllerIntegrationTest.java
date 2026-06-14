package com.sh8tel5msa.crud.users;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.sh8tel5msa.crud.integration.BaseIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class UserControllerIntegrationTest extends BaseIntegrationTest {

    @Autowired
    private UserRepository userRepository;

    @Test
    void getOrCreateUser_ShouldCreateUserIfNotExist() throws Exception {
        // Arrange
        userRepository.deleteAll(); // Start with empty users (this will remove testUser from @BeforeEach)

        // Act & Assert
        mockMvc.perform(post("/users"))
            .andExpect(status().isOk());

        // Note: BaseIntegrationTest mocks userContext to return the unique username
        assert userRepository.findByUsername(userContext.getUsername()).isPresent();
    }

    @Test
    void getOrCreateUser_ShouldWorkIfUserExists() throws Exception {
        // Arrange
        // User is already created in BaseIntegrationTest.baseSetUp()

        // Act & Assert
        mockMvc.perform(post("/users"))
            .andExpect(status().isOk());

        assert userRepository.findByUsername(userContext.getUsername()).isPresent();
    }
}
