package com.sh8tel5msa.crud.apps.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.sh8tel5msa.crud.apps.App;
import com.sh8tel5msa.crud.apps.AppRepository;
import com.sh8tel5msa.crud.apps.AppType;
import com.sh8tel5msa.crud.common.terminal.GetConnectionUrlResponseDto;
import com.sh8tel5msa.crud.common.terminal.TerminalService;
import com.sh8tel5msa.crud.integration.BaseIntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

class TerminalControllerIntegrationTest extends BaseIntegrationTest {

    @Autowired
    private AppRepository appRepository;

    @MockitoBean
    private TerminalService terminalService;

    private App testApp;

    @BeforeEach
    void setUp() {
        testApp = new App();
        testApp.setAppName("app-terminal-test");
        testApp.setAppType(AppType.SERVER);
        testApp.setUser(testUser);
        testApp = appRepository.saveAndFlush(testApp);
    }

    @Test
    @WithMockUser(username = "testuser")
    void getConnectionUrl_ShouldReturnUrl() throws Exception {
        when(terminalService.getConnectionUrl(any(), any()))
            .thenReturn(new GetConnectionUrlResponseDto("mock-token"));

        mockMvc.perform(get("/apps/" + testApp.getId() + "/terminal"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.connectionUrl").exists())
            .andExpect(jsonPath("$.connectionUrl").value(org.hamcrest.Matchers.containsString("mock-token")));
    }
}
