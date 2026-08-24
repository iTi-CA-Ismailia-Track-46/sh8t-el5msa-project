package com.sh8tel5msa.crud.apps.deployments;

import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface DeploymentRepository
    extends JpaRepository<Deployment, Integer> {
    Optional<Deployment> findFirstByJobNameOrderByCreatedAtDesc(String jobName);

    Optional<Deployment> findFirstByAppIdAndAppUserUsernameOrderByCreatedAtDesc(
        Integer appId,
        String username
    );

    @Query(
        "SELECT d FROM Deployment d JOIN d.app a LEFT JOIN a.user u LEFT JOIN a.organization o LEFT JOIN o.members m LEFT JOIN m.user mu " +
        "WHERE a.id = :appId AND ((a.organization IS NULL AND u.username = :username) OR (mu.username = :username)) " +
        "ORDER BY d.createdAt DESC"
    )
    List<Deployment> findAccessibleByAppIdAndUsername(
        @Param("appId") Integer appId,
        @Param("username") String username
    );

    Optional<Deployment> findByIdAndAppIdAndAppUserUsername(
        Integer id,
        Integer appId,
        String username
    );

    @Query(
        "SELECT d FROM Deployment d JOIN d.app a LEFT JOIN a.user u LEFT JOIN a.organization o LEFT JOIN o.members m LEFT JOIN m.user mu " +
        "WHERE d.id = :id AND a.id = :appId AND ((a.organization IS NULL AND u.username = :username) OR (mu.username = :username))"
    )
    Optional<Deployment> findAccessibleByIdAndAppIdAndUsername(
        @Param("id") Integer id,
        @Param("appId") Integer appId,
        @Param("username") String username
    );

    Page<Deployment> findAllByAppIdAndAppUserUsername(
        Integer appId,
        String username,
        Pageable pageable
    );

    @Query(
        value = "SELECT d FROM Deployment d JOIN d.app a LEFT JOIN a.user u LEFT JOIN a.organization o LEFT JOIN o.members m LEFT JOIN m.user mu " +
        "WHERE a.id = :appId AND ((a.organization IS NULL AND u.username = :username) OR (mu.username = :username))",
        countQuery = "SELECT count(d) FROM Deployment d JOIN d.app a LEFT JOIN a.user u LEFT JOIN a.organization o LEFT JOIN o.members m LEFT JOIN m.user mu " +
        "WHERE a.id = :appId AND ((a.organization IS NULL AND u.username = :username) OR (mu.username = :username))"
    )
    Page<Deployment> findAllAccessibleByAppIdAndUsername(
        @Param("appId") Integer appId,
        @Param("username") String username,
        Pageable pageable
    );
}
