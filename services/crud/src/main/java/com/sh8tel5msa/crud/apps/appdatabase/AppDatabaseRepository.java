package com.sh8tel5msa.crud.apps.appdatabase;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AppDatabaseRepository
    extends JpaRepository<AppDatabase, Integer> {
    Optional<AppDatabase> findByAppIdAndDbId(Integer appId, Integer dbId);

    @EntityGraph(attributePaths = "db")
    List<AppDatabase> findAllByAppIdAndAppUserUsername(
        Integer appId,
        String username
    );

    @EntityGraph(attributePaths = "db")
    List<AppDatabase> findAllByAppId(Integer appId);

    boolean existsByDbId(Integer dbId);
}
