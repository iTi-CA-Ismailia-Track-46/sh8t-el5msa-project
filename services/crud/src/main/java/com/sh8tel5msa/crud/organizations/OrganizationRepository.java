package com.sh8tel5msa.crud.organizations;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OrganizationRepository
    extends JpaRepository<Organization, Integer> {
    @EntityGraph(
        attributePaths = { "members", "members.user", "apps", "databases" }
    )
    @Query(
        "SELECT DISTINCT om.organization FROM OrganizationMember om " +
        "WHERE om.user.id = :userId " +
        "ORDER BY om.organization.updatedAt DESC"
    )
    List<Organization> findAllByUserId(@Param("userId") Integer userId);

    @EntityGraph(
        attributePaths = { "members", "members.user", "apps", "databases" }
    )
    @Query(
        "SELECT om.organization FROM OrganizationMember om " +
        "WHERE om.organization.id = :orgId AND om.user.id = :userId"
    )
    Optional<Organization> findByIdAndUserId(
        @Param("orgId") Integer orgId,
        @Param("userId") Integer userId
    );

    boolean existsByIdAndCreatedBy_Id(Integer orgId, Integer userId);
}
