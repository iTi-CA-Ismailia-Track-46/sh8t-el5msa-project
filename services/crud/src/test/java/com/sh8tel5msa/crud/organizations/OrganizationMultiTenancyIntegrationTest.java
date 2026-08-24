package com.sh8tel5msa.crud.organizations;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sh8tel5msa.crud.apps.App;
import com.sh8tel5msa.crud.apps.AppRepository;
import com.sh8tel5msa.crud.apps.AppType;
import com.sh8tel5msa.crud.apps.deployments.BuildStatus;
import com.sh8tel5msa.crud.apps.deployments.Deployment;
import com.sh8tel5msa.crud.apps.deployments.DeploymentRepository;
import com.sh8tel5msa.crud.common.momiji.MomijiService;
import com.sh8tel5msa.crud.databases.DatabaseInstance;
import com.sh8tel5msa.crud.databases.DatabaseRepository;
import com.sh8tel5msa.crud.databases.DatabaseType;
import com.sh8tel5msa.crud.github.GitHubService;
import com.sh8tel5msa.crud.integration.BaseIntegrationTest;
import com.sh8tel5msa.crud.users.User;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

class OrganizationMultiTenancyIntegrationTest extends BaseIntegrationTest {

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private OrganizationRepository organizationRepository;

    @Autowired
    private OrganizationMemberRepository organizationMemberRepository;

    @Autowired
    private AppRepository appRepository;

    @Autowired
    private DeploymentRepository deploymentRepository;

    @Autowired
    private DatabaseRepository databaseRepository;

    @MockitoBean
    private GitHubService gitHubService;

    @MockitoBean
    private MomijiService momijiService;

    @Test
    @DisplayName("Team member should be able to access app created in their organization")
    void teamMemberCanAccessTeamApp() throws Exception {
        // 1. Create team with testUser as admin
        Organization org = new Organization();
        org.setName("Shared Team");
        org.setCreatedBy(testUser);

        OrganizationMember adminMember = new OrganizationMember();
        adminMember.setUser(testUser);
        adminMember.setAdmin(true);
        org.addMember(adminMember);

        // 2. Add teammate user
        User teammate = new User();
        teammate.setUsername("teammate-user");
        teammate = userRepository.save(teammate);

        OrganizationMember teamMember = new OrganizationMember();
        teamMember.setUser(teammate);
        teamMember.setAdmin(false);
        org.addMember(teamMember);

        org = organizationRepository.save(org);

        // 3. Create app under team
        App app = new App();
        app.setAppName("team-portal");
        app.setAppType(AppType.SERVER);
        app.setRepoUrl("https://github.com/iti-open-source/portal");
        app.setBranch("main");
        app.setUser(testUser);
        app.setOrganization(org);
        app = appRepository.save(app);

        Deployment deployment = new Deployment();
        deployment.setApp(app);
        deployment.setStatus(BuildStatus.SUCCESS);
        deployment.setJobName("job-team-portal-1");
        deployment.setTriggeredBy(com.sh8tel5msa.crud.apps.deployments.TriggerType.INITIAL);
        deploymentRepository.save(deployment);

        // 4. Switch context to teammate
        when(userContext.getUsername()).thenReturn("teammate-user");

        // 5. Teammate can view app details
        mockMvc
            .perform(get("/apps/" + app.getId()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.app.appName").value("team-portal"))
            .andExpect(jsonPath("$.app.organizationId").value(org.getId()))
            .andExpect(jsonPath("$.app.organizationName").value("Shared Team"));
    }

    @Test
    @DisplayName("Non-member cannot access organization app")
    void nonMemberCannotAccessTeamApp() throws Exception {
        Organization org = new Organization();
        org.setName("Private Team");
        org.setCreatedBy(testUser);

        OrganizationMember adminMember = new OrganizationMember();
        adminMember.setUser(testUser);
        adminMember.setAdmin(true);
        org.addMember(adminMember);
        org = organizationRepository.save(org);

        App app = new App();
        app.setAppName("private-portal");
        app.setAppType(AppType.SERVER);
        app.setUser(testUser);
        app.setOrganization(org);
        app = appRepository.save(app);

        User outsider = new User();
        outsider.setUsername("outsider-user");
        userRepository.save(outsider);

        when(userContext.getUsername()).thenReturn("outsider-user");

        mockMvc
            .perform(get("/apps/" + app.getId()))
            .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Team member can access organization database")
    void teamMemberCanAccessTeamDatabase() throws Exception {
        Organization org = new Organization();
        org.setName("Data Team");
        org.setCreatedBy(testUser);

        OrganizationMember adminMember = new OrganizationMember();
        adminMember.setUser(testUser);
        adminMember.setAdmin(true);
        org.addMember(adminMember);

        User teammate = new User();
        teammate.setUsername("data-engineer");
        teammate = userRepository.save(teammate);

        OrganizationMember teamMember = new OrganizationMember();
        teamMember.setUser(teammate);
        teamMember.setAdmin(false);
        org.addMember(teamMember);

        org = organizationRepository.save(org);

        DatabaseInstance db = new DatabaseInstance();
        db.setDbName("team-postgres");
        db.setDbType(DatabaseType.POSTGRES);
        db.setUsername("u_team_postgres");
        db.setPassword("secret123");
        db.setHost("postgres-db.databases.svc.cluster.local");
        db.setPort(5432);
        db.setUser(testUser);
        db.setOrganization(org);
        db = databaseRepository.save(db);

        when(userContext.getUsername()).thenReturn("data-engineer");

        mockMvc
            .perform(get("/databases?organizationId=" + org.getId()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].dbName").value("team-postgres"))
            .andExpect(jsonPath("$[0].organizationId").value(org.getId()))
            .andExpect(jsonPath("$[0].organizationName").value("Data Team"));
    }
}
