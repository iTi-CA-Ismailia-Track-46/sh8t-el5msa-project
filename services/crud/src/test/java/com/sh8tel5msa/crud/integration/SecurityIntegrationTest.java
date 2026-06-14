package com.sh8tel5msa.crud.integration;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.sh8tel5msa.crud.common.auth.AuthService;
import com.sh8tel5msa.crud.common.auth.VerifyResponseDto;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.web.client.HttpClientErrorException;

@SpringBootTest
@AutoConfigureMockMvc(addFilters = true)
@ActiveProfiles("test")
class SecurityIntegrationTest extends BaseIntegrationTest {

    @MockitoBean
    private AuthService authService;

    @Test
    void whenNoToken_ShouldReturn401() throws Exception {
        mockMvc.perform(get("/apps")).andExpect(status().isUnauthorized());
    }

    @Test
    void whenValidToken_ShouldAuthenticateAndAllowAccess() throws Exception {
        String token = "valid-token";

        VerifyResponseDto mockDto = new VerifyResponseDto(
            200,
            "auth success",
            new VerifyResponseDto.User("test-user")
        );

        when(authService.verify(any(), eq("Bearer " + token))).thenReturn(
            ResponseEntity.ok(mockDto)
        );

        mockMvc
            .perform(get("/apps").header("Authorization", "Bearer " + token))
            .andExpect(status().isOk());
    }

    @Test
    void whenInvalidToken_ShouldReturn401() throws Exception {
        String token = "invalid-token";

        when(authService.verify(any(), eq("Bearer " + token))).thenThrow(
            new HttpClientErrorException(HttpStatus.UNAUTHORIZED)
        );

        mockMvc
            .perform(get("/apps").header("Authorization", "Bearer " + token))
            .andExpect(status().isUnauthorized());
    }
}
