package com.sh8tel5msa.crud.apps;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AppRepository extends JpaRepository<App, Integer> {
    boolean existsByAppName(String appName);

    @EntityGraph(attributePaths = { "envVars", "organization" })
    List<App> findAllByUser_UsernameOrderByUpdatedAtDesc(String username);

    @EntityGraph(attributePaths = { "envVars", "organization" })
    List<App> findAllByUser_UsernameAndOrganizationIsNullOrderByUpdatedAtDesc(
        String username
    );

    @EntityGraph(attributePaths = { "envVars", "organization" })
    List<App> findAllByOrganization_IdOrderByUpdatedAtDesc(
        Integer organizationId
    );

    @EntityGraph(attributePaths = { "envVars", "organization" })
    @Query(
        "SELECT DISTINCT a FROM App a " +
        "LEFT JOIN a.user u " +
        "LEFT JOIN a.organization o " +
        "LEFT JOIN o.members m " +
        "LEFT JOIN m.user mu " +
        "WHERE a.id = :appId AND ((a.organization IS NULL AND u.username = :username) OR (mu.username = :username))"
    )
    Optional<App> findAccessibleByIdAndUsername(
        @Param("appId") Integer appId,
        @Param("username") String username
    );

    @EntityGraph(attributePaths = { "envVars", "organization" })
    Optional<App> findByIdAndUser_Username(Integer appId, String username);

    @EntityGraph(attributePaths = { "envVars", "organization" })
    List<App> findAllByRepoUrlAndBranch(String repoUrl, String branch);
}
