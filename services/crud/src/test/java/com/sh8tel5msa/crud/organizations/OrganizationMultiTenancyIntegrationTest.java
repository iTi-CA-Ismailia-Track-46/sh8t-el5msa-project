package com.sh8tel5msa.crud.organizations;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sh8tel5msa.crud.apps.App;
import com.sh8tel5msa.crud.apps.AppRepository;
import com.sh8tel5msa.crud.apps.AppType;
import com.sh8tel5msa.crud.apps.deployments.BuildStatus;
import com.sh8tel5msa.crud.apps.deployments.Deployment;
import com.sh8tel5msa.crud.apps.deployments.DeploymentRepository;
import com.sh8tel5msa.crud.apps.dto.EnvVarDto;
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
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

class OrganizationMultiTenancyIntegrationTest extends BaseIntegrationTest {

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private OrganizationRepository organizationRepository;

    @Autowired
    private OrganizationMemberRepository organizationMemberRepository;

    @Autowired
    private OrganizationService organizationService;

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
    @DisplayName("Kicked user cannot access team app even if they originally created it (IDOR fix)")
    void kickedMemberCannotAccessTeamAppEvenIfTheyCreatedIt() throws Exception {
        Organization org = new Organization();
        org.setName("Security Team");
        org.setCreatedBy(testUser);

        OrganizationMember adminMember = new OrganizationMember();
        adminMember.setUser(testUser);
        adminMember.setAdmin(true);
        org.addMember(adminMember);

        User author = new User();
        author.setUsername("ex-author");
        author = userRepository.save(author);

        OrganizationMember authorMember = new OrganizationMember();
        authorMember.setUser(author);
        authorMember.setAdmin(false);
        org.addMember(authorMember);

        org = organizationRepository.save(org);

        App app = new App();
        app.setAppName("author-app");
        app.setAppType(AppType.SERVER);
        app.setUser(author); // Created by ex-author
        app.setOrganization(org);
        app = appRepository.save(app);

        // Remove ex-author from team via service (admin action)
        when(userContext.getUsername()).thenReturn(testUser.getUsername());
        organizationService.removeMember(org.getId(), author.getId());

        // Switch context to ex-author
        when(userContext.getUsername()).thenReturn("ex-author");

        mockMvc
            .perform(get("/apps/" + app.getId()))
            .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Personal workspace only returns personal apps, not team apps")
    void personalWorkspaceOnlyReturnsPersonalApps() throws Exception {
        Organization org = new Organization();
        org.setName("Org Team");
        org.setCreatedBy(testUser);

        OrganizationMember adminMember = new OrganizationMember();
        adminMember.setUser(testUser);
        adminMember.setAdmin(true);
        org.addMember(adminMember);
        org = organizationRepository.save(org);

        // 1. Personal App (org is null)
        App personalApp = new App();
        personalApp.setAppName("my-personal-app");
        personalApp.setAppType(AppType.SERVER);
        personalApp.setUser(testUser);
        personalApp.setOrganization(null);
        appRepository.save(personalApp);

        // 2. Team App (org is set)
        App teamApp = new App();
        teamApp.setAppName("team-app-xyz");
        teamApp.setAppType(AppType.SERVER);
        teamApp.setUser(testUser);
        teamApp.setOrganization(org);
        appRepository.save(teamApp);

        when(userContext.getUsername()).thenReturn(testUser.getUsername());

        // Personal workspace query (no organizationId)
        mockMvc
            .perform(get("/apps"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(1))
            .andExpect(jsonPath("$[0].appName").value("my-personal-app"));

        // Team workspace query (with organizationId)
        mockMvc
            .perform(get("/apps?organizationId=" + org.getId()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(1))
            .andExpect(jsonPath("$[0].appName").value("team-app-xyz"));
    }

    @Test
    @DisplayName("Team member can view and add environment variables on team app")
    void teamMemberCanManageEnvVarsOnTeamApp() throws Exception {
        Organization org = new Organization();
        org.setName("DevOps Team");
        org.setCreatedBy(testUser);

        OrganizationMember adminMember = new OrganizationMember();
        adminMember.setUser(testUser);
        adminMember.setAdmin(true);
        org.addMember(adminMember);

        User teammate = new User();
        teammate.setUsername("devops-lead");
        teammate = userRepository.save(teammate);

        OrganizationMember teamMember = new OrganizationMember();
        teamMember.setUser(teammate);
        teamMember.setAdmin(false);
        org.addMember(teamMember);

        org = organizationRepository.save(org);

        App app = new App();
        app.setAppName("devops-app");
        app.setAppType(AppType.SERVER);
        app.setUser(testUser);
        app.setOrganization(org);
        app = appRepository.save(app);

        when(userContext.getUsername()).thenReturn("devops-lead");

        // Teammate adds env var
        EnvVarDto newVar = new EnvVarDto(
            "DATABASE_URL",
            "postgres://localhost:5432/db",
            false
        );
        mockMvc
            .perform(
                put("/apps/" + app.getId() + "/env")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(newVar))
            )
            .andExpect(status().isOk());

        // Teammate retrieves env vars
        mockMvc
            .perform(get("/apps/" + app.getId() + "/env"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].name").value("DATABASE_URL"))
            .andExpect(jsonPath("$[0].value").value("postgres://localhost:5432/db"));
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
