package com.sh8tel5msa.crud.organizations;

import com.sh8tel5msa.crud.organizations.dto.OrganizationDto;
import com.sh8tel5msa.crud.organizations.dto.OrganizationListItemDto;
import com.sh8tel5msa.crud.organizations.dto.OrganizationMemberDto;
import java.util.List;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface OrganizationMapper {
    @Mapping(target = "userId", source = "user.id")
    @Mapping(target = "username", source = "user.username")
    @Mapping(target = "githubUsername", source = "user.githubUsername")
    @Mapping(target = "githubAvatarUrl", source = "user.githubAvatarUrl")
    @Mapping(target = "joinedAt", source = "createdAt")
    OrganizationMemberDto toMemberDto(OrganizationMember entity);

    List<OrganizationMemberDto> toMemberDtoList(
        List<OrganizationMember> entities
    );

    default OrganizationDto toDto(Organization entity, Integer currentUserId) {
        if (entity == null) return null;

        boolean isAdmin = entity
            .getMembers()
            .stream()
            .anyMatch(m ->
                m.getUser().getId().equals(currentUserId) && m.isAdmin()
            );

        List<OrganizationMemberDto> members = entity
            .getMembers()
            .stream()
            .map(this::toMemberDto)
            .toList();

        return new OrganizationDto(
            entity.getId(),
            entity.getName(),
            entity.getCreatedBy().getId(),
            entity.getCreatedBy().getUsername(),
            isAdmin,
            members,
            entity.getCreatedAt(),
            entity.getUpdatedAt()
        );
    }

    default OrganizationListItemDto toListItemDto(
        Organization entity,
        Integer currentUserId
    ) {
        if (entity == null) return null;

        boolean isAdmin = entity
            .getMembers()
            .stream()
            .anyMatch(m ->
                m.getUser().getId().equals(currentUserId) && m.isAdmin()
            );

        int memberCount = entity.getMembers() != null
            ? entity.getMembers().size()
            : 0;
        int appCount = entity.getApps() != null ? entity.getApps().size() : 0;
        int databaseCount = entity.getDatabases() != null
            ? entity.getDatabases().size()
            : 0;

        return new OrganizationListItemDto(
            entity.getId(),
            entity.getName(),
            entity.getCreatedBy().getId(),
            entity.getCreatedBy().getUsername(),
            isAdmin,
            memberCount,
            appCount,
            databaseCount,
            entity.getCreatedAt()
        );
    }
}
