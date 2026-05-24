package com.sh8tel5msa.crud.apps;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AppRepository extends JpaRepository<App, Integer> {
    boolean existsByAppName(String appName);
    List<App> findAllByUser_UsernameOrderByUpdatedAtDesc(String username);

    @EntityGraph(attributePaths = { "envVars" })
    Optional<App> findByIdAndUser_Username(Integer appId, String username);

    @EntityGraph(attributePaths = { "envVars" })
    List<App> findAllByRepoUrlAndBranch(String repoUrl, String branch);
}
