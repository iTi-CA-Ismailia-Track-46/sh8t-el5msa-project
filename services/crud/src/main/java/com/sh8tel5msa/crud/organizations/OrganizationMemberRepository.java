package com.sh8tel5msa.crud.organizations;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OrganizationMemberRepository
    extends JpaRepository<OrganizationMember, Integer> {
    Optional<OrganizationMember> findByOrganization_IdAndUser_Id(
        Integer organizationId,
        Integer userId
    );

    Optional<OrganizationMember> findByOrganization_IdAndUser_Username(
        Integer organizationId,
        String username
    );

    List<OrganizationMember> findAllByOrganization_IdOrderByCreatedAtAsc(
        Integer organizationId
    );

    boolean existsByOrganization_IdAndUser_Id(
        Integer organizationId,
        Integer userId
    );

    boolean existsByOrganization_IdAndUser_IdAndAdminTrue(
        Integer organizationId,
        Integer userId
    );

    boolean existsByOrganization_IdAndUser_UsernameAndAdminTrue(
        Integer organizationId,
        String username
    );

    void deleteByOrganization_IdAndUser_Id(
        Integer organizationId,
        Integer userId
    );
}
