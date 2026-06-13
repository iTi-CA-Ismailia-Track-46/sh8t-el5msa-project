package com.sh8tel5msa.crud.integration;

import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withUnauthorizedRequest;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.restclient.test.autoconfigure.AutoConfigureMockRestServiceServer;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.client.MockRestServiceServer;

@SpringBootTest
@AutoConfigureMockMvc(addFilters = true) // Enable security filters for this test
@AutoConfigureMockRestServiceServer
@ActiveProfiles("test")
class SecurityIntegrationTest extends BaseIntegrationTest {

    @Autowired
    private MockRestServiceServer authServer;

    @Test
    void whenNoToken_ShouldReturn401() throws Exception {
        // Since we enabled filters and no token is provided,
        // SecurityConfig will trigger the AuthenticationEntryPoint we set up earlier.
        mockMvc.perform(get("/apps")).andExpect(status().isUnauthorized());
    }

    @Test
    void whenValidToken_ShouldAuthenticateAndAllowAccess() throws Exception {
        String token = "valid-token";
        String mockResponse = """
            {
                "data": {
                    "userName": "auth-user"
                }
            }
            """;

        authServer
            .expect(requestTo("http://localhost:8000/api/v1/auth/verify"))
            .andExpect(header("Authorization", "Bearer " + token))
            .andRespond(withSuccess(mockResponse, MediaType.APPLICATION_JSON));

        mockMvc
            .perform(get("/apps").header("Authorization", "Bearer " + token))
            .andExpect(status().isOk());
    }

    @Test
    void whenInvalidToken_ShouldReturn401() throws Exception {
        String token = "invalid-token";

        authServer
            .expect(requestTo("http://localhost:8000/api/v1/auth/verify"))
            .andRespond(withUnauthorizedRequest());

        mockMvc
            .perform(get("/apps").header("Authorization", "Bearer " + token))
            .andExpect(status().isUnauthorized());
    }
}
