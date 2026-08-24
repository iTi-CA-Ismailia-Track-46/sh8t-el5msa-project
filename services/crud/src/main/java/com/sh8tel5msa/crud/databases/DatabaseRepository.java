package com.sh8tel5msa.crud.databases;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface DatabaseRepository
    extends JpaRepository<DatabaseInstance, Integer> {
    boolean existsByDbName(String dbName);

    @EntityGraph(attributePaths = { "organization" })
    Optional<DatabaseInstance> findByIdAndUserUsername(
        Integer id,
        String username
    );

    @EntityGraph(attributePaths = { "organization" })
    @Query(
        "SELECT DISTINCT d FROM DatabaseInstance d LEFT JOIN d.organization o LEFT JOIN o.members m " +
        "WHERE d.id = :id AND (d.user.username = :username OR m.user.username = :username)"
    )
    Optional<DatabaseInstance> findAccessibleByIdAndUsername(
        @Param("id") Integer id,
        @Param("username") String username
    );

    @EntityGraph(attributePaths = { "organization" })
    List<DatabaseInstance> findAllByUserUsername(String username);

    @EntityGraph(attributePaths = { "organization" })
    List<DatabaseInstance> findAllByOrganization_Id(Integer organizationId);
}
