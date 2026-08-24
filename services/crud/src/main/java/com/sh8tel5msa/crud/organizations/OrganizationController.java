package com.sh8tel5msa.crud.organizations;

import com.sh8tel5msa.crud.organizations.dto.AddMemberDto;
import com.sh8tel5msa.crud.organizations.dto.CreateOrganizationDto;
import com.sh8tel5msa.crud.organizations.dto.OrganizationDto;
import com.sh8tel5msa.crud.organizations.dto.OrganizationListItemDto;
import com.sh8tel5msa.crud.organizations.dto.OrganizationMemberDto;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/organizations")
@RequiredArgsConstructor
@Tag(
    name = "Organizations",
    description = "Endpoints for managing teams and organization memberships"
)
public class OrganizationController {

    private final OrganizationService organizationService;

    @GetMapping
    @Operation(
        summary = "List all organizations the authenticated user belongs to"
    )
    public List<OrganizationListItemDto> getUserOrganizations() {
        return organizationService.getUserOrganizations();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create a new team organization")
    public OrganizationDto createOrganization(
        @Valid @RequestBody CreateOrganizationDto dto
    ) {
        return organizationService.createOrganization(dto);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get organization details and member list")
    public OrganizationDto getOrganization(@PathVariable Integer id) {
        return organizationService.getOrganization(id);
    }

    @PostMapping("/{id}/members")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Add a member to an organization (Admin only)")
    public OrganizationMemberDto addMember(
        @PathVariable Integer id,
        @Valid @RequestBody AddMemberDto dto
    ) {
        return organizationService.addMember(id, dto);
    }

    @DeleteMapping("/{id}/members/{userId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(
        summary = "Remove a member from an organization or leave the organization"
    )
    public void removeMember(
        @PathVariable Integer id,
        @PathVariable Integer userId
    ) {
        organizationService.removeMember(id, userId);
    }

    @org.springframework.web.bind.annotation.PatchMapping(
        "/{id}/members/{userId}"
    )
    @Operation(summary = "Update member role (promote/demote admin)")
    public OrganizationMemberDto updateMemberRole(
        @PathVariable Integer id,
        @PathVariable Integer userId,
        @Valid @RequestBody com.sh8tel5msa.crud.organizations.dto.UpdateMemberRoleDto dto
    ) {
        return organizationService.updateMemberRole(id, userId, dto.admin());
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Delete an organization (Admin only)")
    public void deleteOrganization(@PathVariable Integer id) {
        organizationService.deleteOrganization(id);
    }
}
