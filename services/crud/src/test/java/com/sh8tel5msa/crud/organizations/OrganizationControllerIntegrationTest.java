package com.sh8tel5msa.crud.organizations;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sh8tel5msa.crud.integration.BaseIntegrationTest;
import com.sh8tel5msa.crud.organizations.dto.AddMemberDto;
import com.sh8tel5msa.crud.organizations.dto.CreateOrganizationDto;
import com.sh8tel5msa.crud.users.User;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;

class OrganizationControllerIntegrationTest extends BaseIntegrationTest {

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private OrganizationRepository organizationRepository;

    @Autowired
    private OrganizationMemberRepository organizationMemberRepository;

    @Test
    @DisplayName("Should create organization and set creator as admin")
    void shouldCreateOrganization() throws Exception {
        CreateOrganizationDto dto = new CreateOrganizationDto("Graduation Team");

        mockMvc
            .perform(
                post("/api/v1/organizations")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(dto))
            )
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.name").value("Graduation Team"))
            .andExpect(jsonPath("$.createdByUsername").value(testUser.getUsername()))
            .andExpect(jsonPath("$.isAdmin").value(true))
            .andExpect(jsonPath("$.members[0].username").value(testUser.getUsername()))
            .andExpect(jsonPath("$.members[0].admin").value(true));

        assertThat(organizationRepository.findAll()).hasSize(1);
    }

    @Test
    @DisplayName("Should list user organizations")
    void shouldListUserOrganizations() throws Exception {
        Organization org = new Organization();
        org.setName("Alpha Team");
        org.setCreatedBy(testUser);

        OrganizationMember member = new OrganizationMember();
        member.setUser(testUser);
        member.setAdmin(true);
        org.addMember(member);
        organizationRepository.save(org);

        mockMvc
            .perform(get("/api/v1/organizations"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].name").value("Alpha Team"))
            .andExpect(jsonPath("$[0].isAdmin").value(true))
            .andExpect(jsonPath("$[0].memberCount").value(1));
    }

    @Test
    @DisplayName("Should get organization details")
    void shouldGetOrganizationDetails() throws Exception {
        Organization org = new Organization();
        org.setName("Beta Team");
        org.setCreatedBy(testUser);

        OrganizationMember member = new OrganizationMember();
        member.setUser(testUser);
        member.setAdmin(true);
        org.addMember(member);
        org = organizationRepository.save(org);

        mockMvc
            .perform(get("/api/v1/organizations/" + org.getId()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value(org.getId()))
            .andExpect(jsonPath("$.name").value("Beta Team"))
            .andExpect(jsonPath("$.members[0].username").value(testUser.getUsername()));
    }

    @Test
    @DisplayName("Admin should add member to organization")
    void adminShouldAddMember() throws Exception {
        Organization org = new Organization();
        org.setName("DevOps Team");
        org.setCreatedBy(testUser);

        OrganizationMember adminMember = new OrganizationMember();
        adminMember.setUser(testUser);
        adminMember.setAdmin(true);
        org.addMember(adminMember);
        org = organizationRepository.save(org);

        User memberUser = new User();
        memberUser.setUsername("student-2");
        memberUser = userRepository.save(memberUser);

        AddMemberDto addDto = new AddMemberDto("student-2");

        mockMvc
            .perform(
                post("/api/v1/organizations/" + org.getId() + "/members")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(addDto))
            )
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.username").value("student-2"))
            .andExpect(jsonPath("$.admin").value(false));

        assertThat(organizationMemberRepository.findAllByOrganization_IdOrderByCreatedAtAsc(org.getId()))
            .hasSize(2);
    }

    @Test
    @DisplayName("Non-admin should not be able to add member")
    void nonAdminCannotAddMember() throws Exception {
        User creator = new User();
        creator.setUsername("creator-user");
        creator = userRepository.save(creator);

        Organization org = new Organization();
        org.setName("Secret Team");
        org.setCreatedBy(creator);

        OrganizationMember adminMember = new OrganizationMember();
        adminMember.setUser(creator);
        adminMember.setAdmin(true);
        org.addMember(adminMember);

        OrganizationMember regularMember = new OrganizationMember();
        regularMember.setUser(testUser);
        regularMember.setAdmin(false);
        org.addMember(regularMember);

        org = organizationRepository.save(org);

        AddMemberDto addDto = new AddMemberDto("new-student");

        mockMvc
            .perform(
                post("/api/v1/organizations/" + org.getId() + "/members")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(addDto))
            )
            .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Admin should remove member from organization")
    void adminShouldRemoveMember() throws Exception {
        Organization org = new Organization();
        org.setName("Cleanup Team");
        org.setCreatedBy(testUser);

        OrganizationMember adminMember = new OrganizationMember();
        adminMember.setUser(testUser);
        adminMember.setAdmin(true);
        org.addMember(adminMember);

        User memberUser = new User();
        memberUser.setUsername("removable-user");
        memberUser = userRepository.save(memberUser);

        OrganizationMember regularMember = new OrganizationMember();
        regularMember.setUser(memberUser);
        regularMember.setAdmin(false);
        org.addMember(regularMember);

        org = organizationRepository.save(org);

        mockMvc
            .perform(
                delete("/api/v1/organizations/" + org.getId() + "/members/" + memberUser.getId())
            )
            .andExpect(status().isNoContent());

        assertThat(organizationMemberRepository.findAllByOrganization_IdOrderByCreatedAtAsc(org.getId()))
            .hasSize(1);
    }

    @Test
    @DisplayName("Admin should delete organization")
    void adminShouldDeleteOrganization() throws Exception {
        Organization org = new Organization();
        org.setName("Temporary Team");
        org.setCreatedBy(testUser);

        OrganizationMember adminMember = new OrganizationMember();
        adminMember.setUser(testUser);
        adminMember.setAdmin(true);
        org.addMember(adminMember);
        org = organizationRepository.save(org);

        mockMvc
            .perform(delete("/api/v1/organizations/" + org.getId()))
            .andExpect(status().isNoContent());

        assertThat(organizationRepository.findById(org.getId())).isEmpty();
    }
}
