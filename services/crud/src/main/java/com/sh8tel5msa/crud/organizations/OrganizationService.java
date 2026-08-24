package com.sh8tel5msa.crud.organizations;

import com.sh8tel5msa.crud.common.errors.ResourceNotFoundException;
import com.sh8tel5msa.crud.organizations.dto.AddMemberDto;
import com.sh8tel5msa.crud.organizations.dto.CreateOrganizationDto;
import com.sh8tel5msa.crud.organizations.dto.OrganizationDto;
import com.sh8tel5msa.crud.organizations.dto.OrganizationListItemDto;
import com.sh8tel5msa.crud.organizations.dto.OrganizationMemberDto;
import com.sh8tel5msa.crud.users.User;
import com.sh8tel5msa.crud.users.UserRepository;
import com.sh8tel5msa.crud.users.UserService;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authorization.AuthorizationDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class OrganizationService {

    private final OrganizationRepository organizationRepository;
    private final OrganizationMemberRepository organizationMemberRepository;
    private final UserService userService;
    private final UserRepository userRepository;
    private final OrganizationMapper organizationMapper;

    @Transactional(readOnly = true)
    public List<OrganizationListItemDto> getUserOrganizations() {
        User currentUser = userService.getCurrentUser();
        List<Organization> orgs = organizationRepository.findAllByUserId(
            currentUser.getId()
        );
        return orgs
            .stream()
            .map(org ->
                organizationMapper.toListItemDto(org, currentUser.getId())
            )
            .toList();
    }

    @Transactional
    public OrganizationDto createOrganization(CreateOrganizationDto dto) {
        User currentUser = userService.getCurrentUser();

        Organization org = new Organization();
        org.setName(dto.name());
        org.setCreatedBy(currentUser);

        OrganizationMember creatorMember = new OrganizationMember();
        creatorMember.setUser(currentUser);
        creatorMember.setAdmin(true);
        org.addMember(creatorMember);

        Organization saved = organizationRepository.save(org);
        return organizationMapper.toDto(saved, currentUser.getId());
    }

    @Transactional(readOnly = true)
    public OrganizationDto getOrganization(Integer orgId) {
        User currentUser = userService.getCurrentUser();
        Organization org = organizationRepository
            .findByIdAndUserId(orgId, currentUser.getId())
            .orElseThrow(() ->
                new ResourceNotFoundException(Organization.class, orgId)
            );
        return organizationMapper.toDto(org, currentUser.getId());
    }

    @Transactional
    public OrganizationMemberDto addMember(Integer orgId, AddMemberDto dto) {
        User currentUser = userService.getCurrentUser();

        boolean isAdmin =
            organizationMemberRepository.existsByOrganization_IdAndUser_IdAndAdminTrue(
                orgId,
                currentUser.getId()
            );
        if (!isAdmin) {
            throw new AuthorizationDeniedException(
                "Only team admins can add members"
            );
        }

        Organization org = organizationRepository
            .findById(orgId)
            .orElseThrow(() ->
                new ResourceNotFoundException(Organization.class, orgId)
            );

        User targetUser = userRepository
            .findByUsername(dto.username().trim())
            .orElseThrow(() ->
                new ResourceNotFoundException(User.class, dto.username().trim())
            );

        if (
            organizationMemberRepository.existsByOrganization_IdAndUser_Id(
                orgId,
                targetUser.getId()
            )
        ) {
            throw new IllegalStateException(
                "User is already a member of this organization"
            );
        }

        OrganizationMember member = new OrganizationMember();
        member.setUser(targetUser);
        member.setOrganization(org);
        member.setAdmin(false);

        OrganizationMember saved = organizationMemberRepository.save(member);
        return organizationMapper.toMemberDto(saved);
    }

    @Transactional
    public void removeMember(Integer orgId, Integer targetUserId) {
        User currentUser = userService.getCurrentUser();

        boolean isSelf = currentUser.getId().equals(targetUserId);
        boolean isAdmin =
            organizationMemberRepository.existsByOrganization_IdAndUser_IdAndAdminTrue(
                orgId,
                currentUser.getId()
            );

        if (!isSelf && !isAdmin) {
            throw new AuthorizationDeniedException(
                "Only team admins can remove other members"
            );
        }

        Organization org = organizationRepository
            .findById(orgId)
            .orElseThrow(() ->
                new ResourceNotFoundException(Organization.class, orgId)
            );

        if (org.getCreatedBy().getId().equals(targetUserId) && isSelf) {
            long adminCount = org
                .getMembers()
                .stream()
                .filter(OrganizationMember::isAdmin)
                .count();
            if (adminCount <= 1) {
                throw new IllegalStateException(
                    "Organization creator cannot leave without transferring ownership or deleting the team"
                );
            }
        }

        OrganizationMember member = organizationMemberRepository
            .findByOrganization_IdAndUser_Id(orgId, targetUserId)
            .orElseThrow(() ->
                new ResourceNotFoundException(
                    OrganizationMember.class,
                    targetUserId
                )
            );

        org.removeMember(member);
        organizationMemberRepository.delete(member);
    }

    @Transactional
    public OrganizationMemberDto updateMemberRole(
        Integer orgId,
        Integer targetUserId,
        boolean admin
    ) {
        User currentUser = userService.getCurrentUser();

        boolean isAdmin =
            organizationMemberRepository.existsByOrganization_IdAndUser_IdAndAdminTrue(
                orgId,
                currentUser.getId()
            );
        if (!isAdmin) {
            throw new AuthorizationDeniedException(
                "Only team admins can update member roles"
            );
        }

        Organization org = organizationRepository
            .findById(orgId)
            .orElseThrow(() ->
                new ResourceNotFoundException(Organization.class, orgId)
            );

        if (org.getCreatedBy().getId().equals(targetUserId) && !admin) {
            throw new IllegalStateException(
                "Organization creator cannot be demoted from admin"
            );
        }

        OrganizationMember member = organizationMemberRepository
            .findByOrganization_IdAndUser_Id(orgId, targetUserId)
            .orElseThrow(() ->
                new ResourceNotFoundException(
                    OrganizationMember.class,
                    targetUserId
                )
            );

        member.setAdmin(admin);
        OrganizationMember saved = organizationMemberRepository.save(member);
        return organizationMapper.toMemberDto(saved);
    }

    @Transactional
    public void deleteOrganization(Integer orgId) {
        User currentUser = userService.getCurrentUser();

        boolean isAdmin =
            organizationMemberRepository.existsByOrganization_IdAndUser_IdAndAdminTrue(
                orgId,
                currentUser.getId()
            );
        if (!isAdmin) {
            throw new AuthorizationDeniedException(
                "Only team admins can delete the organization"
            );
        }

        Organization org = organizationRepository
            .findById(orgId)
            .orElseThrow(() ->
                new ResourceNotFoundException(Organization.class, orgId)
            );

        if (org.getApps() != null) {
            for (var app : org.getApps()) {
                app.setOrganization(null);
            }
        }
        if (org.getDatabases() != null) {
            for (var db : org.getDatabases()) {
                db.setOrganization(null);
            }
        }

        organizationRepository.delete(org);
    }
}
