package com.sh8tel5msa.crud.apps.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sh8tel5msa.crud.apps.App;
import com.sh8tel5msa.crud.apps.AppRepository;
import com.sh8tel5msa.crud.apps.AppType;
import com.sh8tel5msa.crud.apps.dto.EnvVarDto;
import com.sh8tel5msa.crud.apps.envvars.EnvVar;
import com.sh8tel5msa.crud.integration.BaseIntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.transaction.annotation.Transactional;

class AppEnvVarControllerIntegrationTest extends BaseIntegrationTest {

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private AppRepository appRepository;

    private App testApp;

    @BeforeEach
    void setUp() {
        testApp = new App();
        testApp.setAppName("app-env-test");
        testApp.setAppType(AppType.SERVER);
        testApp.setUser(testUser);
        testApp = appRepository.saveAndFlush(testApp);
    }

    @Test
    @WithMockUser(username = "testuser")
    @Transactional
    void getEnvVars_ShouldReturnList() throws Exception {
        EnvVar ev = new EnvVar();
        ev.setName("K1");
        ev.setValue("V1");
        testApp.addEnvVar(ev);
        appRepository.saveAndFlush(testApp);

        mockMvc.perform(get("/apps/" + testApp.getId() + "/env"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(1))
            .andExpect(jsonPath("$[0].name").value("K1"))
            .andExpect(jsonPath("$[0].value").value("V1"));
    }

    @Test
    @WithMockUser(username = "testuser")
    @Transactional
    void setEnvVar_ShouldAddOrUpdate() throws Exception {
        EnvVarDto req = new EnvVarDto("K2", "V2", true);

        mockMvc.perform(put("/apps/" + testApp.getId() + "/env")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req)))
            .andExpect(status().isOk());

        var updatedApp = appRepository.findById(testApp.getId()).orElseThrow();
        assertThat(updatedApp.getEnvVars()).anyMatch(ev -> ev.getName().equals("K2"));
    }

    @Test
    @WithMockUser(username = "testuser")
    @Transactional
    void deleteEnvVar_ShouldRemove() throws Exception {
        EnvVar ev = new EnvVar();
        ev.setName("K3");
        ev.setValue("V3");
        testApp.addEnvVar(ev);
        appRepository.saveAndFlush(testApp);

        mockMvc.perform(delete("/apps/" + testApp.getId() + "/env/K3"))
            .andExpect(status().isNoContent());

        var updatedApp = appRepository.findById(testApp.getId()).orElseThrow();
        assertThat(updatedApp.getEnvVars()).noneMatch(e -> e.getName().equals("K3"));
    }
}
