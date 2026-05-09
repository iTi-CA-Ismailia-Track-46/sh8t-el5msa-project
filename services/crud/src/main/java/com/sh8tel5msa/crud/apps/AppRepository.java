package com.sh8tel5msa.crud.apps;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AppRepository extends JpaRepository<App, Integer> {
    boolean existsByAppName(String appName);
    List<App> findAllByUser_Username(String username);
}
