package com.sh8tel5msa.crud.apps.controller;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sh8tel5msa.crud.apps.App;
import com.sh8tel5msa.crud.apps.AppLifecycleOrchestrator;
import com.sh8tel5msa.crud.apps.AppRepository;
import com.sh8tel5msa.crud.apps.AppType;
import com.sh8tel5msa.crud.apps.appdatabase.AppDatabase;
import com.sh8tel5msa.crud.apps.appdatabase.AppDatabaseRepository;
import com.sh8tel5msa.crud.apps.dto.ConnectDbToAppDto;
import com.sh8tel5msa.crud.databases.DatabaseInstance;
import com.sh8tel5msa.crud.databases.DatabaseRepository;
import com.sh8tel5msa.crud.databases.DatabaseType;
import com.sh8tel5msa.crud.integration.BaseIntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

class AppDatabaseControllerIntegrationTest extends BaseIntegrationTest {

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private AppRepository appRepository;

    @Autowired
    private DatabaseRepository databaseRepository;

    @Autowired
    private AppDatabaseRepository appDatabaseRepository;

    @MockitoBean
    private AppLifecycleOrchestrator appLifecycleOrchestrator;

    private App testApp;
    private DatabaseInstance testDb;

    @BeforeEach
    void setUp() {
        testApp = new App();
        testApp.setAppName("app-db-test");
        testApp.setAppType(AppType.SERVER);
        testApp.setUser(testUser);
        testApp = appRepository.saveAndFlush(testApp);

        testDb = new DatabaseInstance();
        testDb.setDbName("db-for-app");
        testDb.setDbType(DatabaseType.POSTGRES);
        testDb.setUser(testUser);
        testDb.setPassword("pass");
        testDb = databaseRepository.saveAndFlush(testDb);
    }

    @Test
    @WithMockUser(username = "testuser")
    void connectDbToApp_ShouldTriggerOrchestrator() throws Exception {
        ConnectDbToAppDto req = new ConnectDbToAppDto("my-alias");

        mockMvc.perform(post("/apps/" + testApp.getId() + "/databases/" + testDb.getId())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req)))
            .andExpect(status().isOk());

        verify(appLifecycleOrchestrator).connectDatabaseToApp(eq(testApp.getId()), eq(testDb.getId()), eq("my-alias"));
    }

    @Test
    @WithMockUser(username = "testuser")
    void getAppDatabases_ShouldReturnList() throws Exception {
        AppDatabase ad = new AppDatabase();
        ad.setApp(testApp);
        ad.setDb(testDb);
        ad.setAlias("DB_ALIAS");
        appDatabaseRepository.saveAndFlush(ad);

        mockMvc.perform(get("/apps/" + testApp.getId() + "/databases"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(1))
            .andExpect(jsonPath("$[0].alias").value("DB_ALIAS"))
            .andExpect(jsonPath("$[0].dbName").value("db-for-app"));
    }

    @Test
    @WithMockUser(username = "testuser")
    void disconnectDbFromApp_ShouldTriggerOrchestrator() throws Exception {
        mockMvc.perform(delete("/apps/" + testApp.getId() + "/databases/" + testDb.getId()))
            .andExpect(status().isNoContent());

        verify(appLifecycleOrchestrator).disconnectDatabaseFromApp(eq(testApp.getId()), eq(testDb.getId()));
    }
}
